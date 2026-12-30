package com.dutyalert.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.dutyalert.app.domain.model.OcrResult
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hybrid PDF text extractor:
 * 1. Attempts fast digital text extraction using PDFBox-Android.
 * 2. If extracted text is empty or minimal (indicating a scanned/image PDF),
 *    renders each page to a Bitmap using Android's native [PdfRenderer]
 *    and runs [OcrEngine] (ML Kit Latin + Devanagari) on every page.
 */
class PdfScanner(
    private val context: Context,
    private val ocrEngine: OcrEngine,
    private val maxPagesForOcr: Int = 15,
    private val minDigitalTextChars: Int = 25
) {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    suspend fun extractText(uri: Uri): OcrResult = withContext(Dispatchers.IO) {
        val digitalText = extractWithPdfBox(uri)
        if (digitalText.length >= minDigitalTextChars) {
            return@withContext OcrResult(
                text = digitalText,
                source = "PDFBOX_TEXT",
                averageConfidence = 0.99f
            )
        }

        // Scanned PDF fallback: render pages with PdfRenderer and OCR each page
        val ocrText = extractWithPdfRendererAndOcr(uri)
        val combined = listOf(digitalText, ocrText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()

        OcrResult(
            text = combined,
            source = "PDF_RENDERER_OCR",
            averageConfidence = if (combined.isNotBlank()) 0.80f else 0.0f
        )
    }

    private fun extractWithPdfBox(uri: Uri): String {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                PDDocument.load(stream).use { document ->
                    val stripper = PDFTextStripper()
                    stripper.getText(document).orEmpty().trim()
                }
            }.orEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "PDFBox extraction failed for $uri, falling back to OCR", e)
            ""
        }
    }

    private suspend fun extractWithPdfRendererAndOcr(uri: Uri): String {
        val sb = StringBuilder()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return ""
            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount.coerceAtMost(maxPagesForOcr)

            for (index in 0 until pageCount) {
                renderer.openPage(index).use { page ->
                    // Render at ~2x scale for crisp OCR on small Hindi/English fonts
                    val scale = 2
                    val width = (page.width * scale).coerceAtMost(2400)
                    val height = (page.height * scale).coerceAtMost(3200)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    try {
                        // Fill white background so transparent PDFs remain readable
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val result = ocrEngine.recognize(bitmap)
                        if (result.text.isNotBlank()) {
                            sb.appendLine("--- Page ${index + 1} ---")
                            sb.appendLine(result.text)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "PdfRenderer OCR failed for $uri", e)
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
        return sb.toString().trim()
    }

    companion object {
        private const val TAG = "PdfScanner"
    }
}
