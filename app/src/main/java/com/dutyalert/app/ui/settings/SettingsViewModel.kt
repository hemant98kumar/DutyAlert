package com.dutyalert.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dutyalert.app.alert.AlarmAlertManager
import com.dutyalert.app.data.local.AlertSettings
import com.dutyalert.app.domain.model.KeywordCategory
import com.dutyalert.app.domain.model.KeywordItem
import com.dutyalert.app.domain.model.TargetGroupItem
import com.dutyalert.app.domain.repository.DutyAlertRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AlertSettings = AlertSettings(),
    val targetGroups: List<TargetGroupItem> = emptyList(),
    val keywords: List<KeywordItem> = emptyList()
)

class SettingsViewModel(
    private val repository: DutyAlertRepository,
    private val alarmAlertManager: AlarmAlertManager
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.settings,
        repository.targetGroups,
        repository.keywords
    ) { settings, groups, keywords ->
        SettingsUiState(
            settings = settings,
            targetGroups = groups,
            keywords = keywords
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun addTargetGroup(name: String) {
        viewModelScope.launch { repository.addTargetGroup(name) }
    }

    fun toggleTargetGroup(group: TargetGroupItem) {
        viewModelScope.launch { repository.updateTargetGroup(group.copy(isEnabled = !group.isEnabled)) }
    }

    fun deleteTargetGroup(group: TargetGroupItem) {
        viewModelScope.launch { repository.deleteTargetGroup(group) }
    }

    fun addKeyword(value: String, category: KeywordCategory) {
        viewModelScope.launch { repository.addKeyword(value, category) }
    }

    fun updateKeyword(item: KeywordItem, newValue: String, newCategory: KeywordCategory) {
        viewModelScope.launch {
            repository.updateKeyword(item.copy(value = newValue, category = newCategory))
        }
    }

    fun toggleKeyword(item: KeywordItem) {
        viewModelScope.launch { repository.updateKeyword(item.copy(isEnabled = !item.isEnabled)) }
    }

    fun deleteKeyword(item: KeywordItem) {
        viewModelScope.launch { repository.deleteKeyword(item) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setVibrationEnabled(enabled) }
    }

    fun setFullScreenAlarmEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setFullScreenAlarmEnabled(enabled) }
    }

    fun setFolderOnlyMode(enabled: Boolean) {
        viewModelScope.launch { repository.setFolderOnlyMode(enabled) }
    }

    fun setBypassDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBypassDndEnabled(enabled)
            alarmAlertManager.createNotificationChannels(bypassDnd = enabled)
        }
    }

    fun setFuzzyThreshold(threshold: Float) {
        viewModelScope.launch { repository.setFuzzyThreshold(threshold) }
    }

    fun setAlarmSound(uri: Uri?, name: String) {
        viewModelScope.launch {
            repository.setAlarmSound(uri?.toString().orEmpty(), name)
        }
    }

    fun triggerTestAlert() {
        viewModelScope.launch {
            val current = repository.getSettings()
            alarmAlertManager.triggerTestAlert(current)
        }
    }

    companion object {
        fun factory(
            repository: DutyAlertRepository,
            alarmAlertManager: AlarmAlertManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(repository, alarmAlertManager) as T
            }
        }
    }
}
