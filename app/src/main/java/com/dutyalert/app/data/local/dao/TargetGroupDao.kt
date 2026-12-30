package com.dutyalert.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dutyalert.app.data.local.entity.TargetGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TargetGroupDao {
    @Query("SELECT * FROM target_groups ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TargetGroupEntity>>

    @Query("SELECT * FROM target_groups WHERE isEnabled = 1")
    suspend fun getEnabledGroups(): List<TargetGroupEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(group: TargetGroupEntity): Long

    @Update
    suspend fun update(group: TargetGroupEntity)

    @Delete
    suspend fun delete(group: TargetGroupEntity)
}
