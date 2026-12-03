package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BackupManager
import com.example.data.local.FlipAction
import com.example.data.local.SecretTriggerMode
import com.example.data.local.SeptisSettings
import com.example.data.local.SeptisSettingsStore
import com.example.data.local.SplitTunnelMode
import com.example.data.local.ThemeMode
import com.example.sensors.InstalledAppInfo
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.launch

@Composable
fun SettingsAndGesturesScreen(
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    backupManager: BackupManager,
    installedApps: List<InstalledAppInfo>,
    hasAccelerometer: Boolean,
    onRefreshInstalledApps: () -> Unit,
    onUpdatePin: (String) -> Unit
) {
    val scope = rememberCoroutineScope()

    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAppPickerForShake by remember { mutableStateOf(false) }
    var showAppPickerForFlip by remember { mutableStateOf(false) }
    var showSplitTunnelDialog by remember { mutableStateOf(false) }
    var showSplitWarningConfirm by remember { mutableStateOf<SplitTunnelMode?>(null) }
    var showBackupDialog by remember { mutableStateOf(false) }

    var dnsDraft by remember(settings.customDns) { mutableStateOf(settings.customDns) }
    var mtuDraft by remember(settings.vpnMtu) { mutableStateOf(settings.vpnMtu.toString()) }
    var keepaliveDraft by remember(settings.persistentKeepalive) { mutableStateOf(settings.persistentKeepalive.toString()) }
    var secretCodeDraft by remember(settings.secretCode) { mutableStateOf(settings.secretCode) }
    var shakeSens by remember(settings.shakeSensitivity) { mutableFloatStateOf(settings.shakeSensitivity) }

    LaunchedEffect(Unit) {
        onRefreshInstalledApps()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Theme & Appearance
        item {
            SettingsCard(title = "Theme & Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { scope.launch { settingsStore.setThemeMode(mode) } },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }

        // Authentication & Secret Access (Layer 1, 2, 3)
        item {
            SettingsCard(title = "3-Layer Authentication & Hidden Entries") {
                SwitchRow(
                    title = "App Launch Face Verification",
                    subtitle = "Require Face biometric (or configured fallback) before entering Music Player",
                    checked = settings.requireLaunchFaceAuth,
                    onCheckedChange = { scope.launch { settingsStore.setRequireLaunchFaceAuth(it) } }
                )
                SwitchRow(
                    title = "Biometric Hardware Prompts",
                    subtitle = "Use Android BiometricPrompt for Face & Fingerprint gates",
                    checked = settings.biometricEnabled,
                    onCheckedChange = { scope.launch { settingsStore.setBiometricEnabled(it) } }
                )
                OutlinedButton(onClick = { showChangePinDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Change Owner PIN / Password")
                }

                Text("Hidden Vault Trigger (in Music Settings)", style = MaterialTheme.typography.titleMedium)
                SecretTriggerMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    settingsStore.setSecretTrigger(
                                        mode,
                                        settings.secretTapCount,
                                        secretCodeDraft,
                                        settings.stealthHideHints
                                    )
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.secretTriggerMode == mode,
                            onClick = {
                                scope.launch {
                                    settingsStore.setSecretTrigger(
                                        mode,
                                        settings.secretTapCount,
                                        secretCodeDraft,
                                        settings.stealthHideHints
                                    )
                                }
                            }
                        )
                        Text(
                            when (mode) {
                                SecretTriggerMode.HEADER_TAP_SEQUENCE -> "Tap 'Audio Engine Diagnostics' (${settings.secretTapCount}×)"
                                SecretTriggerMode.SEARCH_SECRET_CODE -> "Music Search / Calibration Code"
                                SecretTriggerMode.LONG_PRESS_CREST -> "Long-press 'Audio Engine Diagnostics' (2s)"
                            }
                        )
                    }
                }
                if (settings.secretTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = secretCodeDraft,
                            onValueChange = { secretCodeDraft = it },
                            label = { Text("Vault Secret Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            scope.launch {
                                settingsStore.setSecretTrigger(
                                    settings.secretTriggerMode,
                                    settings.secretTapCount,
                                    secretCodeDraft,
                                    settings.stealthHideHints
                                )
                            }
                        }) { Text("Save") }
                    }
                }

                var vpnCodeDraft by remember(settings.vpnHiddenCode) { mutableStateOf(settings.vpnHiddenCode) }
                Text("Hidden VPN Trigger (in Vault Security Settings)", style = MaterialTheme.typography.titleMedium)
                SecretTriggerMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    settingsStore.setVpnHiddenTrigger(mode, settings.vpnHiddenTapCount, vpnCodeDraft)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.vpnHiddenTriggerMode == mode,
                            onClick = {
                                scope.launch {
                                    settingsStore.setVpnHiddenTrigger(mode, settings.vpnHiddenTapCount, vpnCodeDraft)
                                }
                            }
                        )
                        Text(
                            when (mode) {
                                SecretTriggerMode.HEADER_TAP_SEQUENCE -> "Tap 'Storage Integrity Audit' (${settings.vpnHiddenTapCount}×)"
                                SecretTriggerMode.SEARCH_SECRET_CODE -> "Vault Search / Audit Code"
                                SecretTriggerMode.LONG_PRESS_CREST -> "Long-press 'Storage Integrity Audit' (2s)"
                            }
                        )
                    }
                }
                if (settings.vpnHiddenTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = vpnCodeDraft,
                            onValueChange = { vpnCodeDraft = it },
                            label = { Text("VPN Secret Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            scope.launch {
                                settingsStore.setVpnHiddenTrigger(settings.vpnHiddenTriggerMode, settings.vpnHiddenTapCount, vpnCodeDraft)
                            }
                        }) { Text("Save") }
                    }
                }
            }
        }

        // Vault Security
        item {
            SettingsCard(title = "Vault Security & Privacy") {
                SwitchRow(
                    title = "Lock on Background",
                    subtitle = "Lock Vault & VPN suite immediately when leaving app",
                    checked = settings.lockOnBackground,
                    onCheckedChange = {
                        scope.launch { settingsStore.setVaultSecurity(settings.vaultInactivityTimeoutSec, it, settings.flagSecureEnabled) }
                    }
                )
                SwitchRow(
                    title = "Protect Recent-App Previews",
                    subtitle = "Enable Android FLAG_SECURE inside Vault, VPN & Admin",
                    checked = settings.flagSecureEnabled,
                    onCheckedChange = {
                        scope.launch { settingsStore.setVaultSecurity(settings.vaultInactivityTimeoutSec, settings.lockOnBackground, it) }
                    }
                )
                Text("Inactivity Auto-Lock Timeout", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30s", 120 to "2m", 300 to "5m", 900 to "15m").forEach { (sec, lbl) ->
                        FilterChip(
                            selected = settings.vaultInactivityTimeoutSec == sec,
                            onClick = {
                                scope.launch { settingsStore.setVaultSecurity(sec, settings.lockOnBackground, settings.flagSecureEnabled) }
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }

        // Motion Gestures (Shake & Phone Flip)
        item {
            SettingsCard(title = "Motion Gestures (Foreground Active)") {
                if (!hasAccelerometer) {
                    Text(
                        "Accelerometer sensor unavailable on this device. Motion gestures disabled.",
                        color = AmberWarning,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    SwitchRow(
                        title = "Shake Phone Gesture",
                        subtitle = "Shake firmly while app is open to launch a chosen app (never bypasses Auth)",
                        checked = settings.shakeGestureEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsStore.setShakeGesture(enabled, shakeSens, settings.shakeTargetPackage) }
                        }
                    )
                    if (settings.shakeGestureEnabled) {
                        Text("Threshold: ${"%.1f".format(shakeSens)}g", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = shakeSens,
                            onValueChange = { shakeSens = it },
                            onValueChangeFinished = {
                                scope.launch { settingsStore.setShakeGesture(true, shakeSens, settings.shakeTargetPackage) }
                            },
                            valueRange = 1.6f..3.6f
                        )
                        val shakeLabel = installedApps.firstOrNull { it.packageName == settings.shakeTargetPackage }?.label
                            ?: settings.shakeTargetPackage.ifBlank { "None selected" }
                        OutlinedButton(onClick = { showAppPickerForShake = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Shake Target App: $shakeLabel")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    SwitchRow(
                        title = "Phone Flip Gesture",
                        subtitle = "Deliberately flip face-down then back up within 3s",
                        checked = settings.flipGestureEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsStore.setFlipGesture(enabled, settings.flipAction, settings.flipTargetPackage) }
                        }
                    )
                    if (settings.flipGestureEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlipAction.entries.forEach { act ->
                                FilterChip(
                                    selected = settings.flipAction == act,
                                    onClick = { scope.launch { settingsStore.setFlipGesture(true, act, settings.flipTargetPackage) } },
                                    label = {
                                        Text(
                                            when (act) {
                                                FlipAction.SWITCH_TO_TARGET_APP -> "Switch App"
                                                FlipAction.RETURN_TO_MUSIC -> "To Music"
                                                FlipAction.PAUSE_MUSIC -> "Pause"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        if (settings.flipAction == FlipAction.SWITCH_TO_TARGET_APP) {
                            val flipLabel = installedApps.firstOrNull { it.packageName == settings.flipTargetPackage }?.label
                                ?: settings.flipTargetPackage.ifBlank { "None selected" }
                            OutlinedButton(onClick = { showAppPickerForFlip = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Flip Target App: $flipLabel")
                            }
                        }
                    }
                    Text(
                        "Note: Android restricts background sensor execution when force-stopped.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // VPN & Routing Settings
        item {
            SettingsCard(title = "VPN, DNS & Advanced Routing") {
                SwitchRow(
                    title = "Auto-Connect on Startup",
                    subtitle = "Automatically connect WireGuard when app starts",
                    checked = settings.autoConnectVpn,
                    onCheckedChange = { v ->
                        scope.launch {
                            settingsStore.setVpnPreferences(
                                v, settings.autoReconnectVpn, settings.wifiSecurityAlerts,
                                settings.autoConnectUntrustedWifi, settings.useCustomDns, settings.customDns,
                                settings.vpnMtu, settings.persistentKeepalive, settings.ipv4Enabled,
                                settings.ipv6LeakProtection, settings.connectionTimeoutSec
                            )
                        }
                    }
                )
                SwitchRow(
                    title = "Auto-Reconnect with Backoff",
                    subtitle = "Automatically recover dropped tunnels cleanly",
                    checked = settings.autoReconnectVpn,
                    onCheckedChange = { v ->
                        scope.launch {
                            settingsStore.setVpnPreferences(
                                settings.autoConnectVpn, v, settings.wifiSecurityAlerts,
                                settings.autoConnectUntrustedWifi, settings.useCustomDns, settings.customDns,
                                settings.vpnMtu, settings.persistentKeepalive, settings.ipv4Enabled,
                                settings.ipv6LeakProtection, settings.connectionTimeoutSec
                            )
                        }
                    }
                )
                SwitchRow(
                    title = "IPv6 Leak Protection",
                    subtitle = "Route or audit IPv6 traffic through WireGuard tunnel",
                    checked = settings.ipv6LeakProtection,
                    onCheckedChange = { v ->
                        scope.launch {
                            settingsStore.setVpnPreferences(
                                settings.autoConnectVpn, settings.autoReconnectVpn, settings.wifiSecurityAlerts,
                                settings.autoConnectUntrustedWifi, settings.useCustomDns, settings.customDns,
                                settings.vpnMtu, settings.persistentKeepalive, settings.ipv4Enabled,
                                v, settings.connectionTimeoutSec
                            )
                        }
                    }
                )
                SwitchRow(
                    title = "Custom DNS Override",
                    subtitle = "Override .conf DNS servers",
                    checked = settings.useCustomDns,
                    onCheckedChange = { v ->
                        scope.launch {
                            settingsStore.setVpnPreferences(
                                settings.autoConnectVpn, settings.autoReconnectVpn, settings.wifiSecurityAlerts,
                                settings.autoConnectUntrustedWifi, v, dnsDraft,
                                settings.vpnMtu, settings.persistentKeepalive, settings.ipv4Enabled,
                                settings.ipv6LeakProtection, settings.connectionTimeoutSec
                            )
                        }
                    }
                )
                OutlinedTextField(
                    value = dnsDraft,
                    onValueChange = { dnsDraft = it },
                    label = { Text("Custom DNS (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mtuDraft,
                        onValueChange = { mtuDraft = it },
                        label = { Text("MTU (1200-1500)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = keepaliveDraft,
                        onValueChange = { keepaliveDraft = it },
                        label = { Text("Keepalive (sec)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        scope.launch {
                            settingsStore.setVpnPreferences(
                                settings.autoConnectVpn,
                                settings.autoReconnectVpn,
                                settings.wifiSecurityAlerts,
                                settings.autoConnectUntrustedWifi,
                                settings.useCustomDns,
                                dnsDraft,
                                mtuDraft.toIntOrNull() ?: 1280,
                                keepaliveDraft.toIntOrNull() ?: 25,
                                settings.ipv4Enabled,
                                settings.ipv6LeakProtection,
                                settings.connectionTimeoutSec
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Routing Parameters") }

                OutlinedButton(
                    onClick = { showSplitTunnelDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Split Tunneling (${settings.splitTunnelMode.name})")
                }
            }
        }

        // Notifications & Backup & About
        item {
            SettingsCard(title = "Notifications, Backup & About") {
                SwitchRow(
                    title = "VPN Event Notifications",
                    subtitle = "Notify on connect, disconnect, and reconnect",
                    checked = settings.notifyVpnEvents,
                    onCheckedChange = { scope.launch { settingsStore.setNotifications(it, settings.notifySecurityAlerts) } }
                )
                SwitchRow(
                    title = "Security & Wi-Fi Alerts",
                    subtitle = "Warn on tunnel drops and captive Wi-Fi",
                    checked = settings.notifySecurityAlerts,
                    onCheckedChange = { scope.launch { settingsStore.setNotifications(settings.notifyVpnEvents, it) } }
                )
                OutlinedButton(onClick = { showBackupDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Encrypted Backup & Restore")
                }
                Text(
                    "SEPTIS VPN v1.0 • Local-First Privacy Suite\nWireGuard® Engine • Zero Tracking • No Cloud Accounts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Change Owner PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newPin, onValueChange = { newPin = it }, label = { Text("New PIN (min 4)") }, singleLine = true)
                    OutlinedTextField(value = confirm, onValueChange = { confirm = it }, label = { Text("Confirm PIN") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newPin.length >= 4 && newPin == confirm,
                    onClick = {
                        onUpdatePin(newPin)
                        showChangePinDialog = false
                    }
                ) { Text("Update PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAppPickerForShake || showAppPickerForFlip) {
        val forShake = showAppPickerForShake
        AlertDialog(
            onDismissRequest = { showAppPickerForShake = false; showAppPickerForFlip = false },
            title = { Text(if (forShake) "Select Shake Target App" else "Select Flip Target App") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(installedApps, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        if (forShake) {
                                            settingsStore.setShakeGesture(settings.shakeGestureEnabled, shakeSens, app.packageName)
                                        } else {
                                            settingsStore.setFlipGesture(settings.flipGestureEnabled, settings.flipAction, app.packageName)
                                        }
                                    }
                                    showAppPickerForShake = false
                                    showAppPickerForFlip = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(app.label, style = MaterialTheme.typography.titleMedium)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPickerForShake = false; showAppPickerForFlip = false }) { Text("Close") }
            }
        )
    }

    if (showSplitTunnelDialog) {
        var modeDraft by remember(settings.splitTunnelMode) { mutableStateOf(settings.splitTunnelMode) }
        var pkgsDraft by remember(settings.splitTunnelPackages) { mutableStateOf(settings.splitTunnelPackages) }
        AlertDialog(
            onDismissRequest = { showSplitTunnelDialog = false },
            title = { Text("Split Tunneling") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitTunnelMode.entries.forEach { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (m != SplitTunnelMode.DISABLED) {
                                        showSplitWarningConfirm = m
                                    } else {
                                        modeDraft = m
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = modeDraft == m, onClick = {
                                if (m != SplitTunnelMode.DISABLED) showSplitWarningConfirm = m else modeDraft = m
                            })
                            Text(
                                when (m) {
                                    SplitTunnelMode.DISABLED -> "Disabled (All apps protected)"
                                    SplitTunnelMode.BYPASS_SELECTED -> "Bypass selected apps"
                                    SplitTunnelMode.ONLY_SELECTED -> "Only selected apps use VPN"
                                }
                            )
                        }
                    }
                    if (modeDraft != SplitTunnelMode.DISABLED) {
                        LazyColumn(modifier = Modifier.height(200.dp)) {
                            items(installedApps, key = { it.packageName }) { app ->
                                val checked = app.packageName in pkgsDraft
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pkgsDraft = if (checked) pkgsDraft - app.packageName else pkgsDraft + app.packageName
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { c ->
                                            pkgsDraft = if (c) pkgsDraft + app.packageName else pkgsDraft - app.packageName
                                        }
                                    )
                                    Text(app.label, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { settingsStore.setSplitTunneling(modeDraft, pkgsDraft) }
                    showSplitTunnelDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSplitTunnelDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSplitWarningConfirm != null) {
        val targetMode = showSplitWarningConfirm!!
        AlertDialog(
            onDismissRequest = { showSplitWarningConfirm = null },
            title = { Text("Split Tunneling Security Notice") },
            text = {
                Text(
                    "Apps excluded from the WireGuard tunnel will send traffic directly over your ISP or Wi-Fi without VPN encryption. Confirm you want to enable ${targetMode.name}?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch { settingsStore.setSplitTunneling(targetMode, settings.splitTunnelPackages) }
                    showSplitWarningConfirm = null
                }) { Text("I Understand") }
            },
            dismissButton = {
                TextButton(onClick = { showSplitWarningConfirm = null }) { Text("Cancel") }
            }
        )
    }

    if (showBackupDialog) {
        VaultBackupDialog(backupManager = backupManager, onDismiss = { showBackupDialog = false })
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = RoyalGold)
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
