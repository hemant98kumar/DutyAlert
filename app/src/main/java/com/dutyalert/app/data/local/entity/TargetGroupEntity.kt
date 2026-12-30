package com.dutyalert.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Exact (or case-insensitive) name of a WhatsApp group to monitor.
 */
@Entity(
    tableName = "target_groups",
    indices = [Index(value = ["groupName"], unique = true)]
)
data class TargetGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupName: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
