package com.dutyalert.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.FileObserver
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dutyalert.app.DutyAlertApp
import com.dutyalert.app.MainActivity
import com.dutyalert.app.alert.AlarmAlertManager
import com.dutyalert.app.util.NotificationWindowTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground service that keeps Duty Alert monitoring active:
 * 1. Attaches [FileObserver] to WhatsApp Images & Documents folders when directly readable.
 * 2. Periodically checks SAF DocumentFile folders (for Scoped Storage on Android 11–16).
 */
class FileMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observers = mutableListOf<FileObserver>()
    private var periodicJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(FOREGROUND_ID, buildForegroundNotification())
        setupFileObservers()
        startPeriodicSafCheck()

        return START_STICKY
    }

    private fun setupFileObservers() {
        clearObservers()
        val roots = listOf(
            File(Environment.getExternalStorageDirectory(), ScanWorker.WHATSAPP_IMAGES_PATH) to "WhatsApp Images",
            File(Environment.getExternalStorageDirectory(), ScanWorker.WHATSAPP_DOCS_PATH) to "WhatsApp Documents"
        )

        for ((dir, label) in roots) {
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
                Log.d(TAG, "Direct read unavailable for ${dir.absolutePath}; SAF sweep will handle it.")
                continue
            }

            val eventMask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO
            val observer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                object : FileObserver(dir, eventMask) {
                    override fun onEvent(event: Int, path: String?) {
                        handleNewFile(dir, path, label)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                object : FileObserver(dir.absolutePath, eventMask) {
                    override fun onEvent(event: Int, path: String?) {
                        handleNewFile(dir, path, label)
                    }
                }
            }
            observer.startWatching()
            observers.add(observer)
            Log.d(TAG, "Watching directory: ${dir.absolutePath}")
        }
    }

    private fun handleNewFile(dir: File, relativePath: String?, defaultLabel: String) {
        if (relativePath.isNullOrBlank()) return
        val file = File(dir, relativePath)
        if (!file.isFile) return

        val lower = file.name.lowercase()
        val isSupported = lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".pdf")
        if (!isSupported) return

        serviceScope.launch {
            val app = applicationContext as? DutyAlertApp ?: return@launch
            val settings = app.container.repository.getSettings()
            if (!settings.monitoringEnabled) return@launch

            val activeGroup = NotificationWindowTracker.getActiveGroupIfWithinWindow(
                windowMinutes = settings.notificationWindowMinutes
            )

            // If folder-only mode is off, only scan files arriving near a target group notification
            if (!settings.folderOnlyMode && activeGroup == null) {
                return@launch
            }

            val mimeType = if (lower.endsWith(".pdf")) "application/pdf" else "image/*"
            ScanWorker.enqueueSingleFile(
                context = applicationContext,
                uri = Uri.fromFile(file),
                fileName = file.name,
                mimeType = mimeType,
                fileSize = file.length(),
                groupName = activeGroup ?: defaultLabel
            )
        }
    }

    private fun startPeriodicSafCheck() {
        periodicJob?.cancel()
        periodicJob = serviceScope.launch {
            while (isActive) {
                delay(SAF_POLL_INTERVAL_MS)
                val app = applicationContext as? DutyAlertApp ?: continue
                val settings = app.container.repository.getSettings()
                if (!settings.monitoringEnabled) continue

                val hasSaf = settings.imagesFolderUri.isNotBlank() || settings.documentsFolderUri.isNotBlank()
                if (!hasSaf) continue

                val activeGroup = NotificationWindowTracker.getActiveGroupIfWithinWindow(
                    windowMinutes = settings.notificationWindowMinutes
                )
                if (settings.folderOnlyMode || activeGroup != null) {
                    ScanWorker.enqueueFolderSweep(
                        context = applicationContext,
                        groupName = activeGroup.orEmpty(),
                        delaySeconds = 0L
                    )
                }
            }
        }
    }

    private fun clearObservers() {
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()
    }

    private fun buildForegroundNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, AlarmAlertManager.CHANNEL_MONITOR_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("Duty Alert active (ड्यूटी अलर्ट चालू है)")
            .setContentText("Monitoring configured WhatsApp groups for duty orders")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        periodicJob?.cancel()
        clearObservers()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FileMonitorService"
        private const val FOREGROUND_ID = 7003
        private const val SAF_POLL_INTERVAL_MS = 45_000L
        const val ACTION_START = "com.dutyalert.app.ACTION_START_MONITOR"
        const val ACTION_STOP = "com.dutyalert.app.ACTION_STOP_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, FileMonitorService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FileMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
