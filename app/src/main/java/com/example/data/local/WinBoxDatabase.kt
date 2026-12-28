package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VirtualMachineEntity::class,
        VmSnapshotEntity::class,
        VmLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class WinBoxDatabase : RoomDatabase() {
    abstract fun vmDao(): VirtualMachineDao
    abstract fun snapshotDao(): VmSnapshotDao
    abstract fun logDao(): VmLogDao

    companion object {
        @Volatile
        private var INSTANCE: WinBoxDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE virtual_machines ADD COLUMN storageControllerKey TEXT NOT NULL DEFAULT 'AHCI_SATA'"
                )
                db.execSQL(
                    "ALTER TABLE virtual_machines ADD COLUMN performanceProfileKey TEXT NOT NULL DEFAULT 'HIGH_PERF'"
                )
            }
        }

        fun getInstance(context: Context): WinBoxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WinBoxDatabase::class.java,
                    "winbox_vm.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
