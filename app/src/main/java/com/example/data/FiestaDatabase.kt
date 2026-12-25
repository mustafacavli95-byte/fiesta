package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TripMeterEntity::class,
        TelemetrySampleEntity::class,
        DailySummaryEntity::class,
        DtcRecordEntity::class,
        FuelFillUpEntity::class,
        RawObdLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class FiestaDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun dtcDao(): DtcDao
    abstract fun fuelFillUpDao(): FuelFillUpDao
    abstract fun rawObdLogDao(): RawObdLogDao

    companion object {
        const val DB_NAME = "fiesta_obd.db"

        /**
         * Preserves all existing tripmeters, daily summaries, and samples when upgrading v1 -> v2.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dtc_records` (
                        `code` TEXT NOT NULL,
                        `isSimulated` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `descriptionTr` TEXT NOT NULL,
                        `isKnownDescription` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `firstSeenMs` INTEGER NOT NULL,
                        `lastSeenMs` INTEGER NOT NULL,
                        `clearedAtMs` INTEGER,
                        `estimatedKm` REAL,
                        `freezeFrameSummary` TEXT,
                        PRIMARY KEY(`code`, `isSimulated`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Preserves all existing trips, summaries, samples, and DTC records when upgrading v2 -> v3.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fuel_fillups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `odometerKm` REAL NOT NULL,
                        `liters` REAL NOT NULL,
                        `totalCostTl` REAL NOT NULL,
                        `isFullTank` INTEGER NOT NULL,
                        `isSimulated` INTEGER NOT NULL,
                        `note` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Preserves all v3 records when adding the raw_obd_logs table in v4.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `raw_obd_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `command` TEXT NOT NULL,
                        `response` TEXT NOT NULL,
                        `errorType` TEXT,
                        `isSimulated` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: FiestaDatabase? = null

        fun getInstance(context: Context): FiestaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FiestaDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
