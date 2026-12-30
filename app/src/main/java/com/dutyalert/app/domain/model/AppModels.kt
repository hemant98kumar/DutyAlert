package com.dutyalert.app.domain.model

enum class KeywordCategory(val label: String) {
    NAME("Name"),
    BADGE("Badge / PNO"),
    PHONE("Mobile"),
    CUSTOM("Custom");

    companion object {
        fun fromString(value: String): KeywordCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

data class KeywordItem(
    val id: Long = 0,
    val value: String,
    val category: KeywordCategory = KeywordCategory.NAME,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class TargetGroupItem(
    val id: Long = 0,
    val groupName: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class ScanLogItem(
    val id: Long = 0,
    val matchedKeyword: String,
    val matchedToken: String,
    val similarityScore: Float,
    val fileName: String,
    val fileUri: String,
    val mimeType: String,
    val groupName: String,
    val textSnippet: String,
    val ocrSource: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class MatchResult(
    val keyword: String,
    val matchedToken: String,
    val similarity: Float,
    val snippet: String
)

data class OcrResult(
    val text: String,
    val source: String, // MLKIT_IMAGE, PDFBOX_TEXT, PDF_RENDERER_OCR, VISION_FALLBACK
    val averageConfidence: Float = 0.0f
)
