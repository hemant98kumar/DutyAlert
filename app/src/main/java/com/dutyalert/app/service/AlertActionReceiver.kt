package com.dutyalert.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dutyalert.app.DutyAlertApp

class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_DISMISS_ALARM) {
            val app = context.applicationContext as? DutyAlertApp
            app?.container?.alarmAlertManager?.dismissActiveAlert()
        }
    }

    companion object {
        const val ACTION_DISMISS_ALARM = "com.dutyalert.app.ACTION_DISMISS_ALARM"
    }
}
