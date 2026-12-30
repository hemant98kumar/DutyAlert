package com.dutyalert.app.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.dutyalert.app.alert.AlarmAlertManager
import com.dutyalert.app.domain.model.OcrResult
import com.dutyalert.app.domain.model.ScanLogItem
import com.dutyalert.app.domain.repository.DutyAlertRepository
import com.dutyalert.app.ocr.OcrEngine
import com.dutyalert.app.ocr.PdfScanner
import com.dutyalert.app.util.FileHashUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Orchestrates the complete local scanning pipeline for a newly arrived image or PDF:
 * 1. Deduplicates using SHA-256 hash stored in Room DB.
 * 2. Runs ML Kit OCR (for images) or PDFBox + PdfRenderer OCR fallback (for PDFs).
 * 3. Checks extracted text against saved keywords via [FuzzyMatcher].
 * 4. Persists history log and triggers high-priority alarm alert if matched.
 */
class ScanFileUseCase(
    private val context: Context,
    private val repository: DutyAlertRepository,
    private val ocrEngine: OcrEngine,
    private val pdfScanner: PdfScanner,
    private val alarmAlertManager: AlarmAlertManager
) {
    sealed class Outcome {
        data object SkippedAlreadyScanned : Outcome()
        data object SkippedNoKeywords : Outcome()
        data object SkippedUnsupported : Outcome()
        data class NoMatch(val fileName: String) : Outcome()
        data class Matched(val logId: Long, val keyword: String, val fileName: String) : Outcome()
        data class Error(val message: String) : Outcome()
    }

    suspend fun scanUri(
        uri: Uri,
        fileName: String,
        mimeType: String,
        groupName: String,
        fileSize: Long = 0L,
        forceRescan: Boolean = false
    ): Outcome = withContext(Dispatchers.IO) {
        try {
            val keywords = repository.getEnabledKeywords()
            if (keywords.isEmpty()) {
                return@withContext Outcome.SkippedNoKeywords
            }

            val fileHash = FileHashUtil.computeHash(context, uri, fileName, fileSize)
            if (!forceRescan && repository.isFileAlreadyScanned(fileHash)) {
                return@withContext Outcome.SkippedAlreadyScanned
            }

            val isPdf = mimeType.equals("application/pdf", ignoreCase = true) ||
                fileName.endsWith(".pdf", ignoreCase = true)
            val isImage = mimeType.startsWith("image/", ignoreCase = true) ||
                fileName.lowercase().let {
                    it.endsWith(".jpg") || it.endsWith(".jpeg") ||
                        it.endsWith(".png") || it.endsWith(".webp")
                }

            if (!isPdf && !isImage) {
                return@withContext Outcome.SkippedUnsupported
            }

            val ocrResult: OcrResult = if (isPdf) {
                pdfScanner.extractText(uri)
            } else {
                scanImageUri(uri)
            }

            repository.setLastScanTimestamp(System.currentTimeMillis())

            val settings = repository.getSettings()
            val bestMatch = FuzzyMatcher.findBestMatch(
                text = ocrResult.text,
                keywords = keywords,
                similarityThreshold = settings.fuzzyThreshold
            )

            repository.markFileScanned(
                fileHash = fileHash,
                fileName = fileName,
                fileUri = uri.toString(),
                fileSize = fileSize,
                hadMatch = bestMatch != null
            )

            if (bestMatch == null) {
                return@withContext Outcome.NoMatch(fileName)
            }

            val resolvedMime = if (isPdf) "application/pdf" else (mimeType.ifBlank { "image/jpeg" })
            val logItem = ScanLogItem(
                matchedKeyword = bestMatch.keyword,
                matchedToken = bestMatch.matchedToken,
                similarityScore = bestMatch.similarity,
                fileName = fileName,
                fileUri = uri.toString(),
                mimeType = resolvedMime,
                groupName = groupName.ifBlank { "WhatsApp Media" },
                textSnippet = bestMatch.snippet,
                ocrSource = ocrResult.source,
                timestamp = System.currentTimeMillis()
            )

            val logId = repository.logMatch(logItem)

            alarmAlertManager.triggerDutyAlert(
                keyword = bestMatch.keyword,
                fileName = fileName,
                fileUri = uri.toString(),
                mimeType = resolvedMime,
                groupName = logItem.groupName,
                snippet = bestMatch.snippet,
                settings = settings
            )

            Outcome.Matched(logId = logId, keyword = bestMatch.keyword, fileName = fileName)
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning $fileName ($uri)", e)
            Outcome.Error(e.message ?: "Unknown scan error")
        }
    }

    private suspend fun scanImageUri(uri: Uri): OcrResult {
        val bitmap = decodeScaledBitmap(uri, maxDimension = 2048)
            ?: return OcrResult(text = "", source = "MLKIT_IMAGE")
        return try {
            ocrEngine.recognize(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Memory-safe bitmap decoding to avoid OOM on large camera photos.
     */
    private fun decodeScaledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap for $uri", e)
            null
        }
    }

    companion object {
        private const val TAG = "ScanFileUseCase"
    }
}
