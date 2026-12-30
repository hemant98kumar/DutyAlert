package com.dutyalert.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dutyalert.app.AppContainer
import com.dutyalert.app.ui.history.HistoryScreen
import com.dutyalert.app.ui.history.HistoryViewModel
import com.dutyalert.app.ui.home.HomeScreen
import com.dutyalert.app.ui.home.HomeViewModel
import com.dutyalert.app.ui.settings.SettingsScreen
import com.dutyalert.app.ui.settings.SettingsViewModel

sealed class DutyAlertRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Home : DutyAlertRoute("home", "Home", Icons.Default.Home)
    data object History : DutyAlertRoute("history", "History", Icons.Default.History)
    data object Settings : DutyAlertRoute("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun DutyAlertNavHost(
    container: AppContainer,
    startOnHistory: Boolean = false
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val routes = listOf(DutyAlertRoute.Home, DutyAlertRoute.History, DutyAlertRoute.Settings)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                routes.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(DutyAlertRoute.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = destination.label) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (startOnHistory) DutyAlertRoute.History.route else DutyAlertRoute.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(DutyAlertRoute.Home.route) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.factory(context, container.repository)
                )
                HomeScreen(viewModel = vm)
            }
            composable(DutyAlertRoute.History.route) {
                val vm: HistoryViewModel = viewModel(
                    factory = HistoryViewModel.factory(container.repository)
                )
                HistoryScreen(viewModel = vm)
            }
            composable(DutyAlertRoute.Settings.route) {
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(container.repository, container.alarmAlertManager)
                )
                SettingsScreen(viewModel = vm)
            }
        }
    }
}
