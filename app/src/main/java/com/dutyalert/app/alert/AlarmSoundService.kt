package com.dutyalert.app.alert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dutyalert.app.R

/**
 * Foreground service that loops the loud alarm sound and vibration pattern
 * until the user taps "Dismiss Alarm" or opens the alert.
 */
class AlarmSoundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val soundUriString = intent?.getStringExtra(EXTRA_SOUND_URI).orEmpty()
        val vibrationEnabled = intent?.getBooleanExtra(EXTRA_VIBRATION_ENABLED, true) ?: true
        val keyword = intent?.getStringExtra(EXTRA_KEYWORD).orEmpty()
        val fileName = intent?.getStringExtra(EXTRA_FILE_NAME).orEmpty()

        startForeground(FOREGROUND_ID, buildOngoingNotification(keyword, fileName))
        startLoopingSound(soundUriString)
        if (vibrationEnabled) startVibration()

        return START_NOT_STICKY
    }

    private fun startLoopingSound(soundUriString: String) {
        stopSound()
        val uri = if (soundUriString.isNotBlank()) {
            runCatching { Uri.parse(soundUriString) }.getOrNull()
        } else {
            null
        } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmSoundService, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play custom alarm URI, falling back to default", e)
            runCatching {
                val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                if (fallback != null) {
                    mediaPlayer = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        setDataSource(this@AlarmSoundService, fallback)
                        isLooping = true
                        prepare()
                        start()
                    }
                }
            }
        }
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        val pattern = longArrayOf(0, 700, 350, 700, 350, 1000, 500)
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun stopSound() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun stopAlarmAndSelf() {
        stopSound()
        runCatching { vibrator?.cancel() }
        vibrator = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildOngoingNotification(keyword: String, fileName: String): Notification {
        val channelId = AlarmAlertManager.CHANNEL_ALARM_ID
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(channelId) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    getString(R.string.channel_alarm_name),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }

        val dismissIntent = Intent(this, AlarmSoundService::class.java).apply {
            action = ACTION_STOP
        }
        val dismissPendingIntent = PendingIntent.getService(
            this,
            901,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (keyword.isNotBlank()) {
            "ड्यूटी अलर्ट! $keyword found in $fileName"
        } else {
            "ड्यूटी अलर्ट! Alarm active"
        }

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ड्यूटी अलर्ट! Duty Alert Alarm")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_dismiss_alarm),
                dismissPendingIntent
            )
            .build()
    }

    override fun onDestroy() {
        stopSound()
        runCatching { vibrator?.cancel() }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlarmSoundService"
        private const val FOREGROUND_ID = 7002
        const val ACTION_START = "com.dutyalert.app.ACTION_START_ALARM"
        const val ACTION_STOP = "com.dutyalert.app.ACTION_STOP_ALARM"
        const val EXTRA_SOUND_URI = "extra_sound_uri"
        const val EXTRA_VIBRATION_ENABLED = "extra_vibration_enabled"
        const val EXTRA_KEYWORD = "extra_keyword"
        const val EXTRA_FILE_NAME = "extra_file_name"

        fun start(
            context: Context,
            soundUri: String,
            vibrationEnabled: Boolean,
            keyword: String,
            fileName: String
        ) {
            val intent = Intent(context, AlarmSoundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SOUND_URI, soundUri)
                putExtra(EXTRA_VIBRATION_ENABLED, vibrationEnabled)
                putExtra(EXTRA_KEYWORD, keyword)
                putExtra(EXTRA_FILE_NAME, fileName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AlarmSoundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
