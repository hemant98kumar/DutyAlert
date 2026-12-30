package com.dutyalert.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * History log entry for every matched alert triggered by the scanner.
 */
@Entity(tableName = "scan_logs")
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchedKeyword: String,
    val matchedToken: String,
    val similarityScore: Float,
    val fileName: String,
    val fileUri: String,
    val mimeType: String,
    val groupName: String,
    val textSnippet: String,
    val ocrSource: String, // MLKIT_IMAGE, PDFBOX_TEXT, PDF_RENDERER_OCR
    val timestamp: Long = System.currentTimeMillis()
)
