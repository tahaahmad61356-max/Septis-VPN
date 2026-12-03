package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ServerEntity::class,
        DeviceProfileEntity::class,
        ConnectionLogEntity::class,
        SpeedTestEntity::class,
        VaultAlbumEntity::class,
        VaultItemEntity::class,
        LocalTrackEntity::class,
        PlaylistEntity::class,
        DiagnosticLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SeptisDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun deviceProfileDao(): DeviceProfileDao
    abstract fun connectionLogDao(): ConnectionLogDao
    abstract fun speedTestDao(): SpeedTestDao
    abstract fun vaultDao(): VaultDao
    abstract fun musicDao(): MusicDao
    abstract fun diagnosticLogDao(): DiagnosticLogDao

    companion object {
        @Volatile
        private var INSTANCE: SeptisDatabase? = null

        fun getInstance(context: Context): SeptisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SeptisDatabase::class.java,
                    "septis_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
