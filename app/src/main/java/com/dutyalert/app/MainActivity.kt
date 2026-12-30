package com.dutyalert.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dutyalert.app.alert.AlarmAlertManager
import com.dutyalert.app.ui.navigation.DutyAlertNavHost
import com.dutyalert.app.ui.theme.DutyAlertTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as DutyAlertApp).container
        val openHistory = intent?.getBooleanExtra(AlarmAlertManager.EXTRA_OPEN_HISTORY, false) ?: false

        setContent {
            DutyAlertTheme {
                DutyAlertNavHost(
                    container = container,
                    startOnHistory = openHistory
                )
            }
        }
    }
}
