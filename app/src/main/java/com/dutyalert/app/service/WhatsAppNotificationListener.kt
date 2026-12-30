package com.dutyalert.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.dutyalert.app.DutyAlertApp
import com.dutyalert.app.util.NotificationWindowTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Listens for incoming WhatsApp / WhatsApp Business notifications.
 * When a message arrives from a configured target group, it records the active
 * group window so newly saved images/PDFs are scanned immediately.
 */
class WhatsAppNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        if (sbn.packageName !in WHATSAPP_PACKAGES) return

        val extras = sbn.notification.extras ?: return
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()

        // WhatsApp places group name in conversationTitle or title (sometimes with ": Sender" suffix)
        val candidates = listOf(conversationTitle, title, subText)
            .map { it.substringBefore(":").trim() }
            .filter { it.isNotBlank() }

        if (candidates.isEmpty()) return

        serviceScope.launch {
            val app = applicationContext as? DutyAlertApp ?: return@launch
            val repository = app.container.repository
            val settings = repository.getSettings()
            if (!settings.monitoringEnabled) return@launch

            val targetGroups = repository.getEnabledGroups()
            if (targetGroups.isEmpty()) return@launch

            val matchedGroup = targetGroups.firstOrNull { group ->
                candidates.any { candidate ->
                    candidate.equals(group.groupName, ignoreCase = true) ||
                        candidate.contains(group.groupName, ignoreCase = true)
                }
            }

            if (matchedGroup != null) {
                Log.d(TAG, "Target WhatsApp group notification detected: ${matchedGroup.groupName} | text=$text")
                NotificationWindowTracker.recordTargetGroupNotification(matchedGroup.groupName)
                repository.recordGroupNotification(matchedGroup.groupName)

                // Schedule a delayed SAF folder sweep in case WhatsApp takes 2-5 seconds to save the attachment
                ScanWorker.enqueueFolderSweep(applicationContext, matchedGroup.groupName)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "WhatsAppNotifListener"
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
    }
}
