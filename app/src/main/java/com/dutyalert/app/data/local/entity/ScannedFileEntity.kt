package com.dutyalert.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tracks already-scanned files by SHA-256 hash (or path+size fallback)
 * to prevent duplicate scanning and repeat alarms.
 */
@Entity(tableName = "scanned_files")
data class ScannedFileEntity(
    @PrimaryKey val fileHash: String,
    val fileName: String,
    val fileUri: String,
    val fileSize: Long,
    val hadMatch: Boolean,
    val scannedAt: Long = System.currentTimeMillis()
)
