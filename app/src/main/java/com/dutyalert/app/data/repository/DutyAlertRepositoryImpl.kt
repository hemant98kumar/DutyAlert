package com.dutyalert.app.data.repository

import com.dutyalert.app.data.local.AlertSettings
import com.dutyalert.app.data.local.DutyAlertDatabase
import com.dutyalert.app.data.local.SettingsDataStore
import com.dutyalert.app.data.local.entity.KeywordEntity
import com.dutyalert.app.data.local.entity.ScanLogEntity
import com.dutyalert.app.data.local.entity.ScannedFileEntity
import com.dutyalert.app.data.local.entity.TargetGroupEntity
import com.dutyalert.app.domain.model.KeywordCategory
import com.dutyalert.app.domain.model.KeywordItem
import com.dutyalert.app.domain.model.ScanLogItem
import com.dutyalert.app.domain.model.TargetGroupItem
import com.dutyalert.app.domain.repository.DutyAlertRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DutyAlertRepositoryImpl(
    private val database: DutyAlertDatabase,
    private val settingsDataStore: SettingsDataStore
) : DutyAlertRepository {

    private val keywordDao = database.keywordDao()
    private val targetGroupDao = database.targetGroupDao()
    private val scanLogDao = database.scanLogDao()
    private val scannedFileDao = database.scannedFileDao()

    override val keywords: Flow<List<KeywordItem>> = keywordDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    override val targetGroups: Flow<List<TargetGroupItem>> = targetGroupDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    override val scanLogs: Flow<List<ScanLogItem>> = scanLogDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    override val totalMatches: Flow<Int> = scanLogDao.observeTotalCount()

    override val scannedFilesCount: Flow<Int> = scannedFileDao.observeScannedCount()

    override val settings: Flow<AlertSettings> = settingsDataStore.settingsFlow

    override suspend fun getEnabledKeywords(): List<KeywordItem> =
        keywordDao.getEnabledKeywords().map { it.toDomain() }

    override suspend fun getEnabledGroups(): List<TargetGroupItem> =
        targetGroupDao.getEnabledGroups().map { it.toDomain() }

    override suspend fun getSettings(): AlertSettings = settingsDataStore.getSettings()

    override suspend fun addKeyword(value: String, category: KeywordCategory) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return
        keywordDao.insert(KeywordEntity(value = trimmed, category = category.name))
    }

    override suspend fun updateKeyword(item: KeywordItem) {
        keywordDao.update(
            KeywordEntity(
                id = item.id,
                value = item.value.trim(),
                category = item.category.name,
                isEnabled = item.isEnabled,
                createdAt = item.createdAt
            )
        )
    }

    override suspend fun deleteKeyword(item: KeywordItem) {
        keywordDao.deleteById(item.id)
    }

    override suspend fun addTargetGroup(groupName: String) {
        val trimmed = groupName.trim()
        if (trimmed.isEmpty()) return
        targetGroupDao.insert(TargetGroupEntity(groupName = trimmed))
    }

    override suspend fun updateTargetGroup(group: TargetGroupItem) {
        targetGroupDao.update(
            TargetGroupEntity(
                id = group.id,
                groupName = group.groupName.trim(),
                isEnabled = group.isEnabled,
                createdAt = group.createdAt
            )
        )
    }

    override suspend fun deleteTargetGroup(group: TargetGroupItem) {
        targetGroupDao.delete(
            TargetGroupEntity(
                id = group.id,
                groupName = group.groupName,
                isEnabled = group.isEnabled,
                createdAt = group.createdAt
            )
        )
    }

    override suspend fun logMatch(log: ScanLogItem): Long {
        return scanLogDao.insert(
            ScanLogEntity(
                matchedKeyword = log.matchedKeyword,
                matchedToken = log.matchedToken,
                similarityScore = log.similarityScore,
                fileName = log.fileName,
                fileUri = log.fileUri,
                mimeType = log.mimeType,
                groupName = log.groupName,
                textSnippet = log.textSnippet,
                ocrSource = log.ocrSource,
                timestamp = log.timestamp
            )
        )
    }

    override suspend fun deleteScanLog(id: Long) {
        scanLogDao.deleteById(id)
    }

    override suspend fun clearScanLogs() {
        scanLogDao.clearAll()
    }

    override suspend fun isFileAlreadyScanned(fileHash: String): Boolean =
        scannedFileDao.existsByHash(fileHash)

    override suspend fun markFileScanned(
        fileHash: String,
        fileName: String,
        fileUri: String,
        fileSize: Long,
        hadMatch: Boolean
    ) {
        scannedFileDao.insert(
            ScannedFileEntity(
                fileHash = fileHash,
                fileName = fileName,
                fileUri = fileUri,
                fileSize = fileSize,
                hadMatch = hadMatch
            )
        )
    }

    override suspend fun setMonitoringEnabled(enabled: Boolean) =
        settingsDataStore.setMonitoringEnabled(enabled)

    override suspend fun setFolderOnlyMode(enabled: Boolean) =
        settingsDataStore.setFolderOnlyMode(enabled)

    override suspend fun setVibrationEnabled(enabled: Boolean) =
        settingsDataStore.setVibrationEnabled(enabled)

    override suspend fun setFullScreenAlarmEnabled(enabled: Boolean) =
        settingsDataStore.setFullScreenAlarmEnabled(enabled)

    override suspend fun setBypassDndEnabled(enabled: Boolean) =
        settingsDataStore.setBypassDndEnabled(enabled)

    override suspend fun setFuzzyThreshold(threshold: Float) =
        settingsDataStore.setFuzzyThreshold(threshold)

    override suspend fun setNotificationWindowMinutes(minutes: Int) =
        settingsDataStore.setNotificationWindowMinutes(minutes)

    override suspend fun setAlarmSound(uri: String, name: String) =
        settingsDataStore.setAlarmSound(uri, name)

    override suspend fun setImagesFolderUri(uri: String) =
        settingsDataStore.setImagesFolderUri(uri)

    override suspend fun setDocumentsFolderUri(uri: String) =
        settingsDataStore.setDocumentsFolderUri(uri)

    override suspend fun setLastScanTimestamp(timestamp: Long) =
        settingsDataStore.setLastScanTimestamp(timestamp)

    override suspend fun recordGroupNotification(groupName: String, timestamp: Long) =
        settingsDataStore.recordGroupNotification(groupName, timestamp)

    private fun KeywordEntity.toDomain() = KeywordItem(
        id = id,
        value = value,
        category = KeywordCategory.fromString(category),
        isEnabled = isEnabled,
        createdAt = createdAt
    )

    private fun TargetGroupEntity.toDomain() = TargetGroupItem(
        id = id,
        groupName = groupName,
        isEnabled = isEnabled,
        createdAt = createdAt
    )

    private fun ScanLogEntity.toDomain() = ScanLogItem(
        id = id,
        matchedKeyword = matchedKeyword,
        matchedToken = matchedToken,
        similarityScore = similarityScore,
        fileName = fileName,
        fileUri = fileUri,
        mimeType = mimeType,
        groupName = groupName,
        textSnippet = textSnippet,
        ocrSource = ocrSource,
        timestamp = timestamp
    )
}
