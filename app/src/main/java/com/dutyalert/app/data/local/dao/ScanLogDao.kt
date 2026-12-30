package com.dutyalert.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dutyalert.app.data.local.entity.ScanLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanLogDao {
    @Query("SELECT * FROM scan_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ScanLogEntity>>

    @Query("SELECT COUNT(*) FROM scan_logs")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT MAX(timestamp) FROM scan_logs")
    fun observeLastMatchTimestamp(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ScanLogEntity): Long

    @Query("DELETE FROM scan_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scan_logs")
    suspend fun clearAll()
}
