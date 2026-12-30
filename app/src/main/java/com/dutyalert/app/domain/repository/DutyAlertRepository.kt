package com.dutyalert.app.domain.repository

import com.dutyalert.app.data.local.AlertSettings
import com.dutyalert.app.domain.model.KeywordCategory
import com.dutyalert.app.domain.model.KeywordItem
import com.dutyalert.app.domain.model.ScanLogItem
import com.dutyalert.app.domain.model.TargetGroupItem
import kotlinx.coroutines.flow.Flow

interface DutyAlertRepository {
    val keywords: Flow<List<KeywordItem>>
    val targetGroups: Flow<List<TargetGroupItem>>
    val scanLogs: Flow<List<ScanLogItem>>
    val totalMatches: Flow<Int>
    val scannedFilesCount: Flow<Int>
    val settings: Flow<AlertSettings>

    suspend fun getEnabledKeywords(): List<KeywordItem>
    suspend fun getEnabledGroups(): List<TargetGroupItem>
    suspend fun getSettings(): AlertSettings

    suspend fun addKeyword(value: String, category: KeywordCategory)
    suspend fun updateKeyword(item: KeywordItem)
    suspend fun deleteKeyword(item: KeywordItem)

    suspend fun addTargetGroup(groupName: String)
    suspend fun updateTargetGroup(group: TargetGroupItem)
    suspend fun deleteTargetGroup(group: TargetGroupItem)

    suspend fun logMatch(log: ScanLogItem): Long
    suspend fun deleteScanLog(id: Long)
    suspend fun clearScanLogs()

    suspend fun isFileAlreadyScanned(fileHash: String): Boolean
    suspend fun markFileScanned(
        fileHash: String,
        fileName: String,
        fileUri: String,
        fileSize: Long,
        hadMatch: Boolean
    )

    suspend fun setMonitoringEnabled(enabled: Boolean)
    suspend fun setFolderOnlyMode(enabled: Boolean)
    suspend fun setVibrationEnabled(enabled: Boolean)
    suspend fun setFullScreenAlarmEnabled(enabled: Boolean)
    suspend fun setBypassDndEnabled(enabled: Boolean)
    suspend fun setFuzzyThreshold(threshold: Float)
    suspend fun setNotificationWindowMinutes(minutes: Int)
    suspend fun setAlarmSound(uri: String, name: String)
    suspend fun setImagesFolderUri(uri: String)
    suspend fun setDocumentsFolderUri(uri: String)
    suspend fun setLastScanTimestamp(timestamp: Long)
    suspend fun recordGroupNotification(groupName: String, timestamp: Long = System.currentTimeMillis())
}
