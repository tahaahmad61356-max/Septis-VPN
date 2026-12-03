package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.septisDataStore: DataStore<Preferences> by preferencesDataStore(name = "septis_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class SecretTriggerMode { HEADER_TAP_SEQUENCE, SEARCH_SECRET_CODE, LONG_PRESS_CREST }
enum class SplitTunnelMode { DISABLED, BYPASS_SELECTED, ONLY_SELECTED }
enum class FlipAction { SWITCH_TO_TARGET_APP, RETURN_TO_MUSIC, PAUSE_MUSIC }

data class SeptisSettings(
    val onboardingComplete: Boolean = false,
    val ownerPinHash: String = "",
    val ownerPinSalt: String = "",
    val biometricEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val secretTriggerMode: SecretTriggerMode = SecretTriggerMode.HEADER_TAP_SEQUENCE,
    val secretTapCount: Int = 5,
    val secretCode: String = "#7378",
    val stealthHideHints: Boolean = false,
    val vaultInactivityTimeoutSec: Int = 120,
    val lockOnBackground: Boolean = true,
    val flagSecureEnabled: Boolean = true,
    val autoConnectVpn: Boolean = false,
    val autoReconnectVpn: Boolean = true,
    val wifiSecurityAlerts: Boolean = true,
    val autoConnectUntrustedWifi: Boolean = false,
    val customDns: String = "1.1.1.1, 1.0.0.1",
    val useCustomDns: Boolean = false,
    val vpnMtu: Int = 1280,
    val persistentKeepalive: Int = 25,
    val ipv4Enabled: Boolean = true,
    val ipv6LeakProtection: Boolean = true,
    val connectionTimeoutSec: Int = 15,
    val splitTunnelMode: SplitTunnelMode = SplitTunnelMode.DISABLED,
    val splitTunnelPackages: Set<String> = emptySet(),
    val shakeGestureEnabled: Boolean = false,
    val shakeSensitivity: Float = 2.4f,
    val shakeTargetPackage: String = "",
    val flipGestureEnabled: Boolean = false,
    val flipAction: FlipAction = FlipAction.SWITCH_TO_TARGET_APP,
    val flipTargetPackage: String = "",
    val notifyVpnEvents: Boolean = true,
    val notifySecurityAlerts: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val lastBackupTimestamp: Long = 0L,
    val selectedServerId: Long = -1L,
    val autoSelectServer: Boolean = true,
    val activeDeviceName: String = "Primary Android Device",
    val requireLaunchFaceAuth: Boolean = true,
    val vpnHiddenTriggerMode: SecretTriggerMode = SecretTriggerMode.HEADER_TAP_SEQUENCE,
    val vpnHiddenTapCount: Int = 5,
    val vpnHiddenCode: String = "#8489",
    val launcherIconPreset: String = "PURPLE_MUSIC",
    val encryptedFaceTemplate: String = "",
    val musicAudioQuality: String = "High Quality",
    val musicPlaybackSpeed: Float = 1.0f,
    val musicGaplessPlayback: Boolean = true,
    val musicCrossfadeSec: Int = 5,
    val musicRememberPosition: Boolean = true,
    val musicAutoPlay: Boolean = false,
    val musicVolumeNormalization: Boolean = true,
    val musicEqPreset: String = "Neon Bass",
    val musicBassBoost: Boolean = true,
    val musicVirtualizer: String = "Wide Stereo",
    val musicReverb: String = "Off"
)

class SeptisSettingsStore(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val OWNER_PIN_HASH = stringPreferencesKey("owner_pin_hash")
        val OWNER_PIN_SALT = stringPreferencesKey("owner_pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SECRET_TRIGGER_MODE = stringPreferencesKey("secret_trigger_mode")
        val SECRET_TAP_COUNT = intPreferencesKey("secret_tap_count")
        val SECRET_CODE = stringPreferencesKey("secret_code")
        val STEALTH_HIDE_HINTS = booleanPreferencesKey("stealth_hide_hints")
        val VAULT_TIMEOUT_SEC = intPreferencesKey("vault_timeout_sec")
        val LOCK_ON_BACKGROUND = booleanPreferencesKey("lock_on_background")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val AUTO_CONNECT_VPN = booleanPreferencesKey("auto_connect_vpn")
        val AUTO_RECONNECT_VPN = booleanPreferencesKey("auto_reconnect_vpn")
        val WIFI_SECURITY_ALERTS = booleanPreferencesKey("wifi_security_alerts")
        val AUTO_CONNECT_UNTRUSTED_WIFI = booleanPreferencesKey("auto_connect_untrusted_wifi")
        val CUSTOM_DNS = stringPreferencesKey("custom_dns")
        val USE_CUSTOM_DNS = booleanPreferencesKey("use_custom_dns")
        val VPN_MTU = intPreferencesKey("vpn_mtu")
        val PERSISTENT_KEEPALIVE = intPreferencesKey("persistent_keepalive")
        val IPV4_ENABLED = booleanPreferencesKey("ipv4_enabled")
        val IPV6_LEAK_PROTECTION = booleanPreferencesKey("ipv6_leak_protection")
        val CONNECTION_TIMEOUT_SEC = intPreferencesKey("connection_timeout_sec")
        val SPLIT_TUNNEL_MODE = stringPreferencesKey("split_tunnel_mode")
        val SPLIT_TUNNEL_PACKAGES = stringSetPreferencesKey("split_tunnel_packages")
        val SHAKE_ENABLED = booleanPreferencesKey("shake_enabled")
        val SHAKE_SENSITIVITY = floatPreferencesKey("shake_sensitivity")
        val SHAKE_TARGET_PACKAGE = stringPreferencesKey("shake_target_package")
        val FLIP_ENABLED = booleanPreferencesKey("flip_enabled")
        val FLIP_ACTION = stringPreferencesKey("flip_action")
        val FLIP_TARGET_PACKAGE = stringPreferencesKey("flip_target_package")
        val NOTIFY_VPN_EVENTS = booleanPreferencesKey("notify_vpn_events")
        val NOTIFY_SECURITY_ALERTS = booleanPreferencesKey("notify_security_alerts")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val SELECTED_SERVER_ID = longPreferencesKey("selected_server_id")
        val AUTO_SELECT_SERVER = booleanPreferencesKey("auto_select_server")
        val ACTIVE_DEVICE_NAME = stringPreferencesKey("active_device_name")
        val REQUIRE_LAUNCH_FACE_AUTH = booleanPreferencesKey("require_launch_face_auth")
        val VPN_HIDDEN_TRIGGER_MODE = stringPreferencesKey("vpn_hidden_trigger_mode")
        val VPN_HIDDEN_TAP_COUNT = intPreferencesKey("vpn_hidden_tap_count")
        val VPN_HIDDEN_CODE = stringPreferencesKey("vpn_hidden_code")
        val LAUNCHER_ICON_PRESET = stringPreferencesKey("launcher_icon_preset")
        val ENCRYPTED_FACE_TEMPLATE = stringPreferencesKey("encrypted_face_template")
        val MUSIC_AUDIO_QUALITY = stringPreferencesKey("music_audio_quality")
        val MUSIC_PLAYBACK_SPEED = floatPreferencesKey("music_playback_speed")
        val MUSIC_GAPLESS = booleanPreferencesKey("music_gapless")
        val MUSIC_CROSSFADE_SEC = intPreferencesKey("music_crossfade_sec")
        val MUSIC_REMEMBER_POS = booleanPreferencesKey("music_remember_pos")
        val MUSIC_AUTO_PLAY = booleanPreferencesKey("music_auto_play")
        val MUSIC_VOL_NORM = booleanPreferencesKey("music_vol_norm")
        val MUSIC_EQ_PRESET = stringPreferencesKey("music_eq_preset")
        val MUSIC_BASS_BOOST = booleanPreferencesKey("music_bass_boost")
        val MUSIC_VIRTUALIZER = stringPreferencesKey("music_virtualizer")
        val MUSIC_REVERB = stringPreferencesKey("music_reverb")
    }

    val settingsFlow: Flow<SeptisSettings> = context.septisDataStore.data.map { prefs ->
        SeptisSettings(
            onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
            ownerPinHash = prefs[Keys.OWNER_PIN_HASH] ?: "",
            ownerPinSalt = prefs[Keys.OWNER_PIN_SALT] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "DARK") }.getOrDefault(ThemeMode.DARK),
            secretTriggerMode = runCatching { SecretTriggerMode.valueOf(prefs[Keys.SECRET_TRIGGER_MODE] ?: "HEADER_TAP_SEQUENCE") }.getOrDefault(SecretTriggerMode.HEADER_TAP_SEQUENCE),
            secretTapCount = prefs[Keys.SECRET_TAP_COUNT] ?: 5,
            secretCode = prefs[Keys.SECRET_CODE] ?: "#7378",
            stealthHideHints = prefs[Keys.STEALTH_HIDE_HINTS] ?: false,
            vaultInactivityTimeoutSec = prefs[Keys.VAULT_TIMEOUT_SEC] ?: 120,
            lockOnBackground = prefs[Keys.LOCK_ON_BACKGROUND] ?: true,
            flagSecureEnabled = prefs[Keys.FLAG_SECURE_ENABLED] ?: true,
            autoConnectVpn = prefs[Keys.AUTO_CONNECT_VPN] ?: false,
            autoReconnectVpn = prefs[Keys.AUTO_RECONNECT_VPN] ?: true,
            wifiSecurityAlerts = prefs[Keys.WIFI_SECURITY_ALERTS] ?: true,
            autoConnectUntrustedWifi = prefs[Keys.AUTO_CONNECT_UNTRUSTED_WIFI] ?: false,
            customDns = prefs[Keys.CUSTOM_DNS] ?: "1.1.1.1, 1.0.0.1",
            useCustomDns = prefs[Keys.USE_CUSTOM_DNS] ?: false,
            vpnMtu = prefs[Keys.VPN_MTU] ?: 1280,
            persistentKeepalive = prefs[Keys.PERSISTENT_KEEPALIVE] ?: 25,
            ipv4Enabled = prefs[Keys.IPV4_ENABLED] ?: true,
            ipv6LeakProtection = prefs[Keys.IPV6_LEAK_PROTECTION] ?: true,
            connectionTimeoutSec = prefs[Keys.CONNECTION_TIMEOUT_SEC] ?: 15,
            splitTunnelMode = runCatching { SplitTunnelMode.valueOf(prefs[Keys.SPLIT_TUNNEL_MODE] ?: "DISABLED") }.getOrDefault(SplitTunnelMode.DISABLED),
            splitTunnelPackages = prefs[Keys.SPLIT_TUNNEL_PACKAGES] ?: emptySet(),
            shakeGestureEnabled = prefs[Keys.SHAKE_ENABLED] ?: false,
            shakeSensitivity = prefs[Keys.SHAKE_SENSITIVITY] ?: 2.4f,
            shakeTargetPackage = prefs[Keys.SHAKE_TARGET_PACKAGE] ?: "",
            flipGestureEnabled = prefs[Keys.FLIP_ENABLED] ?: false,
            flipAction = runCatching { FlipAction.valueOf(prefs[Keys.FLIP_ACTION] ?: "SWITCH_TO_TARGET_APP") }.getOrDefault(FlipAction.SWITCH_TO_TARGET_APP),
            flipTargetPackage = prefs[Keys.FLIP_TARGET_PACKAGE] ?: "",
            notifyVpnEvents = prefs[Keys.NOTIFY_VPN_EVENTS] ?: true,
            notifySecurityAlerts = prefs[Keys.NOTIFY_SECURITY_ALERTS] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
            selectedServerId = prefs[Keys.SELECTED_SERVER_ID] ?: -1L,
            autoSelectServer = prefs[Keys.AUTO_SELECT_SERVER] ?: true,
            activeDeviceName = prefs[Keys.ACTIVE_DEVICE_NAME] ?: "Primary Android Device",
            requireLaunchFaceAuth = prefs[Keys.REQUIRE_LAUNCH_FACE_AUTH] ?: true,
            vpnHiddenTriggerMode = runCatching { SecretTriggerMode.valueOf(prefs[Keys.VPN_HIDDEN_TRIGGER_MODE] ?: "HEADER_TAP_SEQUENCE") }.getOrDefault(SecretTriggerMode.HEADER_TAP_SEQUENCE),
            vpnHiddenTapCount = prefs[Keys.VPN_HIDDEN_TAP_COUNT] ?: 5,
            vpnHiddenCode = prefs[Keys.VPN_HIDDEN_CODE] ?: "#8489",
            launcherIconPreset = prefs[Keys.LAUNCHER_ICON_PRESET] ?: "PURPLE_MUSIC",
            encryptedFaceTemplate = prefs[Keys.ENCRYPTED_FACE_TEMPLATE] ?: "",
            musicAudioQuality = prefs[Keys.MUSIC_AUDIO_QUALITY] ?: "High Quality",
            musicPlaybackSpeed = prefs[Keys.MUSIC_PLAYBACK_SPEED] ?: 1.0f,
            musicGaplessPlayback = prefs[Keys.MUSIC_GAPLESS] ?: true,
            musicCrossfadeSec = prefs[Keys.MUSIC_CROSSFADE_SEC] ?: 5,
            musicRememberPosition = prefs[Keys.MUSIC_REMEMBER_POS] ?: true,
            musicAutoPlay = prefs[Keys.MUSIC_AUTO_PLAY] ?: false,
            musicVolumeNormalization = prefs[Keys.MUSIC_VOL_NORM] ?: true,
            musicEqPreset = prefs[Keys.MUSIC_EQ_PRESET] ?: "Neon Bass",
            musicBassBoost = prefs[Keys.MUSIC_BASS_BOOST] ?: true,
            musicVirtualizer = prefs[Keys.MUSIC_VIRTUALIZER] ?: "Wide Stereo",
            musicReverb = prefs[Keys.MUSIC_REVERB] ?: "Off"
        )
    }

    suspend fun update(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.septisDataStore.edit { block(it) }
    }

    suspend fun setOwnerPin(hash: String, salt: String) = update {
        it[Keys.OWNER_PIN_HASH] = hash
        it[Keys.OWNER_PIN_SALT] = salt
        it[Keys.ONBOARDING_COMPLETE] = true
    }

    suspend fun setBiometricEnabled(enabled: Boolean) = update { it[Keys.BIOMETRIC_ENABLED] = enabled }
    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setSecretTrigger(mode: SecretTriggerMode, tapCount: Int, code: String, stealth: Boolean) = update {
        it[Keys.SECRET_TRIGGER_MODE] = mode.name
        it[Keys.SECRET_TAP_COUNT] = tapCount.coerceIn(3, 9)
        it[Keys.SECRET_CODE] = code.ifBlank { "#7378" }
        it[Keys.STEALTH_HIDE_HINTS] = stealth
    }
    suspend fun setVpnHiddenTrigger(mode: SecretTriggerMode, tapCount: Int, code: String) = update {
        it[Keys.VPN_HIDDEN_TRIGGER_MODE] = mode.name
        it[Keys.VPN_HIDDEN_TAP_COUNT] = tapCount.coerceIn(3, 9)
        it[Keys.VPN_HIDDEN_CODE] = code.ifBlank { "#8489" }
    }
    suspend fun setRequireLaunchFaceAuth(enabled: Boolean) = update {
        it[Keys.REQUIRE_LAUNCH_FACE_AUTH] = enabled
    }
    suspend fun setLauncherIconPreset(presetName: String) = update {
        it[Keys.LAUNCHER_ICON_PRESET] = presetName
    }
    suspend fun setVaultSecurity(timeoutSec: Int, lockOnBg: Boolean, flagSecure: Boolean) = update {
        it[Keys.VAULT_TIMEOUT_SEC] = timeoutSec
        it[Keys.LOCK_ON_BACKGROUND] = lockOnBg
        it[Keys.FLAG_SECURE_ENABLED] = flagSecure
    }
    suspend fun setVpnPreferences(
        autoConnect: Boolean,
        autoReconnect: Boolean,
        wifiAlerts: Boolean,
        autoUntrustedWifi: Boolean,
        useCustomDns: Boolean,
        customDns: String,
        mtu: Int,
        keepalive: Int,
        ipv4: Boolean,
        ipv6LeakProtection: Boolean,
        timeoutSec: Int
    ) = update {
        it[Keys.AUTO_CONNECT_VPN] = autoConnect
        it[Keys.AUTO_RECONNECT_VPN] = autoReconnect
        it[Keys.WIFI_SECURITY_ALERTS] = wifiAlerts
        it[Keys.AUTO_CONNECT_UNTRUSTED_WIFI] = autoUntrustedWifi
        it[Keys.USE_CUSTOM_DNS] = useCustomDns
        it[Keys.CUSTOM_DNS] = customDns
        it[Keys.VPN_MTU] = mtu.coerceIn(1200, 1500)
        it[Keys.PERSISTENT_KEEPALIVE] = keepalive.coerceIn(0, 120)
        it[Keys.IPV4_ENABLED] = ipv4
        it[Keys.IPV6_LEAK_PROTECTION] = ipv6LeakProtection
        it[Keys.CONNECTION_TIMEOUT_SEC] = timeoutSec.coerceIn(5, 60)
    }
    suspend fun setSplitTunneling(mode: SplitTunnelMode, packages: Set<String>) = update {
        it[Keys.SPLIT_TUNNEL_MODE] = mode.name
        it[Keys.SPLIT_TUNNEL_PACKAGES] = packages
    }
    suspend fun setShakeGesture(enabled: Boolean, sensitivity: Float, targetPackage: String) = update {
        it[Keys.SHAKE_ENABLED] = enabled
        it[Keys.SHAKE_SENSITIVITY] = sensitivity
        it[Keys.SHAKE_TARGET_PACKAGE] = targetPackage
    }
    suspend fun setFlipGesture(enabled: Boolean, action: FlipAction, targetPackage: String) = update {
        it[Keys.FLIP_ENABLED] = enabled
        it[Keys.FLIP_ACTION] = action.name
        it[Keys.FLIP_TARGET_PACKAGE] = targetPackage
    }
    suspend fun setNotifications(vpnEvents: Boolean, securityAlerts: Boolean) = update {
        it[Keys.NOTIFY_VPN_EVENTS] = vpnEvents
        it[Keys.NOTIFY_SECURITY_ALERTS] = securityAlerts
    }
    suspend fun setBackupConfig(autoBackup: Boolean, lastTs: Long? = null) = update {
        it[Keys.AUTO_BACKUP_ENABLED] = autoBackup
        if (lastTs != null) it[Keys.LAST_BACKUP_TS] = lastTs
    }
    suspend fun setSelectedServer(serverId: Long, autoSelect: Boolean) = update {
        it[Keys.SELECTED_SERVER_ID] = serverId
        it[Keys.AUTO_SELECT_SERVER] = autoSelect
    }
    suspend fun setActiveDeviceName(name: String) = update {
        it[Keys.ACTIVE_DEVICE_NAME] = name
    }
    suspend fun setFaceTemplate(encryptedTemplate: String) = update {
        it[Keys.ENCRYPTED_FACE_TEMPLATE] = encryptedTemplate
    }
    suspend fun setMusicPreferences(
        audioQuality: String,
        playbackSpeed: Float,
        gaplessPlayback: Boolean,
        crossfadeSec: Int,
        rememberPosition: Boolean,
        autoPlay: Boolean,
        volumeNormalization: Boolean,
        eqPreset: String,
        bassBoost: Boolean,
        virtualizer: String,
        reverb: String
    ) = update {
        it[Keys.MUSIC_AUDIO_QUALITY] = audioQuality
        it[Keys.MUSIC_PLAYBACK_SPEED] = playbackSpeed.coerceIn(0.5f, 2.0f)
        it[Keys.MUSIC_GAPLESS] = gaplessPlayback
        it[Keys.MUSIC_CROSSFADE_SEC] = crossfadeSec.coerceIn(0, 12)
        it[Keys.MUSIC_REMEMBER_POS] = rememberPosition
        it[Keys.MUSIC_AUTO_PLAY] = autoPlay
        it[Keys.MUSIC_VOL_NORM] = volumeNormalization
        it[Keys.MUSIC_EQ_PRESET] = eqPreset
        it[Keys.MUSIC_BASS_BOOST] = bassBoost
        it[Keys.MUSIC_VIRTUALIZER] = virtualizer
        it[Keys.MUSIC_REVERB] = reverb
    }
}
