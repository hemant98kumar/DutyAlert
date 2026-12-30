package com.dutyalert.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dutyalert.app.data.local.entity.KeywordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KeywordDao {
    @Query("SELECT * FROM keywords ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<KeywordEntity>>

    @Query("SELECT * FROM keywords WHERE isEnabled = 1")
    suspend fun getEnabledKeywords(): List<KeywordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(keyword: KeywordEntity): Long

    @Update
    suspend fun update(keyword: KeywordEntity)

    @Delete
    suspend fun delete(keyword: KeywordEntity)

    @Query("DELETE FROM keywords WHERE id = :id")
    suspend fun deleteById(id: Long)
}
