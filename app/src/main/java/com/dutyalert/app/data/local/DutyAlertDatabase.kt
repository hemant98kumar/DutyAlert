package com.dutyalert.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.dutyalert.app.data.local.dao.KeywordDao
import com.dutyalert.app.data.local.dao.ScanLogDao
import com.dutyalert.app.data.local.dao.ScannedFileDao
import com.dutyalert.app.data.local.dao.TargetGroupDao
import com.dutyalert.app.data.local.entity.KeywordEntity
import com.dutyalert.app.data.local.entity.ScanLogEntity
import com.dutyalert.app.data.local.entity.ScannedFileEntity
import com.dutyalert.app.data.local.entity.TargetGroupEntity

@Database(
    entities = [
        KeywordEntity::class,
        TargetGroupEntity::class,
        ScanLogEntity::class,
        ScannedFileEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DutyAlertDatabase : RoomDatabase() {
    abstract fun keywordDao(): KeywordDao
    abstract fun targetGroupDao(): TargetGroupDao
    abstract fun scanLogDao(): ScanLogDao
    abstract fun scannedFileDao(): ScannedFileDao

    companion object {
        private const val DB_NAME = "duty_alert.db"

        @Volatile
        private var INSTANCE: DutyAlertDatabase? = null

        fun getInstance(context: Context): DutyAlertDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DutyAlertDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
