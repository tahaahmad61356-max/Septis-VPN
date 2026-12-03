package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SeptisApplication
import com.example.data.local.ConnectionLogEntity
import com.example.data.local.DeviceProfileEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.FlipAction
import com.example.data.local.LocalTrackEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.SecretTriggerMode
import com.example.data.local.SeptisSettings
import com.example.data.local.ServerEntity
import com.example.data.local.SpeedTestEntity
import com.example.data.local.ThemeMode
import com.example.data.local.VaultAlbumEntity
import com.example.data.local.VaultItemEntity
import com.example.music.MusicPlaybackState
import com.example.security.AuthTarget
import com.example.security.CryptoManager
import com.example.security.SecuritySessionState
import com.example.sensors.InstalledAppInfo
import com.example.sensors.MotionGestureManager
import com.example.vault.VaultImportResult
import com.example.vpn.SpeedTestLiveState
import com.example.vpn.VpnEngineState
import com.example.vpn.WireGuardConfigHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppExperience {
    SPLASH,
    ONBOARDING,
    APP_LAUNCH_GATE,
    MUSIC_HOME,
    VAULT_HOME,
    VPN_HOME
}

enum class PrivateTab {
    VPN_DASHBOARD,
    SPEED_AND_STATS,
    SETTINGS,
    ADMIN_PANEL
}

class SeptisViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SeptisApplication
    private val db = app.database
    val settingsStore = app.settingsStore
    val securityController = app.securityController
    val vpnEngine = app.vpnEngine
    val musicController = app.musicController
    val vaultManager = app.vaultManager
    val speedTestEngine = app.speedTestEngine
    val backupManager = app.backupManager

    val settings: StateFlow<SeptisSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SeptisSettings())

    val securityState: StateFlow<SecuritySessionState> = securityController.state
    val vpnState: StateFlow<VpnEngineState> = vpnEngine.state
    val playbackState: StateFlow<MusicPlaybackState> = musicController.playbackState
    val audioPermissionGranted: StateFlow<Boolean> = musicController.audioPermissionGranted
    val isScanningLibrary: StateFlow<Boolean> = musicController.isScanningLibrary
    val speedTestState: StateFlow<SpeedTestLiveState> = speedTestEngine.state

    val tracks: StateFlow<List<LocalTrackEntity>> = musicController.tracksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playlists: StateFlow<List<PlaylistEntity>> = musicController.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val servers: StateFlow<List<ServerEntity>> = db.serverDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val deviceProfiles: StateFlow<List<DeviceProfileEntity>> = db.deviceProfileDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val connectionLogs: StateFlow<List<ConnectionLogEntity>> = db.connectionLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val speedHistory: StateFlow<List<SpeedTestEntity>> = db.speedTestDao().observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vaultAlbums: StateFlow<List<VaultAlbumEntity>> = vaultManager.albumsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vaultItems: StateFlow<List<VaultItemEntity>> = vaultManager.itemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val diagnosticLogs: StateFlow<List<DiagnosticLogEntity>> = db.diagnosticLogDao().observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _experience = MutableStateFlow(AppExperience.SPLASH)
    val experience: StateFlow<AppExperience> = _experience.asStateFlow()

    private val _splashProgress = MutableStateFlow(0.15f)
    val splashProgress: StateFlow<Float> = _splashProgress.asStateFlow()

    private val _activePrivateTab = MutableStateFlow(PrivateTab.VPN_DASHBOARD)
    val activePrivateTab: StateFlow<PrivateTab> = _activePrivateTab.asStateFlow()

    private val _pendingAuthTarget = MutableStateFlow<AuthTarget?>(null)
    val pendingAuthTarget: StateFlow<AuthTarget?> = _pendingAuthTarget.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    val gestureManager = MotionGestureManager(
        context = app,
        onShakeDetected = { handleShakeTriggered() },
        onFlipDetected = { handleFlipTriggered() }
    )

    init {
        initializeApp()
        startInactivityWatcher()
        observeGestureSettings()
    }

    private fun initializeApp() {
        viewModelScope.launch {
            _splashProgress.value = 0.35f
            musicController.syncDeviceMediaStore()
            _splashProgress.value = 0.65f
            vaultManager.ensureDefaultAlbum()
            val loadedSettings = settingsStore.settingsFlow.first()
            musicController.setPlaybackSpeed(loadedSettings.musicPlaybackSpeed)
            _splashProgress.value = 1.0f
            delay(650L)

            if (!loadedSettings.onboardingComplete) {
                _experience.value = AppExperience.ONBOARDING
            } else if (loadedSettings.requireLaunchFaceAuth) {
                _pendingAuthTarget.value = AuthTarget.APP_LAUNCH
                _experience.value = AppExperience.APP_LAUNCH_GATE
            } else {
                securityController.unlockTarget(AuthTarget.APP_LAUNCH)
                musicController.connectController()
                _experience.value = AppExperience.MUSIC_HOME
                if (loadedSettings.autoConnectVpn) {
                    launch(Dispatchers.IO) { vpnEngine.connect() }
                }
            }
        }
    }

    private fun startInactivityWatcher() {
        viewModelScope.launch {
            while (isActive) {
                delay(5_000L)
                val s = settings.value
                val sec = securityState.value
                if (sec.isVaultUnlocked || sec.isVpnUnlocked) {
                    securityController.checkTimeouts(s.vaultInactivityTimeoutSec)
                    val updated = securityController.state.value
                    if (!updated.isVaultUnlocked && _experience.value == AppExperience.VAULT_HOME) {
                        vaultManager.purgeTempDecryptedFiles()
                        _experience.value = AppExperience.MUSIC_HOME
                    } else if (!updated.isVpnUnlocked && _experience.value == AppExperience.VPN_HOME) {
                        vaultManager.purgeTempDecryptedFiles()
                        _activePrivateTab.value = PrivateTab.VPN_DASHBOARD
                        _experience.value = AppExperience.MUSIC_HOME
                    } else if (!updated.isAdminUnlocked && _activePrivateTab.value == PrivateTab.ADMIN_PANEL) {
                        _activePrivateTab.value = PrivateTab.VPN_DASHBOARD
                    }
                }
            }
        }
    }

    private fun observeGestureSettings() {
        viewModelScope.launch {
            settings.collect { s ->
                gestureManager.updateConfig(
                    shakeOn = s.shakeGestureEnabled,
                    sensitivityG = s.shakeSensitivity,
                    flipOn = s.flipGestureEnabled
                )
            }
        }
    }

    private fun handleShakeTriggered() {
        val pkg = settings.value.shakeTargetPackage
        if (pkg.isBlank()) return
        val ok = MotionGestureManager.launchInstalledApp(app, pkg)
        if (!ok) {
            Toast.makeText(app, "Selected shake target app is unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleFlipTriggered() {
        val s = settings.value
        when (s.flipAction) {
            FlipAction.SWITCH_TO_TARGET_APP -> {
                if (s.flipTargetPackage.isNotBlank()) {
                    val ok = MotionGestureManager.launchInstalledApp(app, s.flipTargetPackage)
                    if (!ok) {
                        Toast.makeText(app, "Target app unavailable", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            FlipAction.RETURN_TO_MUSIC -> {
                lockVpnAndReturnToMusic()
            }
            FlipAction.PAUSE_MUSIC -> {
                if (playbackState.value.isPlaying) musicController.togglePlayPause()
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = MotionGestureManager.queryLaunchableApps(app)
        }
    }

    fun completeOnboarding(
        pin: String,
        biometricEnabled: Boolean,
        requireLaunchFaceAuth: Boolean,
        encryptedFaceTemplate: String,
        vaultTriggerMode: SecretTriggerMode,
        vaultTapCount: Int,
        vaultSecretCode: String,
        vpnTriggerMode: SecretTriggerMode,
        vpnTapCount: Int,
        vpnSecretCode: String
    ) {
        viewModelScope.launch {
            val (hash, salt) = CryptoManager.hashSecret(pin)
            settingsStore.setOwnerPin(hash, salt)
            settingsStore.setBiometricEnabled(biometricEnabled)
            settingsStore.setRequireLaunchFaceAuth(requireLaunchFaceAuth)
            if (encryptedFaceTemplate.isNotBlank()) {
                settingsStore.setFaceTemplate(encryptedFaceTemplate)
            }
            settingsStore.setSecretTrigger(vaultTriggerMode, vaultTapCount, vaultSecretCode, stealth = true)
            settingsStore.setVpnHiddenTrigger(vpnTriggerMode, vpnTapCount, vpnSecretCode)
            securityController.unlockTarget(AuthTarget.APP_LAUNCH)
            musicController.connectController()
            musicController.syncDeviceMediaStore()
            _experience.value = AppExperience.MUSIC_HOME
        }
    }

    fun saveFaceTemplate(encryptedTemplate: String) {
        viewModelScope.launch {
            settingsStore.setFaceTemplate(encryptedTemplate)
        }
    }

    fun refreshLocalMusic() {
        viewModelScope.launch {
            musicController.refreshPermissionState()
            musicController.syncDeviceMediaStore()
        }
    }

    fun updateOwnerPin(newPin: String) {
        viewModelScope.launch {
            val (hash, salt) = CryptoManager.hashSecret(newPin)
            settingsStore.setOwnerPin(hash, salt)
        }
    }

    fun setLauncherIconPreset(presetName: String) {
        viewModelScope.launch {
            settingsStore.setLauncherIconPreset(presetName)
        }
    }

    fun requestVaultAccessFromMusic() {
        securityController.recordInteraction()
        if (!securityController.canAttemptTarget(AuthTarget.VAULT)) {
            _pendingAuthTarget.value = AuthTarget.APP_LAUNCH
            _experience.value = AppExperience.APP_LAUNCH_GATE
            return
        }
        if (securityState.value.isVaultUnlocked) {
            _experience.value = AppExperience.VAULT_HOME
            return
        }
        _pendingAuthTarget.value = AuthTarget.VAULT
    }

    fun requestVpnAccessFromVault() {
        securityController.recordInteraction()
        // Never reuse Vault session: always enforce fresh Face + Fingerprint + PIN authentication
        if (!securityController.canAttemptTarget(AuthTarget.VPN_DASHBOARD)) {
            _pendingAuthTarget.value = AuthTarget.VAULT
            return
        }
        _pendingAuthTarget.value = AuthTarget.VPN_DASHBOARD
    }

    fun cancelAuthRequest() {
        if (_pendingAuthTarget.value == AuthTarget.APP_LAUNCH) return
        _pendingAuthTarget.value = null
    }

    fun verifyPinOnly(pinCandidate: String): Boolean {
        if (securityController.isLockedOut()) return false
        val s = settings.value
        val valid = CryptoManager.verifySecret(pinCandidate, s.ownerPinHash, s.ownerPinSalt)
        if (!valid) {
            securityController.recordFailedAttempt()
        }
        return valid
    }

    fun onAuthenticationSucceeded(target: AuthTarget) {
        val unlocked = securityController.unlockTarget(target)
        _pendingAuthTarget.value = null
        if (!unlocked) {
            if (!securityState.value.isAppLaunchVerified) {
                _pendingAuthTarget.value = AuthTarget.APP_LAUNCH
                _experience.value = AppExperience.APP_LAUNCH_GATE
            } else {
                _experience.value = AppExperience.MUSIC_HOME
            }
            return
        }
        when (target) {
            AuthTarget.APP_LAUNCH -> {
                musicController.connectController()
                _experience.value = AppExperience.MUSIC_HOME
                if (settings.value.autoConnectVpn) {
                    viewModelScope.launch(Dispatchers.IO) { vpnEngine.connect() }
                }
            }
            AuthTarget.VAULT -> {
                _experience.value = AppExperience.VAULT_HOME
            }
            AuthTarget.VPN_DASHBOARD -> {
                _activePrivateTab.value = PrivateTab.VPN_DASHBOARD
                _experience.value = AppExperience.VPN_HOME
            }
            AuthTarget.ADMIN_PANEL -> {
                _activePrivateTab.value = PrivateTab.ADMIN_PANEL
                _experience.value = AppExperience.VPN_HOME
            }
            AuthTarget.SENSITIVE_EXPORT -> Unit
        }
    }

    fun selectPrivateTab(tab: PrivateTab) {
        securityController.recordInteraction()
        val sec = securityState.value
        if (!sec.isVpnUnlocked) {
            _pendingAuthTarget.value = AuthTarget.VPN_DASHBOARD
            return
        }
        when (tab) {
            PrivateTab.ADMIN_PANEL -> {
                if (!sec.isAdminUnlocked) {
                    _pendingAuthTarget.value = AuthTarget.ADMIN_PANEL
                } else {
                    _activePrivateTab.value = tab
                }
            }
            else -> _activePrivateTab.value = tab
        }
    }

    fun lockVaultAndReturnToMusic() {
        vaultManager.purgeTempDecryptedFiles()
        securityController.lockVaultOnly()
        _pendingAuthTarget.value = null
        _experience.value = AppExperience.MUSIC_HOME
    }

    fun lockVpnAndReturnToMusic() {
        vaultManager.purgeTempDecryptedFiles()
        securityController.lockAllProtectedLayers()
        _pendingAuthTarget.value = null
        _activePrivateTab.value = PrivateTab.VPN_DASHBOARD
        _experience.value = AppExperience.MUSIC_HOME
    }

    private val externalActionActive = java.util.concurrent.atomic.AtomicBoolean(false)

    fun setExternalActionActive(active: Boolean) {
        externalActionActive.set(active)
    }

    fun onAppBackgrounded() {
        if (externalActionActive.get()) return
        vaultManager.purgeTempDecryptedFiles()
        if (settings.value.lockOnBackground) {
            securityController.lockAllProtectedLayers()
            val cur = _experience.value
            if (cur == AppExperience.VAULT_HOME || cur == AppExperience.VPN_HOME) {
                _experience.value = AppExperience.MUSIC_HOME
                _activePrivateTab.value = PrivateTab.VPN_DASHBOARD
            }
            if (_pendingAuthTarget.value != AuthTarget.APP_LAUNCH) {
                _pendingAuthTarget.value = null
            }
        }
    }

    fun connectVpn(serverId: Long? = null) {
        viewModelScope.launch { vpnEngine.connect(serverId) }
    }

    fun disconnectVpn() {
        viewModelScope.launch { vpnEngine.disconnect(userInitiated = true) }
    }

    fun addOrUpdateServer(
        existingId: Long = 0L,
        name: String,
        country: String,
        city: String,
        configText: String,
        priority: Int,
        isPreferred: Boolean,
        isEnabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val parsed = WireGuardConfigHelper.parseAndValidate(configText)
            if (parsed.isFailure) {
                onResult(Result.failure(parsed.exceptionOrNull()!!))
                return@launch
            }
            val summary = parsed.getOrThrow()
            val encrypted = CryptoManager.encryptString(configText.trim())
            val entity = ServerEntity(
                id = existingId,
                name = name.ifBlank { "WireGuard Server" },
                country = country.ifBlank { "Custom" },
                city = city.ifBlank { "Peer" },
                endpoint = summary.endpoint,
                publicKey = summary.peerPublicKey,
                encryptedConfigPayload = encrypted,
                isEnabled = isEnabled,
                isPreferred = isPreferred,
                priority = priority
            )
            withContext(Dispatchers.IO) {
                if (existingId > 0L) db.serverDao().update(entity) else db.serverDao().insert(entity)
            }
            onResult(Result.success(Unit))
        }
    }

    fun toggleServerEnabled(server: ServerEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.serverDao().update(server.copy(isEnabled = !server.isEnabled))
        }
    }

    fun setServerPreferred(server: ServerEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.serverDao().getAllOnce()
            all.forEach {
                db.serverDao().update(it.copy(isPreferred = it.id == server.id))
            }
            settingsStore.setSelectedServer(server.id, autoSelect = false)
        }
    }

    fun deleteServer(serverId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.serverDao().deleteById(serverId)
        }
    }

    fun testAllServers() {
        viewModelScope.launch { vpnEngine.testAllServersHealth() }
    }

    fun createPersonalDeviceProfile(deviceName: String, assignedAddress: String, dns: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val (priv, pub) = WireGuardConfigHelper.generateKeyPair()
            val encPriv = CryptoManager.encryptString(priv)
            db.deviceProfileDao().insert(
                DeviceProfileEntity(
                    deviceName = deviceName.ifBlank { "Personal Device" },
                    publicKey = pub,
                    encryptedPrivateKey = encPriv,
                    assignedAddress = assignedAddress.ifBlank { "10.66.66.2/32" },
                    dns = dns.ifBlank { "1.1.1.1" }
                )
            )
        }
    }

    fun deleteDeviceProfile(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.deviceProfileDao().deleteById(id)
        }
    }

    fun runSpeedTest() {
        viewModelScope.launch {
            val vpn = vpnState.value
            val isTunnelActive = vpn.status == com.example.vpn.VpnStatus.CONNECTED || vpn.status == com.example.vpn.VpnStatus.NO_INTERNET
            speedTestEngine.runSpeedTest(
                isVpnActive = isTunnelActive,
                serverLabel = if (isTunnelActive) vpn.activeServerName else "Direct Network"
            )
        }
    }

    fun runDiagnostics() {
        viewModelScope.launch { vpnEngine.runDiagnostics() }
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch(Dispatchers.IO) { db.diagnosticLogDao().clearAll() }
    }

    suspend fun importVaultMedia(uris: List<Uri>, albumId: Long): VaultImportResult {
        return vaultManager.importMediaUris(uris, albumId)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun importAudioUris(uris: List<Uri>, context: Context) {
        viewModelScope.launch {
            val count = musicController.importLocalAudioUris(uris)
            Toast.makeText(context, "Imported $count audio track(s)", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCleared() {
        gestureManager.stopListening()
        vaultManager.purgeTempDecryptedFiles()
        musicController.release()
        super.onCleared()
    }
}
