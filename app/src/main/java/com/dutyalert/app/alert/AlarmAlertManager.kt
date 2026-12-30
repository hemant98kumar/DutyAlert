package com.dutyalert.app.alert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.dutyalert.app.MainActivity
import com.dutyalert.app.R
import com.dutyalert.app.data.local.AlertSettings
import com.dutyalert.app.service.AlertActionReceiver
import java.io.File

/**
 * Manages the dedicated High-Priority Alarm Notification Channel,
 * DND bypass configuration, looping alarm service, and optional full-screen intent.
 */
class AlarmAlertManager(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannels()
    }

    fun createNotificationChannels(bypassDnd: Boolean = false) {
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM_ID,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 900)
            setSound(alarmSound, audioAttrs)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            if (bypassDnd && notificationManager.isNotificationPolicyAccessGranted) {
                setBypassDnd(true)
            }
        }
        notificationManager.createNotificationChannel(alarmChannel)

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR_ID,
            context.getString(R.string.channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_monitor_desc)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(monitorChannel)
    }

    fun triggerDutyAlert(
        keyword: String,
        fileName: String,
        fileUri: String,
        mimeType: String,
        groupName: String,
        snippet: String,
        settings: AlertSettings
    ) {
        if (settings.bypassDndEnabled && notificationManager.isNotificationPolicyAccessGranted) {
            createNotificationChannels(bypassDnd = true)
        }

        // Start looping alarm sound + vibration service
        AlarmSoundService.start(
            context = context,
            soundUri = settings.alarmSoundUri,
            vibrationEnabled = settings.vibrationEnabled,
            keyword = keyword,
            fileName = fileName
        )

        val alertText = "ड्यूटी अलर्ट! $keyword found in $fileName"

        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_HISTORY, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = AlertActionReceiver.ACTION_DISMISS_ALARM
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 1,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openFilePendingIntent = buildOpenFilePendingIntent(fileUri, mimeType)

        val fullScreenIntent = Intent(context, FullScreenAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(FullScreenAlertActivity.EXTRA_KEYWORD, keyword)
            putExtra(FullScreenAlertActivity.EXTRA_FILE_NAME, fileName)
            putExtra(FullScreenAlertActivity.EXTRA_FILE_URI, fileUri)
            putExtra(FullScreenAlertActivity.EXTRA_MIME_TYPE, mimeType)
            putExtra(FullScreenAlertActivity.EXTRA_GROUP_NAME, groupName)
            putExtra(FullScreenAlertActivity.EXTRA_SNIPPET, snippet)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID + 2,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ड्यूटी अलर्ट! (Duty Alert)")
            .setContentText(alertText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$alertText\nGroup: $groupName\n\n$snippet")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                context.getString(R.string.action_dismiss_alarm),
                dismissPendingIntent
            )

        if (openFilePendingIntent != null) {
            builder.addAction(
                android.R.drawable.ic_menu_view,
                context.getString(R.string.action_open_file),
                openFilePendingIntent
            )
        }

        if (settings.fullScreenAlarmEnabled) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        try {
            notificationManager.notify(NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            Log.e(TAG, "POST_NOTIFICATIONS permission not granted", e)
        }
    }

    fun dismissActiveAlert() {
        AlarmSoundService.stop(context)
        notificationManager.cancel(NOTIFICATION_ID)
    }

    fun triggerTestAlert(settings: AlertSettings) {
        triggerDutyAlert(
            keyword = "Hemant (हेमंत)",
            fileName = "RTC_Duty_List_Sample.pdf",
            fileUri = "",
            mimeType = "application/pdf",
            groupName = "Test Mode",
            snippet = "Sample alert: SI Hemant Kumar assigned to Gate No. 2 morning shift.",
            settings = settings
        )
    }

    private fun buildOpenFilePendingIntent(fileUri: String, mimeType: String): PendingIntent? {
        if (fileUri.isBlank()) return null
        return runCatching {
            val viewUri = resolveViewableUri(fileUri)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(viewUri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            PendingIntent.getActivity(
                context,
                NOTIFICATION_ID + 3,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }.getOrNull()
    }

    private fun resolveViewableUri(fileUri: String): Uri {
        val parsed = Uri.parse(fileUri)
        return if (parsed.scheme == "file" && parsed.path != null) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(parsed.path!!)
            )
        } else {
            parsed
        }
    }

    companion object {
        private const val TAG = "AlarmAlertManager"
        const val CHANNEL_ALARM_ID = "duty_alert_alarm_channel"
        const val CHANNEL_MONITOR_ID = "duty_alert_monitor_channel"
        const val NOTIFICATION_ID = 7001
        const val EXTRA_OPEN_HISTORY = "extra_open_history"

        fun createOpenFileIntent(context: Context, fileUri: String, mimeType: String): Intent? {
            if (fileUri.isBlank()) return null
            return runCatching {
                val parsed = Uri.parse(fileUri)
                val safeUri = if (parsed.scheme == "file" && parsed.path != null) {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        File(parsed.path!!)
                    )
                } else {
                    parsed
                }
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(safeUri, mimeType.ifBlank { "*/*" })
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }.getOrNull()
        }
    }
}
