package com.dutyalert.app

import android.app.Application
import android.content.Context
import com.dutyalert.app.alert.AlarmAlertManager
import com.dutyalert.app.data.local.DutyAlertDatabase
import com.dutyalert.app.data.local.SettingsDataStore
import com.dutyalert.app.data.repository.DutyAlertRepositoryImpl
import com.dutyalert.app.domain.repository.DutyAlertRepository
import com.dutyalert.app.domain.usecase.ScanFileUseCase
import com.dutyalert.app.ocr.MlKitOcrEngine
import com.dutyalert.app.ocr.OcrEngine
import com.dutyalert.app.ocr.PdfScanner

/**
 * Lightweight dependency container adhering to Clean Architecture boundaries.
 */
class AppContainer(context: Context) {
    val database: DutyAlertDatabase = DutyAlertDatabase.getInstance(context)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(context)
    val repository: DutyAlertRepository = DutyAlertRepositoryImpl(database, settingsDataStore)
    val alarmAlertManager: AlarmAlertManager = AlarmAlertManager(context)

    // Pass VisionFallbackOcrEngine() here later if cloud handwriting OCR is desired
    val ocrEngine: OcrEngine = MlKitOcrEngine(fallbackEngine = null)
    val pdfScanner: PdfScanner = PdfScanner(context, ocrEngine)

    val scanFileUseCase: ScanFileUseCase = ScanFileUseCase(
        context = context,
        repository = repository,
        ocrEngine = ocrEngine,
        pdfScanner = pdfScanner,
        alarmAlertManager = alarmAlertManager
    )
}

class DutyAlertApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
