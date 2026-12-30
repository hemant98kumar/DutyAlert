package com.dutyalert.app.service

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dutyalert.app.DutyAlertApp
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that scans either a single newly detected file URI
 * or sweeps configured WhatsApp media folders (SAF URIs + standard paths).
 */
class ScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DutyAlertApp ?: return Result.failure()
        val repository = app.container.repository
        val scanUseCase = app.container.scanFileUseCase

        val settings = repository.getSettings()
        if (!settings.monitoringEnabled && !inputData.getBoolean(KEY_FORCE_SCAN, false)) {
            return Result.success()
        }

        val singleUriString = inputData.getString(KEY_FILE_URI)
        val groupName = inputData.getString(KEY_GROUP_NAME).orEmpty()

        return try {
            if (!singleUriString.isNullOrBlank()) {
                val uri = Uri.parse(singleUriString)
                val fileName = inputData.getString(KEY_FILE_NAME) ?: "media_file"
                val mimeType = inputData.getString(KEY_MIME_TYPE).orEmpty()
                val fileSize = inputData.getLong(KEY_FILE_SIZE, 0L)
                scanUseCase.scanUri(uri, fileName, mimeType, groupName, fileSize)
            } else {
                sweepSafFolder(settings.imagesFolderUri, groupName.ifBlank { "WhatsApp Images" })
                sweepSafFolder(settings.documentsFolderUri, groupName.ifBlank { "WhatsApp Documents" })
                sweepDirectDirectory(File(Environment.getExternalStorageDirectory(), WHATSAPP_IMAGES_PATH), groupName.ifBlank { "WhatsApp Images" })
                sweepDirectDirectory(File(Environment.getExternalStorageDirectory(), WHATSAPP_DOCS_PATH), groupName.ifBlank { "WhatsApp Documents" })
            }
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "ScanWorker failed", e)
            Result.retry()
        }
    }

    private suspend fun sweepSafFolder(treeUriString: String, groupName: String) {
        if (treeUriString.isBlank()) return
        val app = applicationContext as DutyAlertApp
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return
        val directory = DocumentFile.fromTreeUri(applicationContext, treeUri) ?: return

        val cutoffMs = System.currentTimeMillis() - RECENT_FILE_CUTOFF_MS
        val candidates = directory.listFiles()
            .filter { it.isFile && it.lastModified() >= cutoffMs && isSupportedFile(it.name.orEmpty(), it.type.orEmpty()) }
            .sortedByDescending { it.lastModified() }
            .take(MAX_FILES_PER_SWEEP)

        for (doc in candidates) {
            app.container.scanFileUseCase.scanUri(
                uri = doc.uri,
                fileName = doc.name ?: "unknown",
                mimeType = doc.type.orEmpty(),
                groupName = groupName,
                fileSize = doc.length()
            )
        }
    }

    private suspend fun sweepDirectDirectory(dir: File, groupName: String) {
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return
        val app = applicationContext as DutyAlertApp
        val cutoffMs = System.currentTimeMillis() - RECENT_FILE_CUTOFF_MS
        val candidates = dir.listFiles()
            ?.filter { it.isFile && it.lastModified() >= cutoffMs && isSupportedFile(it.name, "") }
            ?.sortedByDescending { it.lastModified() }
            ?.take(MAX_FILES_PER_SWEEP)
            .orEmpty()

        for (file in candidates) {
            app.container.scanFileUseCase.scanUri(
                uri = Uri.fromFile(file),
                fileName = file.name,
                mimeType = guessMimeType(file.name),
                groupName = groupName,
                fileSize = file.length()
            )
        }
    }

    private fun isSupportedFile(name: String, mimeType: String): Boolean {
        val lower = name.lowercase()
        return mimeType.startsWith("image/") ||
            mimeType == "application/pdf" ||
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") ||
            lower.endsWith(".pdf")
    }

    private fun guessMimeType(name: String): String {
        return when {
            name.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            name.endsWith(".png", ignoreCase = true) -> "image/png"
            name.endsWith(".webp", ignoreCase = true) -> "image/webp"
            else -> "image/jpeg"
        }
    }

    companion object {
        private const val TAG = "ScanWorker"
        private const val RECENT_FILE_CUTOFF_MS = 24L * 60L * 60L * 1000L // Last 24h
        private const val MAX_FILES_PER_SWEEP = 20

        const val WHATSAPP_IMAGES_PATH = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"
        const val WHATSAPP_DOCS_PATH = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents"

        const val KEY_FILE_URI = "key_file_uri"
        const val KEY_FILE_NAME = "key_file_name"
        const val KEY_MIME_TYPE = "key_mime_type"
        const val KEY_FILE_SIZE = "key_file_size"
        const val KEY_GROUP_NAME = "key_group_name"
        const val KEY_FORCE_SCAN = "key_force_scan"

        fun enqueueSingleFile(
            context: Context,
            uri: Uri,
            fileName: String,
            mimeType: String,
            fileSize: Long,
            groupName: String
        ) {
            val request = OneTimeWorkRequestBuilder<ScanWorker>()
                .setInputData(
                    workDataOf(
                        KEY_FILE_URI to uri.toString(),
                        KEY_FILE_NAME to fileName,
                        KEY_MIME_TYPE to mimeType,
                        KEY_FILE_SIZE to fileSize,
                        KEY_GROUP_NAME to groupName
                    )
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }

        fun enqueueFolderSweep(
            context: Context,
            groupName: String = "",
            delaySeconds: Long = 3L,
            forceScan: Boolean = false
        ) {
            val request = OneTimeWorkRequestBuilder<ScanWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setInputData(
                    workDataOf(
                        KEY_GROUP_NAME to groupName,
                        KEY_FORCE_SCAN to forceScan
                    )
                )
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "duty_alert_folder_sweep",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
