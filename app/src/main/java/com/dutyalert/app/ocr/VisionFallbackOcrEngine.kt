package com.dutyalert.app.ocr

import android.graphics.Bitmap
import com.dutyalert.app.domain.model.OcrResult

/**
 * Placeholder hook for plugging in an optional Vision API (e.g., Gemini Vision
 * or Google Cloud Vision) for heavily cursive handwritten Hindi/English duty notes.
 *
 * Disabled by default so Duty Alert remains 100% offline and private.
 * To enable later:
 * 1. Add android.permission.INTERNET in AndroidManifest.xml.
 * 2. Implement the API call inside [recognize] using an OkHttp/Retrofit client.
 * 3. Pass an instance of this class to [MlKitOcrEngine].
 */
class VisionFallbackOcrEngine : OcrEngine {
    override suspend fun recognize(bitmap: Bitmap): OcrResult {
        return OcrResult(
            text = "",
            source = "VISION_FALLBACK",
            averageConfidence = 0.0f
        )
    }
}
