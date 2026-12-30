package com.dutyalert.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A keyword or identifier to watch for inside duty lists/orders
 * (e.g., English/Hindi name variations, PNO/badge number, mobile number).
 */
@Entity(tableName = "keywords")
data class KeywordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val value: String,
    val category: String = "NAME", // NAME, BADGE, PHONE, CUSTOM
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
