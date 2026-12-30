package com.dutyalert.app.ocr

import android.graphics.Bitmap
import com.dutyalert.app.domain.model.OcrResult

/**
 * Modular OCR abstraction.
 * Default implementation uses on-device Google ML Kit (Latin + Devanagari).
 * A Vision API implementation can be plugged in via [VisionFallbackOcrEngine]
 * for difficult cursive/handwritten Hindi or English pen notes.
 */
interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap): OcrResult
    fun close() {}
}
