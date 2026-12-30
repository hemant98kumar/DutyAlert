package com.dutyalert.app.ocr

import android.graphics.Bitmap
import com.dutyalert.app.domain.model.OcrResult
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * On-device ML Kit OCR engine supporting both Latin (English/digits)
 * and Devanagari (Hindi) scripts simultaneously.
 *
 * Works 100% offline with bundled ML Kit models.
 */
class MlKitOcrEngine(
    private val fallbackEngine: OcrEngine? = null,
    private val fallbackMinTextLength: Int = 10
) : OcrEngine {

    private val latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val devanagariRecognizer =
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())

    override suspend fun recognize(bitmap: Bitmap): OcrResult {
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        val latinText = runCatching {
            latinRecognizer.process(inputImage).await().text
        }.getOrDefault("")

        val devanagariText = runCatching {
            devanagariRecognizer.process(inputImage).await().text
        }.getOrDefault("")

        val mergedText = buildString {
            if (latinText.isNotBlank()) appendLine(latinText.trim())
            if (devanagariText.isNotBlank()) {
                // Only append unique lines from Devanagari pass to reduce noise
                val existingLines = latinText.lines().map { it.trim() }.toSet()
                devanagariText.lines()
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it !in existingLines }
                    .forEach { appendLine(it) }
            }
        }.trim()

        // Optional fallback hook for difficult handwritten notes
        if (mergedText.length < fallbackMinTextLength && fallbackEngine != null) {
            val fallbackResult = fallbackEngine.recognize(bitmap)
            if (fallbackResult.text.length > mergedText.length) {
                return fallbackResult
            }
        }

        return OcrResult(
            text = mergedText,
            source = "MLKIT_IMAGE",
            averageConfidence = if (mergedText.isNotBlank()) 0.85f else 0.0f
        )
    }

    override fun close() {
        latinRecognizer.close()
        devanagariRecognizer.close()
        fallbackEngine?.close()
    }
}
