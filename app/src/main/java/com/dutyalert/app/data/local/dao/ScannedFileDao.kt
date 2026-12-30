package com.dutyalert.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dutyalert.app.data.local.entity.ScannedFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScannedFileDao {
    @Query("SELECT EXISTS(SELECT 1 FROM scanned_files WHERE fileHash = :hash)")
    suspend fun existsByHash(hash: String): Boolean

    @Query("SELECT COUNT(*) FROM scanned_files")
    fun observeScannedCount(): Flow<Int>

    @Query("SELECT MAX(scannedAt) FROM scanned_files")
    fun observeLastScannedTimestamp(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(file: ScannedFileEntity)

    @Query("DELETE FROM scanned_files")
    suspend fun clearAll()
}
