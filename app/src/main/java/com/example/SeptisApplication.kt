package com.example

import android.app.Application
import com.example.data.local.BackupManager
import com.example.data.local.SeptisDatabase
import com.example.data.local.SeptisSettingsStore
import com.example.music.MusicPlayerController
import com.example.security.AppSecurityController
import com.example.vault.VaultMediaManager
import com.example.vpn.SeptisNotificationHelper
import com.example.vpn.SeptisVpnEngine
import com.example.vpn.SpeedTestEngine

class SeptisApplication : Application() {
    val database: SeptisDatabase by lazy { SeptisDatabase.getInstance(this) }
    val settingsStore: SeptisSettingsStore by lazy { SeptisSettingsStore(this) }
    val securityController: AppSecurityController by lazy { AppSecurityController() }
    val vpnEngine: SeptisVpnEngine by lazy { SeptisVpnEngine(this, database, settingsStore) }
    val musicController: MusicPlayerController by lazy { MusicPlayerController(this, database.musicDao()) }
    val vaultManager: VaultMediaManager by lazy { VaultMediaManager(this, database.vaultDao()) }
    val speedTestEngine: SpeedTestEngine by lazy { SpeedTestEngine(database.speedTestDao()) }
    val backupManager: BackupManager by lazy { BackupManager(this, database, settingsStore) }

    override fun onCreate() {
        super.onCreate()
        SeptisNotificationHelper.ensureChannels(this)
    }
}
