package com.dutyalert.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dutyalert.app.domain.model.ScanLogItem
import com.dutyalert.app.domain.repository.DutyAlertRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val repository: DutyAlertRepository
) : ViewModel() {

    val logs: StateFlow<List<ScanLogItem>> = repository.scanLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun deleteLog(id: Long) {
        viewModelScope.launch { repository.deleteScanLog(id) }
    }

    fun clearAll() {
        viewModelScope.launch { repository.clearScanLogs() }
    }

    companion object {
        fun factory(repository: DutyAlertRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HistoryViewModel(repository) as T
                }
            }
    }
}
