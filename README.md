# Duty Alert (ड्यूटी अलर्ट)

A **100% offline**, privacy-first native Android application built in **Kotlin** and **Jetpack Compose (Material 3)** that monitors specific WhatsApp groups for newly received images (including handwritten notes/lists) and PDF documents, scans them for configured keywords (English & Hindi/Devanagari names, badge/PNO numbers), and triggers a high-priority looping alarm notification when a match is found.

## Architecture
- **UI:** Jetpack Compose + Material 3 (Light & Dark mode)
- **Pattern:** MVVM + Clean Architecture (`data`, `domain`, `ocr`, `service`, `alert`, `ui`)
- **Storage:** Room Database (`keywords`, `target_groups`, `scan_logs`, `scanned_files`) + DataStore Preferences
- **Background:** `NotificationListenerService` + `FileObserver` Foreground Service + WorkManager (`ScanWorker`)
- **OCR / PDF:** Google ML Kit Text Recognition (bundled **Latin + Devanagari**) + PDFBox-Android with `PdfRenderer` OCR fallback for scanned PDFs
- **Privacy:** Intentionally omits `android.permission.INTERNET` so all scanning runs on-device.

## Running Tests & Building
```bash
# Run unit tests (e.g. FuzzyMatcherTest)
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug
```

Open the `DutyAlert/` directory in **Android Studio Ladybug+** to deploy directly to an Android device (API 26–35).

## Modular Vision API Fallback
To plug in an optional Vision API for heavily cursive handwritten notes, implement `OcrEngine.recognize(bitmap)` inside `app/src/main/java/com/dutyalert/app/ocr/VisionFallbackOcrEngine.kt`, add `android.permission.INTERNET` to `AndroidManifest.xml`, and pass it into `MlKitOcrEngine(fallbackEngine = VisionFallbackOcrEngine())` inside `DutyAlertApp.kt`.
