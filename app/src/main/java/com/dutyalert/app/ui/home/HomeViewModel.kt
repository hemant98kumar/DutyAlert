package com.dutyalert.app.ui.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dutyalert.app.data.local.AlertSettings
import com.dutyalert.app.domain.repository.DutyAlertRepository
import com.dutyalert.app.service.FileMonitorService
import com.dutyalert.app.service.ScanWorker
import com.dutyalert.app.util.PermissionHelper
import com.dutyalert.app.util.PermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val settings: AlertSettings = AlertSettings(),
    val totalMatches: Int = 0,
    val scannedFilesCount: Int = 0,
    val enabledGroupsCount: Int = 0,
    val enabledKeywordsCount: Int = 0,
    val permissions: PermissionStatus = PermissionStatus()
)

class HomeViewModel(
    private val context: Context,
    private val repository: DutyAlertRepository
) : ViewModel() {

    private val permissionRefreshTrigger = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.settings,
        repository.totalMatches,
        repository.scannedFilesCount,
        repository.targetGroups,
        repository.keywords,
        permissionRefreshTrigger
    ) { values ->
        val settings = values[0] as AlertSettings
        val totalMatches = values[1] as Int
        val scannedCount = values[2] as Int
        @Suppress("UNCHECKED_CAST")
        val groups = values[3] as List<com.dutyalert.app.domain.model.TargetGroupItem>
        @Suppress("UNCHECKED_CAST")
        val keywords = values[4] as List<com.dutyalert.app.domain.model.KeywordItem>

        HomeUiState(
            settings = settings,
            totalMatches = totalMatches,
            scannedFilesCount = scannedCount,
            enabledGroupsCount = groups.count { it.isEnabled },
            enabledKeywordsCount = keywords.count { it.isEnabled },
            permissions = PermissionHelper.checkAll(context, settings)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun refreshPermissions() {
        permissionRefreshTrigger.value += 1
    }

    fun toggleMonitoring(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMonitoringEnabled(enabled)
            if (enabled) {
                FileMonitorService.start(context)
            } else {
                FileMonitorService.stop(context)
            }
        }
    }

    fun saveSafImagesFolder(uri: Uri) {
        viewModelScope.launch {
            repository.setImagesFolderUri(uri.toString())
            refreshPermissions()
        }
    }

    fun saveSafDocumentsFolder(uri: Uri) {
        viewModelScope.launch {
            repository.setDocumentsFolderUri(uri.toString())
            refreshPermissions()
        }
    }

    fun triggerManualScan() {
        ScanWorker.enqueueFolderSweep(
            context = context,
            groupName = "Manual Scan",
            delaySeconds = 0L,
            forceScan = true
        )
    }

    companion object {
        fun factory(context: Context, repository: DutyAlertRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(context.applicationContext, repository) as T
                }
            }
    }
}
