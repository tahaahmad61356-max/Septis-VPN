package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WifiLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.BackupManager
import com.example.data.local.FlipAction
import com.example.data.local.SecretTriggerMode
import com.example.data.local.SeptisSettings
import com.example.data.local.SeptisSettingsStore
import com.example.data.local.ServerEntity
import com.example.data.local.SplitTunnelMode
import com.example.data.local.ThemeMode
import com.example.security.CryptoManager
import com.example.security.FaceScanMode
import com.example.security.FaceScannerComponent
import com.example.sensors.InstalledAppInfo
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.launch

@Composable
fun SettingsAndGesturesScreen(
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    backupManager: BackupManager,
    servers: List<ServerEntity>,
    installedApps: List<InstalledAppInfo>,
    hasAccelerometer: Boolean,
    onRefreshInstalledApps: () -> Unit,
    onAddOrUpdateServer: (
        existingId: Long,
        name: String,
        country: String,
        city: String,
        configText: String,
        priority: Int,
        isPreferred: Boolean,
        isEnabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit,
    onSaveFaceTemplate: (String) -> Unit,
    onUpdatePin: (String) -> Unit,
    onSetExternalAction: (Boolean) -> Unit,
    onBackToDashboard: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showMenu by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAppPickerForShake by remember { mutableStateOf(false) }
    var showAppPickerForFlip by remember { mutableStateOf(false) }
    var showSplitTunnelDialog by remember { mutableStateOf(false) }
    var showSplitWarningConfirm by remember { mutableStateOf<SplitTunnelMode?>(null) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showProtocolConfigDialog by remember { mutableStateOf(false) }
    var showMtuDialog by remember { mutableStateOf(false) }
    var showTunnelConfigDialog by remember { mutableStateOf(false) }
    var showPrivateDnsDialog by remember { mutableStateOf(false) }
    var showTrustedNetworksDialog by remember { mutableStateOf(false) }
    var showKillSwitchDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showGesturesAndTriggersDialog by remember { mutableStateOf(false) }
    var showFaceEnrollDialog by remember { mutableStateOf(false) }

    var shakeSens by remember(settings.shakeSensitivity) { mutableFloatStateOf(settings.shakeSensitivity) }

    LaunchedEffect(Unit) {
        onRefreshInstalledApps()
    }

    fun updateVpnPrefs(
        autoConnectVpn: Boolean = settings.autoConnectVpn,
        autoReconnectVpn: Boolean = settings.autoReconnectVpn,
        wifiSecurityAlerts: Boolean = settings.wifiSecurityAlerts,
        autoConnectUntrustedWifi: Boolean = settings.autoConnectUntrustedWifi,
        useCustomDns: Boolean = settings.useCustomDns,
        customDns: String = settings.customDns,
        vpnMtu: Int = settings.vpnMtu,
        persistentKeepalive: Int = settings.persistentKeepalive,
        ipv4Enabled: Boolean = settings.ipv4Enabled,
        ipv6LeakProtection: Boolean = settings.ipv6LeakProtection,
        connectionTimeoutSec: Int = settings.connectionTimeoutSec
    ) {
        scope.launch {
            settingsStore.setVpnPreferences(
                autoConnect = autoConnectVpn,
                autoReconnect = autoReconnectVpn,
                wifiAlerts = wifiSecurityAlerts,
                autoUntrustedWifi = autoConnectUntrustedWifi,
                useCustomDns = useCustomDns,
                customDns = customDns,
                mtu = vpnMtu,
                keepalive = persistentKeepalive,
                ipv4 = ipv4Enabled,
                ipv6LeakProtection = ipv6LeakProtection,
                timeoutSec = connectionTimeoutSec
            )
        }
    }

    val cyanBorder = Color(0xFF00D4FF)
    val cyanToggle = Color(0xFF00C2FF)
    val cyanCardBg = Color(0xFF061329).copy(alpha = 0.92f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF020816), Color(0xFF041A36), Color(0xFF020917))
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: < VPN Settings [Bell] [More]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackToDashboard, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to VPN Dashboard", tint = Color.White)
                }
                Text(
                    text = "VPN Settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showNotificationsDialog = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Notifications, contentDescription = "VPN notifications settings", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More VPN settings", tint = Color.White)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Tunnel Server Config") },
                            onClick = { showMenu = false; showTunnelConfigDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Motion Gestures & Hidden Triggers") },
                            onClick = { showMenu = false; showGesturesAndTriggersDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Enroll Face Camera Profile") },
                            onClick = { showMenu = false; showFaceEnrollDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Change Owner PIN") },
                            onClick = { showMenu = false; showChangePinDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Encrypted Backup & Restore") },
                            onClick = { showMenu = false; showBackupDialog = true }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Banner Card: SEPTIS VPN • Secure • Private • Unlimited
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF04224A), Color(0xFF051836), Color(0xFF030F22))
                                )
                            )
                            .border(1.2.dp, cyanBorder.copy(alpha = 0.78f), RoundedCornerShape(22.dp))
                    ) {
                        // Subtle digital globe mesh on right
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val cx = size.width * 0.84f
                            val cy = size.height * 0.54f
                            val r = size.height * 0.62f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(cyanBorder.copy(alpha = 0.28f), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = r * 1.4f
                                ),
                                radius = r * 1.4f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = cyanBorder.copy(alpha = 0.28f),
                                radius = r,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            drawCircle(
                                color = cyanBorder.copy(alpha = 0.22f),
                                radius = r * 0.65f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .shadow(16.dp, CircleShape, ambientColor = cyanBorder, spotColor = cyanBorder)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF0077CC), Color(0xFF00D4FF))))
                                    .border(2.dp, Color(0xFF80F0FF), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF02203B), modifier = Modifier.size(16.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("SEPTIS", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                    Text("VPN", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = CyberCyan)
                                }
                                Text(
                                    "Secure • Private • Unlimited",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "${servers.count { it.isEnabled }} active node(s) configured",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan
                                )
                            }
                        }
                    }
                }

                // Card 1: Connection
                item {
                    NeonSettingsCard(
                        title = "Connection",
                        icon = Icons.Default.SignalCellularAlt,
                        accent = cyanBorder,
                        borderColor = cyanBorder,
                        backgroundColor = cyanCardBg
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Default.PowerSettingsNew,
                            iconTint = cyanBorder,
                            title = "Auto Connect",
                            checked = settings.autoConnectUntrustedWifi,
                            switchColor = cyanToggle,
                            onCheckedChange = { updateVpnPrefs(autoConnectUntrustedWifi = it) }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Autorenew,
                            iconTint = cyanBorder,
                            title = "Connect on Startup",
                            checked = settings.autoConnectVpn,
                            switchColor = cyanToggle,
                            onCheckedChange = { updateVpnPrefs(autoConnectVpn = it) }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Autorenew,
                            iconTint = cyanBorder,
                            title = "Auto Reconnect",
                            checked = settings.autoReconnectVpn,
                            switchColor = cyanToggle,
                            onCheckedChange = { updateVpnPrefs(autoReconnectVpn = it) }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsSwitchRow(
                            icon = Icons.Default.GppGood,
                            iconTint = cyanBorder,
                            title = "Kill Switch",
                            checked = settings.ipv6LeakProtection,
                            switchColor = cyanToggle,
                            onCheckedChange = { checked ->
                                updateVpnPrefs(ipv6LeakProtection = checked)
                                if (checked) showKillSwitchDialog = true
                            }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.WifiLock,
                            iconTint = cyanBorder,
                            title = "Trusted Networks",
                            valueText = settings.splitTunnelMode.name.lowercase().replace("_", " "),
                            onClick = { showTrustedNetworksDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.Timer,
                            iconTint = cyanBorder,
                            title = "Connection Timeout",
                            valueText = "${settings.connectionTimeoutSec} sec",
                            onClick = { showTimeoutDialog = true }
                        )
                    }
                }

                // Card 2: VPN Protocol
                item {
                    NeonSettingsCard(
                        title = "VPN Protocol",
                        icon = Icons.Default.Shield,
                        accent = cyanBorder,
                        borderColor = cyanBorder,
                        backgroundColor = cyanCardBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTunnelConfigDialog = true }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.VpnKey, contentDescription = null, tint = cyanBorder, modifier = Modifier.size(20.dp))
                            Text(
                                text = "WireGuard",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.RadioButtonChecked, contentDescription = "WireGuard selected", tint = cyanBorder)
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.Tune,
                            iconTint = cyanBorder,
                            title = "Protocol Configuration",
                            valueText = "Keepalive ${settings.persistentKeepalive}s",
                            onClick = { showProtocolConfigDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.SettingsEthernet,
                            iconTint = cyanBorder,
                            title = "MTU Settings",
                            valueText = "${settings.vpnMtu}",
                            onClick = { showMtuDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.Router,
                            iconTint = cyanBorder,
                            title = "Tunnel Configuration",
                            valueText = "${servers.size} server(s)",
                            onClick = { showTunnelConfigDialog = true }
                        )
                    }
                }

                // Card 3: Privacy & Security
                item {
                    NeonSettingsCard(
                        title = "Privacy & Security",
                        icon = Icons.Default.Lock,
                        accent = cyanBorder,
                        borderColor = cyanBorder,
                        backgroundColor = cyanCardBg
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Default.Dns,
                            iconTint = cyanBorder,
                            title = "DNS Protection",
                            checked = settings.useCustomDns,
                            switchColor = cyanToggle,
                            onCheckedChange = { updateVpnPrefs(useCustomDns = it) }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.Dns,
                            iconTint = cyanBorder,
                            title = "Private DNS",
                            valueText = if (settings.useCustomDns && settings.customDns.isNotBlank()) settings.customDns else "Automatic",
                            onClick = { showPrivateDnsDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsSwitchRow(
                            icon = Icons.Default.VerifiedUser,
                            iconTint = cyanBorder,
                            title = "IPv6 Protection",
                            checked = settings.ipv6LeakProtection,
                            switchColor = cyanToggle,
                            onCheckedChange = { updateVpnPrefs(ipv6LeakProtection = it) }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsSwitchRow(
                            icon = Icons.Default.Security,
                            iconTint = cyanBorder,
                            title = "Leak Protection",
                            checked = settings.flagSecureEnabled,
                            switchColor = cyanToggle,
                            onCheckedChange = { flag ->
                                scope.launch {
                                    settingsStore.setVaultSecurity(
                                        settings.vaultInactivityTimeoutSec,
                                        settings.lockOnBackground,
                                        flag
                                    )
                                }
                            }
                        )
                    }
                }

                // Card 4: Identity, Gestures & Backup
                item {
                    NeonSettingsCard(
                        title = "Identity, Gestures & Backup",
                        icon = Icons.Default.AdminPanelSettings,
                        accent = cyanBorder,
                        borderColor = cyanBorder,
                        backgroundColor = cyanCardBg
                    ) {
                        SettingsNavRow(
                            icon = Icons.Default.Face,
                            iconTint = cyanBorder,
                            title = "Face Verification Camera Profile",
                            valueText = if (settings.encryptedFaceTemplate.isNotBlank()) "Enrolled" else "Not Enrolled",
                            onClick = { showFaceEnrollDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.Gesture,
                            iconTint = cyanBorder,
                            title = "Motion Gestures & Hidden Triggers",
                            valueText = "",
                            onClick = { showGesturesAndTriggersDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.VpnKey,
                            iconTint = cyanBorder,
                            title = "Change Owner PIN / Password",
                            valueText = "",
                            onClick = { showChangePinDialog = true }
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        SettingsNavRow(
                            icon = Icons.Default.Security,
                            iconTint = cyanBorder,
                            title = "Encrypted Backup & Restore",
                            valueText = "",
                            onClick = { showBackupDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showTimeoutDialog) {
        val opts = listOf("10 sec" to 10, "15 sec" to 15, "30 sec" to 30, "45 sec" to 45)
        OptionPickerDialog(
            title = "Connection Timeout",
            options = opts.map { it.first },
            selected = "${settings.connectionTimeoutSec} sec",
            onSelect = { label ->
                val sec = opts.firstOrNull { it.first == label }?.second ?: 15
                updateVpnPrefs(connectionTimeoutSec = sec)
                showTimeoutDialog = false
            },
            onDismiss = { showTimeoutDialog = false }
        )
    }

    if (showMtuDialog) {
        var mtuDraft by remember(settings.vpnMtu) { mutableStateOf(settings.vpnMtu.toString()) }
        AlertDialog(
            onDismissRequest = { showMtuDialog = false },
            title = { Text("WireGuard MTU Settings") },
            text = {
                OutlinedTextField(
                    value = mtuDraft,
                    onValueChange = { mtuDraft = it },
                    label = { Text("MTU (1200–1500)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = mtuDraft.toIntOrNull()?.coerceIn(1200, 1500) ?: 1280
                    updateVpnPrefs(vpnMtu = m)
                    showMtuDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showMtuDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPrivateDnsDialog) {
        var dnsDraft by remember(settings.customDns) { mutableStateOf(settings.customDns) }
        AlertDialog(
            onDismissRequest = { showPrivateDnsDialog = false },
            title = { Text("Private DNS Override") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter comma-separated DNS servers to override the WireGuard .conf DNS.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = dnsDraft,
                        onValueChange = { dnsDraft = it },
                        label = { Text("DNS Servers (e.g. 1.1.1.1, 9.9.9.9)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    updateVpnPrefs(useCustomDns = true, customDns = dnsDraft)
                    showPrivateDnsDialog = false
                }) { Text("Apply DNS") }
            },
            dismissButton = {
                TextButton(onClick = {
                    updateVpnPrefs(useCustomDns = false)
                    showPrivateDnsDialog = false
                }) { Text("Use Automatic") }
            }
        )
    }

    if (showProtocolConfigDialog) {
        var keepaliveDraft by remember(settings.persistentKeepalive) { mutableStateOf(settings.persistentKeepalive.toString()) }
        AlertDialog(
            onDismissRequest = { showProtocolConfigDialog = false },
            title = { Text("WireGuard Protocol Configuration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = keepaliveDraft,
                        onValueChange = { keepaliveDraft = it },
                        label = { Text("Persistent Keepalive (sec)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow IPv4 Tunnel Traffic")
                        Switch(
                            checked = settings.ipv4Enabled,
                            onCheckedChange = { updateVpnPrefs(ipv4Enabled = it) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    updateVpnPrefs(persistentKeepalive = keepaliveDraft.toIntOrNull()?.coerceIn(0, 120) ?: 25)
                    showProtocolConfigDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProtocolConfigDialog = false }) { Text("Close") }
            }
        )
    }

    if (showTunnelConfigDialog) {
        val activeServer = servers.firstOrNull { it.id == settings.selectedServerId }
            ?: servers.firstOrNull { it.isPreferred }
            ?: servers.firstOrNull()
        var srvName by remember(activeServer) { mutableStateOf(activeServer?.name ?: "") }
        var srvCountry by remember(activeServer) { mutableStateOf(activeServer?.country ?: "") }
        var srvCity by remember(activeServer) { mutableStateOf(activeServer?.city ?: "") }
        var confDraft by remember(activeServer) {
            mutableStateOf(
                activeServer?.let { runCatching { CryptoManager.decryptString(it.encryptedConfigPayload) }.getOrDefault("") }
                    ?: ""
            )
        }
        var editorError by remember { mutableStateOf<String?>(null) }

        val confFileLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            onSetExternalAction(false)
            if (uri != null) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                }.onSuccess { text ->
                    if (text.contains("[Interface]") || text.contains("[Peer]")) {
                        confDraft = text
                        editorError = null
                        Toast.makeText(context, "WireGuard .conf imported successfully", Toast.LENGTH_SHORT).show()
                    } else {
                        editorError = "Invalid WireGuard configuration format"
                    }
                }.onFailure {
                    editorError = "Unable to read .conf file: ${it.message}"
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showTunnelConfigDialog = false },
            title = { Text("WireGuard Tunnel Configuration") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Import a genuine WireGuard .conf file or paste your [Interface] and [Peer] parameters below.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            onSetExternalAction(true)
                            confFileLauncher.launch(arrayOf("*/*", "text/plain", "application/octet-stream"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import .conf File")
                    }
                    OutlinedTextField(value = srvName, onValueChange = { srvName = it }, label = { Text("Server Label") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = srvCountry, onValueChange = { srvCountry = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = srvCity, onValueChange = { srvCity = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = confDraft,
                        onValueChange = { confDraft = it; editorError = null },
                        label = { Text("[Interface] & [Peer] WireGuard Config") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (editorError != null) {
                        Text(editorError!!, color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddOrUpdateServer(
                        activeServer?.id ?: 0L,
                        srvName,
                        srvCountry,
                        srvCity,
                        confDraft,
                        activeServer?.priority ?: 100,
                        true,
                        true
                    ) { res ->
                        if (res.isSuccess) {
                            Toast.makeText(context, "WireGuard tunnel configuration saved", Toast.LENGTH_SHORT).show()
                            showTunnelConfigDialog = false
                        } else {
                            editorError = res.exceptionOrNull()?.message ?: "Invalid WireGuard configuration"
                        }
                    }
                }) { Text("Validate & Save") }
            },
            dismissButton = {
                TextButton(onClick = { showTunnelConfigDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTrustedNetworksDialog) {
        AlertDialog(
            onDismissRequest = { showTrustedNetworksDialog = false },
            title = { Text("Trusted Networks & Split Tunneling") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unsecured Wi-Fi Alerts", style = MaterialTheme.typography.titleSmall)
                            Text("Warn when captive or unvalidated Wi-Fi is detected", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = settings.wifiSecurityAlerts,
                            onCheckedChange = { updateVpnPrefs(wifiSecurityAlerts = it) }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showTrustedNetworksDialog = false
                            showSplitTunnelDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Configure Split Tunneling (${settings.splitTunnelMode.name})")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrustedNetworksDialog = false }) { Text("Done") }
            }
        )
    }

    if (showKillSwitchDialog) {
        AlertDialog(
            onDismissRequest = { showKillSwitchDialog = false },
            title = { Text("Android System Kill Switch") },
            text = {
                Text(
                    "For strict OS-level traffic blocking when the WireGuard tunnel restarts, enable 'Always-on VPN' and 'Block connections without VPN' in Android VPN Settings."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showKillSwitchDialog = false
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("Open Android VPN Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showKillSwitchDialog = false }) { Text("Done") }
            }
        )
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("VPN & Security Notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("VPN Connection Events")
                        Switch(
                            checked = settings.notifyVpnEvents,
                            onCheckedChange = { scope.launch { settingsStore.setNotifications(it, settings.notifySecurityAlerts) } }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Security & Wi-Fi Alerts")
                        Switch(
                            checked = settings.notifySecurityAlerts,
                            onCheckedChange = { scope.launch { settingsStore.setNotifications(settings.notifyVpnEvents, it) } }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Done") }
            }
        )
    }

    if (showFaceEnrollDialog) {
        AlertDialog(
            onDismissRequest = { showFaceEnrollDialog = false },
            title = { Text("Owner Face Profile Enrollment") },
            text = {
                FaceScannerComponent(
                    mode = FaceScanMode.ENROLL,
                    encryptedFaceTemplate = settings.encryptedFaceTemplate,
                    accentColor = cyanBorder,
                    onVerificationSuccess = {},
                    onEnrollmentCompleted = { encrypted ->
                        onSaveFaceTemplate(encrypted)
                        Toast.makeText(context, "Face template encrypted & saved", Toast.LENGTH_SHORT).show()
                        showFaceEnrollDialog = false
                    },
                    onVerificationFailed = { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showFaceEnrollDialog = false }) { Text("Close") }
            }
        )
    }

    if (showGesturesAndTriggersDialog) {
        var secretCodeDraft by remember(settings.secretCode) { mutableStateOf(settings.secretCode) }
        var vpnCodeDraft by remember(settings.vpnHiddenCode) { mutableStateOf(settings.vpnHiddenCode) }
        AlertDialog(
            onDismissRequest = { showGesturesAndTriggersDialog = false },
            title = { Text("Security, Triggers & Motion") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Appearance Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { scope.launch { settingsStore.setThemeMode(mode) } },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("App Launch Face Auth", modifier = Modifier.weight(1f))
                        Switch(checked = settings.requireLaunchFaceAuth, onCheckedChange = { scope.launch { settingsStore.setRequireLaunchFaceAuth(it) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Biometric Prompts", modifier = Modifier.weight(1f))
                        Switch(checked = settings.biometricEnabled, onCheckedChange = { scope.launch { settingsStore.setBiometricEnabled(it) } })
                    }

                    Text("Hidden Vault Trigger (in Music Settings)", style = MaterialTheme.typography.titleSmall)
                    SecretTriggerMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { settingsStore.setSecretTrigger(mode, settings.secretTapCount, secretCodeDraft, settings.stealthHideHints) }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.secretTriggerMode == mode,
                                onClick = { scope.launch { settingsStore.setSecretTrigger(mode, settings.secretTapCount, secretCodeDraft, settings.stealthHideHints) } }
                            )
                            Text(
                                when (mode) {
                                    SecretTriggerMode.HEADER_TAP_SEQUENCE -> "Tap Diagnostics (${settings.secretTapCount}x)"
                                    SecretTriggerMode.SEARCH_SECRET_CODE -> "Music Search / Calibration Code"
                                    SecretTriggerMode.LONG_PRESS_CREST -> "Long-press Diagnostics (2s)"
                                }
                            )
                        }
                    }
                    if (settings.secretTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                        OutlinedTextField(
                            value = secretCodeDraft,
                            onValueChange = { secretCodeDraft = it },
                            label = { Text("Vault Code") },
                            singleLine = true
                        )
                        Button(onClick = {
                            scope.launch { settingsStore.setSecretTrigger(settings.secretTriggerMode, settings.secretTapCount, secretCodeDraft, settings.stealthHideHints) }
                        }) { Text("Save Vault Code") }
                    }

                    Text("Hidden VPN Trigger (in Vault Settings)", style = MaterialTheme.typography.titleSmall)
                    SecretTriggerMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { scope.launch { settingsStore.setVpnHiddenTrigger(mode, settings.vpnHiddenTapCount, vpnCodeDraft) } },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.vpnHiddenTriggerMode == mode,
                                onClick = { scope.launch { settingsStore.setVpnHiddenTrigger(mode, settings.vpnHiddenTapCount, vpnCodeDraft) } }
                            )
                            Text(
                                when (mode) {
                                    SecretTriggerMode.HEADER_TAP_SEQUENCE -> "Tap Integrity Audit (${settings.vpnHiddenTapCount}x)"
                                    SecretTriggerMode.SEARCH_SECRET_CODE -> "Vault Search / Audit Code"
                                    SecretTriggerMode.LONG_PRESS_CREST -> "Long-press Integrity Audit (2s)"
                                }
                            )
                        }
                    }
                    if (settings.vpnHiddenTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                        OutlinedTextField(
                            value = vpnCodeDraft,
                            onValueChange = { vpnCodeDraft = it },
                            label = { Text("VPN Code") },
                            singleLine = true
                        )
                        Button(onClick = {
                            scope.launch { settingsStore.setVpnHiddenTrigger(settings.vpnHiddenTriggerMode, settings.vpnHiddenTapCount, vpnCodeDraft) }
                        }) { Text("Save VPN Code") }
                    }

                    if (!hasAccelerometer) {
                        Text("Accelerometer unavailable on this device.", color = AmberWarning, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Shake Gesture", modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.shakeGestureEnabled,
                                onCheckedChange = { scope.launch { settingsStore.setShakeGesture(it, shakeSens, settings.shakeTargetPackage) } }
                            )
                        }
                        if (settings.shakeGestureEnabled) {
                            Slider(
                                value = shakeSens,
                                onValueChange = { shakeSens = it },
                                onValueChangeFinished = { scope.launch { settingsStore.setShakeGesture(true, shakeSens, settings.shakeTargetPackage) } },
                                valueRange = 1.6f..3.6f
                            )
                            OutlinedButton(onClick = { showAppPickerForShake = true }, modifier = Modifier.fillMaxWidth()) {
                                val lbl = installedApps.firstOrNull { it.packageName == settings.shakeTargetPackage }?.label ?: "Select Shake App"
                                Text("Shake App: $lbl")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Flip Gesture", modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.flipGestureEnabled,
                                onCheckedChange = { scope.launch { settingsStore.setFlipGesture(it, settings.flipAction, settings.flipTargetPackage) } }
                            )
                        }
                        if (settings.flipGestureEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FlipAction.entries.forEach { act ->
                                    FilterChip(
                                        selected = settings.flipAction == act,
                                        onClick = { scope.launch { settingsStore.setFlipGesture(true, act, settings.flipTargetPackage) } },
                                        label = {
                                            Text(
                                                when (act) {
                                                    FlipAction.SWITCH_TO_TARGET_APP -> "Switch"
                                                    FlipAction.RETURN_TO_MUSIC -> "Music"
                                                    FlipAction.PAUSE_MUSIC -> "Pause"
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                            if (settings.flipAction == FlipAction.SWITCH_TO_TARGET_APP) {
                                OutlinedButton(onClick = { showAppPickerForFlip = true }, modifier = Modifier.fillMaxWidth()) {
                                    val lbl = installedApps.firstOrNull { it.packageName == settings.flipTargetPackage }?.label ?: "Select Flip App"
                                    Text("Flip App: $lbl")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGesturesAndTriggersDialog = false }) { Text("Done") }
            }
        )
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
                    "Apps excluded from the WireGuard tunnel will send traffic directly over your ISP or Wi-Fi without VPN encryption. Confirm enabling ${targetMode.name}?"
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
