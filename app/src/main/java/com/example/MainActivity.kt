package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.AuthTarget
import com.example.ui.AppExperience
import com.example.ui.PrivateTab
import com.example.ui.SeptisViewModel
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.MusicPlayerScreen
import com.example.ui.screens.OwnerOnboardingScreen
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.SettingsAndGesturesScreen
import com.example.ui.screens.SheruSplashScreen
import com.example.ui.screens.SpeedTestAndStatsScreen
import com.example.ui.screens.VpnDashboardScreen
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.MusicGlow
import com.example.ui.theme.SeptisTheme
import com.example.ui.theme.VpnBackground
import com.example.ui.theme.VpnGlow
import com.example.ui.theme.VpnPrimary

class MainActivity : FragmentActivity() {

    private val viewModel: SeptisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val experience by viewModel.experience.collectAsStateWithLifecycle()
            val pendingAuthTarget by viewModel.pendingAuthTarget.collectAsStateWithLifecycle()
            val activePrivateTab by viewModel.activePrivateTab.collectAsStateWithLifecycle()

            // Protect recent-app snapshots when inside Vault, VPN, or Auth Gates
            LaunchedEffect(experience, pendingAuthTarget, settings.flagSecureEnabled) {
                val shouldSecure = settings.flagSecureEnabled &&
                    (experience == AppExperience.VAULT_HOME ||
                        experience == AppExperience.VPN_HOME ||
                        experience == AppExperience.APP_LAUNCH_GATE ||
                        pendingAuthTarget != null)
                if (shouldSecure) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Lifecycle observer for motion sensors and auto-lock on backgrounding
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> viewModel.gestureManager.startIfEnabled()
                        Lifecycle.Event.ON_PAUSE -> viewModel.gestureManager.stopListening()
                        Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // Request POST_NOTIFICATIONS cleanly once after entering Music Home
            var requestedNotifications by remember { mutableStateOf(false) }
            val notifPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(experience) {
                if (!requestedNotifications &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    experience == AppExperience.MUSIC_HOME &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    requestedNotifications = true
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            SeptisTheme(themeMode = settings.themeMode) {
                val splashProgress by viewModel.splashProgress.collectAsStateWithLifecycle()
                val tracks by viewModel.tracks.collectAsStateWithLifecycle()
                val playlists by viewModel.playlists.collectAsStateWithLifecycle()
                val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                val audioPermissionGranted by viewModel.audioPermissionGranted.collectAsStateWithLifecycle()
                val isScanningLibrary by viewModel.isScanningLibrary.collectAsStateWithLifecycle()
                val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
                val servers by viewModel.servers.collectAsStateWithLifecycle()
                val deviceProfiles by viewModel.deviceProfiles.collectAsStateWithLifecycle()
                val connectionLogs by viewModel.connectionLogs.collectAsStateWithLifecycle()
                val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
                val speedHistory by viewModel.speedHistory.collectAsStateWithLifecycle()
                val vaultAlbums by viewModel.vaultAlbums.collectAsStateWithLifecycle()
                val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
                val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
                val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

                if (pendingAuthTarget != null) {
                    val activeGate = pendingAuthTarget!!
                    if (activeGate != AuthTarget.APP_LAUNCH) {
                        BackHandler { viewModel.cancelAuthRequest() }
                    }
                    AuthGateScreen(
                        target = activeGate,
                        biometricEnabled = settings.biometricEnabled,
                        encryptedFaceTemplate = settings.encryptedFaceTemplate,
                        isLockedOut = { viewModel.securityController.isLockedOut() },
                        remainingLockoutSeconds = { viewModel.securityController.remainingLockoutSeconds() },
                        onSaveFaceTemplate = { template -> viewModel.saveFaceTemplate(template) },
                        onVerifyPinOnly = { pin -> viewModel.verifyPinOnly(pin) },
                        onAllStepsVerified = { verifiedTarget ->
                            viewModel.onAuthenticationSucceeded(verifiedTarget)
                        },
                        onCancel = if (activeGate == AuthTarget.APP_LAUNCH) null else {
                            { viewModel.cancelAuthRequest() }
                        }
                    )
                } else {
                    when (experience) {
                        AppExperience.SPLASH -> SheruSplashScreen(progress = splashProgress)

                        AppExperience.ONBOARDING -> OwnerOnboardingScreen(
                            onCompleteSetup = { pin, bio, launchFace, faceTemplate, vMode, vTaps, vCode, vpnMode, vpnTaps, vpnCode ->
                                viewModel.completeOnboarding(
                                    pin, bio, launchFace, faceTemplate, vMode, vTaps, vCode, vpnMode, vpnTaps, vpnCode
                                )
                            }
                        )

                        AppExperience.APP_LAUNCH_GATE -> AuthGateScreen(
                            target = AuthTarget.APP_LAUNCH,
                            biometricEnabled = settings.biometricEnabled,
                            encryptedFaceTemplate = settings.encryptedFaceTemplate,
                            isLockedOut = { viewModel.securityController.isLockedOut() },
                            remainingLockoutSeconds = { viewModel.securityController.remainingLockoutSeconds() },
                            onSaveFaceTemplate = { template -> viewModel.saveFaceTemplate(template) },
                            onVerifyPinOnly = { pin -> viewModel.verifyPinOnly(pin) },
                            onAllStepsVerified = { verifiedTarget ->
                                viewModel.onAuthenticationSucceeded(verifiedTarget)
                            },
                            onCancel = null
                        )

                        AppExperience.MUSIC_HOME -> MusicPlayerScreen(
                            settings = settings,
                            settingsStore = viewModel.settingsStore,
                            tracks = tracks,
                            playlists = playlists,
                            playbackState = playbackState,
                            audioPermissionGranted = audioPermissionGranted,
                            isScanningLibrary = isScanningLibrary,
                            musicController = viewModel.musicController,
                            onRefreshLocalMusic = { viewModel.refreshLocalMusic() },
                            onImportAudioUris = { uris -> viewModel.importAudioUris(uris, this@MainActivity) },
                            onThemeChange = { mode -> viewModel.setThemeMode(mode) },
                            onLauncherIconPresetChanged = { preset -> viewModel.setLauncherIconPreset(preset) },
                            onSecretTriggerActivated = {
                                viewModel.requestVaultAccessFromMusic()
                            }
                        )

                        AppExperience.VAULT_HOME -> {
                            BackHandler { viewModel.lockVaultAndReturnToMusic() }
                            PrivateVaultScreen(
                                settings = settings,
                                settingsStore = viewModel.settingsStore,
                                albums = vaultAlbums,
                                items = vaultItems,
                                vaultManager = viewModel.vaultManager,
                                backupManager = viewModel.backupManager,
                                onInteraction = { viewModel.securityController.recordInteraction() },
                                onUpdatePin = { newPin -> viewModel.updateOwnerPin(newPin) },
                                onSaveFaceTemplate = { template -> viewModel.saveFaceTemplate(template) },
                                onLockVault = { viewModel.lockVaultAndReturnToMusic() },
                                onHiddenNextLayerActivated = { viewModel.requestVpnAccessFromVault() }
                            )
                        }

                        AppExperience.VPN_HOME -> {
                            BackHandler {
                                if (activePrivateTab != PrivateTab.VPN_DASHBOARD) {
                                    viewModel.selectPrivateTab(PrivateTab.VPN_DASHBOARD)
                                } else {
                                    viewModel.lockVpnAndReturnToMusic()
                                }
                            }
                            VpnSuiteShell(
                                activeTab = activePrivateTab,
                                onSelectTab = { viewModel.selectPrivateTab(it) },
                                onLockAndReturnToMusic = { viewModel.lockVpnAndReturnToMusic() }
                            ) {
                                when (activePrivateTab) {
                                    PrivateTab.VPN_DASHBOARD -> VpnDashboardScreen(
                                        vpnState = vpnState,
                                        servers = servers,
                                        settings = settings,
                                        settingsStore = viewModel.settingsStore,
                                        onConnect = { id -> viewModel.connectVpn(id) },
                                        onDisconnect = { viewModel.disconnectVpn() },
                                        onRunDiagnostics = { viewModel.runDiagnostics() },
                                        onOpenSpeedTest = { viewModel.selectPrivateTab(PrivateTab.SPEED_AND_STATS) },
                                        onOpenSettings = { viewModel.selectPrivateTab(PrivateTab.SETTINGS) },
                                        onOpenAdmin = { viewModel.selectPrivateTab(PrivateTab.ADMIN_PANEL) }
                                    )

                                    PrivateTab.SPEED_AND_STATS -> SpeedTestAndStatsScreen(
                                        speedState = speedTestState,
                                        speedHistory = speedHistory,
                                        connectionLogs = connectionLogs,
                                        isVpnConnected = vpnState.status == com.example.vpn.VpnStatus.CONNECTED || vpnState.status == com.example.vpn.VpnStatus.NO_INTERNET,
                                        onRunSpeedTest = { viewModel.runSpeedTest() }
                                    )

                                    PrivateTab.SETTINGS -> SettingsAndGesturesScreen(
                                        settings = settings,
                                        settingsStore = viewModel.settingsStore,
                                        backupManager = viewModel.backupManager,
                                        servers = servers,
                                        installedApps = installedApps,
                                        hasAccelerometer = viewModel.gestureManager.hasAccelerometer,
                                        onRefreshInstalledApps = { viewModel.refreshInstalledApps() },
                                        onAddOrUpdateServer = { id, n, c, city, cfg, prio, pref, en, cb ->
                                            viewModel.addOrUpdateServer(id, n, c, city, cfg, prio, pref, en, cb)
                                        },
                                        onSaveFaceTemplate = { template -> viewModel.saveFaceTemplate(template) },
                                        onUpdatePin = { newPin -> viewModel.updateOwnerPin(newPin) },
                                        onSetExternalAction = { active -> viewModel.setExternalActionActive(active) },
                                        onBackToDashboard = { viewModel.selectPrivateTab(PrivateTab.VPN_DASHBOARD) }
                                    )

                                    PrivateTab.ADMIN_PANEL -> AdminPanelScreen(
                                        servers = servers,
                                        deviceProfiles = deviceProfiles,
                                        diagnosticLogs = diagnosticLogs,
                                        onAddOrUpdateServer = { id, n, c, city, cfg, prio, pref, en, cb ->
                                            viewModel.addOrUpdateServer(id, n, c, city, cfg, prio, pref, en, cb)
                                        },
                                        onToggleServerEnabled = { viewModel.toggleServerEnabled(it) },
                                        onSetPreferred = { viewModel.setServerPreferred(it) },
                                        onDeleteServer = { viewModel.deleteServer(it) },
                                        onTestAllServers = { viewModel.testAllServers() },
                                        onCreateDeviceProfile = { n, ip, dns -> viewModel.createPersonalDeviceProfile(n, ip, dns) },
                                        onDeleteDeviceProfile = { viewModel.deleteDeviceProfile(it) },
                                        onClearLogs = { viewModel.clearDiagnosticLogs() },
                                        onLockAdmin = {
                                            viewModel.securityController.lockAdminOnly()
                                            viewModel.selectPrivateTab(PrivateTab.VPN_DASHBOARD)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VpnSuiteShell(
    activeTab: PrivateTab,
    onSelectTab: (PrivateTab) -> Unit,
    onLockAndReturnToMusic: () -> Unit,
    content: @Composable () -> Unit
) {
    // Strictly VPN Suite navigation only — NO Vault tab or global module switcher
    val navItems = listOf(
        Triple(PrivateTab.VPN_DASHBOARD, "VPN", Icons.Default.Shield),
        Triple(PrivateTab.SPEED_AND_STATS, "Stats", Icons.Default.Speed),
        Triple(PrivateTab.SETTINGS, "Settings", Icons.Default.Settings),
        Triple(PrivateTab.ADMIN_PANEL, "Admin", Icons.Default.AdminPanelSettings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars,
            containerColor = VpnBackground,
            topBar = {
                TopAppBar(
                    modifier = Modifier.statusBarsPadding(),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = VpnBackground
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_septis_vpn),
                                contentDescription = "SEPTIS VPN",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .border(1.dp, VpnGlow.copy(alpha = 0.8f), RoundedCornerShape(9.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "SEPTIS VPN",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = CinzelFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = VpnGlow
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onLockAndReturnToMusic,
                            modifier = Modifier.testTag("lock_return_music_button")
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_music_player),
                                contentDescription = "Lock and return to Music Player",
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Music", color = MusicGlow)
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = VpnBackground) {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VpnGlow,
                                    selectedTextColor = VpnGlow,
                                    indicatorColor = VpnPrimary.copy(alpha = 0.26f),
                                    unselectedIconColor = Color.White.copy(alpha = 0.65f),
                                    unselectedTextColor = Color.White.copy(alpha = 0.65f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(containerColor = VpnBackground) {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = VpnGlow,
                                    selectedTextColor = VpnGlow,
                                    indicatorColor = VpnPrimary.copy(alpha = 0.26f),
                                    unselectedIconColor = Color.White.copy(alpha = 0.65f),
                                    unselectedTextColor = Color.White.copy(alpha = 0.65f)
                                )
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        content()
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    content()
                }
            }
        }
    }
}
