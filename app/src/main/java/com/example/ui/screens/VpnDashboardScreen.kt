package com.example.ui.screens

import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SeptisSettings
import com.example.data.local.SeptisSettingsStore
import com.example.data.local.ServerEntity
import com.example.ui.components.SheruAnimatedMascot
import com.example.ui.components.SheruSequence
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VpnBackground
import com.example.ui.theme.VpnGlow
import com.example.ui.theme.VpnPrimary
import com.example.ui.theme.VpnSecondary
import com.example.vpn.SeptisTileService
import com.example.vpn.VpnEngineState
import com.example.vpn.VpnStatus
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpnDashboardScreen(
    vpnState: VpnEngineState,
    servers: List<ServerEntity>,
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    onConnect: (Long?) -> Unit,
    onDisconnect: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onOpenSpeedTest: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showServerPicker by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showKillSwitchDialog by remember { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            onConnect(null)
        } else {
            Toast.makeText(context, "VPN permission is required to establish tunnel", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerConnect() {
        val prep = VpnService.prepare(context)
        if (prep != null) {
            vpnPermissionLauncher.launch(prep)
        } else {
            onConnect(null)
        }
    }

    val sheruSeq = when (vpnState.status) {
        VpnStatus.CONNECTED -> SheruSequence.VPN_CONNECTED
        VpnStatus.CONNECTING, VpnStatus.RECONNECTING, VpnStatus.DISCONNECTING -> SheruSequence.VPN_CONNECTING
        VpnStatus.NO_INTERNET -> SheruSequence.ERROR_ALERT
        VpnStatus.SERVER_UNREACHABLE, VpnStatus.AUTH_FAILED, VpnStatus.ERROR -> SheruSequence.ERROR_ALERT
        VpnStatus.DISCONNECTED -> SheruSequence.IDLE_BLINK
    }

    val statusBannerText = when (vpnState.status) {
        VpnStatus.CONNECTED -> "CONNECTED — HANDSHAKE VERIFIED"
        VpnStatus.CONNECTING -> "CONNECTING TO WIREGUARD..."
        VpnStatus.NO_INTERNET -> "NO INTERNET — TRAFFIC BLOCKED"
        VpnStatus.SERVER_UNREACHABLE -> "SERVER UNREACHABLE"
        VpnStatus.AUTH_FAILED -> "AUTHENTICATION FAILED"
        VpnStatus.RECONNECTING -> "RECONNECTING TUNNEL..."
        VpnStatus.DISCONNECTING -> "CLOSING TUNNEL..."
        VpnStatus.ERROR -> vpnState.errorMessage ?: "CONNECTION ERROR"
        VpnStatus.DISCONNECTED -> "DISCONNECTED"
    }

    val statusColor = when (vpnState.status) {
        VpnStatus.CONNECTED -> VpnGlow
        VpnStatus.CONNECTING, VpnStatus.RECONNECTING -> VpnSecondary
        VpnStatus.NO_INTERNET -> AmberWarning
        VpnStatus.SERVER_UNREACHABLE, VpnStatus.AUTH_FAILED, VpnStatus.ERROR -> CrimsonAlert
        VpnStatus.DISCONNECTING -> RoyalGold
        VpnStatus.DISCONNECTED -> VpnPrimary
    }

    val isActiveOrBusy = vpnState.status == VpnStatus.CONNECTED ||
        vpnState.status == VpnStatus.NO_INTERNET ||
        vpnState.status == VpnStatus.CONNECTING ||
        vpnState.status == VpnStatus.RECONNECTING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        VpnBackground,
                        Color(0xFF00261A),
                        VpnBackground
                    )
                )
            )
    ) {
        // Green neon cybersecurity dot-grid & wave backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 18
            val rows = 10
            val stepX = size.width / cols
            val stepY = (size.height * 0.34f) / rows
            for (r in 1 until rows) {
                for (c in 1 until cols) {
                    val dist = kotlin.math.abs(c - cols / 2f) / (cols / 2f)
                    if (dist < 0.85f) {
                        drawCircle(
                            color = VpnPrimary.copy(alpha = 0.18f * (1f - dist)),
                            radius = 1.6.dp.toPx(),
                            center = Offset(c * stepX, r * stepY)
                        )
                    }
                }
            }
            val wave = Path().apply {
                moveTo(0f, size.height * 0.72f)
                cubicTo(
                    size.width * 0.3f, size.height * 0.65f,
                    size.width * 0.68f, size.height * 0.79f,
                    size.width, size.height * 0.69f
                )
            }
            drawPath(
                path = wave,
                brush = Brush.horizontalGradient(listOf(Color.Transparent, VpnGlow.copy(alpha = 0.4f), Color.Transparent)),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // SEPTIS VPN Hero Card (Green Neon Power Orb + SHERU Animated Mascot)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, VpnPrimary.copy(alpha = 0.55f), RoundedCornerShape(26.dp)),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF011B13).copy(alpha = 0.9f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_septis_vpn),
                                    contentDescription = "SEPTIS VPN Logo",
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.5.dp, VpnGlow.copy(alpha = 0.85f), RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "SEPTIS VPN",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = VpnGlow
                                    )
                                    Text(
                                        text = "Secure • Fast • Private",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            ) {
                                Text(
                                    text = if (vpnState.status == VpnStatus.CONNECTED) "PROTECTED" else vpnState.status.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // SHERU Cyber Mascot paired beside circular neon green Power Orb
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SheruAnimatedMascot(
                                sequence = sheruSeq,
                                size = 128.dp,
                                statusMessage = null
                            )

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(104.dp)
                                        .shadow(
                                            elevation = 20.dp,
                                            shape = CircleShape,
                                            ambientColor = if (isActiveOrBusy) CrimsonAlert else VpnGlow,
                                            spotColor = if (isActiveOrBusy) CrimsonAlert else VpnGlow
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                if (isActiveOrBusy) {
                                                    listOf(Color(0xFF440D14), Color(0xFF1A0508))
                                                } else {
                                                    listOf(Color(0xFF00452B), Color(0xFF001C11))
                                                }
                                            )
                                        )
                                        .border(
                                            width = 3.dp,
                                            color = if (isActiveOrBusy) CrimsonAlert else VpnGlow,
                                            shape = CircleShape
                                        )
                                        .clickable(enabled = vpnState.status != VpnStatus.DISCONNECTING) {
                                            if (isActiveOrBusy) onDisconnect() else triggerConnect()
                                        }
                                        .testTag("vpn_connect_toggle_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.PowerSettingsNew,
                                        contentDescription = if (isActiveOrBusy) "Disconnect SEPTIS VPN" else "Connect SEPTIS VPN",
                                        tint = if (isActiveOrBusy) Color.White else VpnGlow,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = when (vpnState.status) {
                                        VpnStatus.CONNECTED -> "Tap to Disconnect"
                                        VpnStatus.NO_INTERNET -> "No Internet • Tap to Disconnect"
                                        VpnStatus.CONNECTING, VpnStatus.RECONNECTING -> "Connecting..."
                                        VpnStatus.DISCONNECTING -> "Disconnecting..."
                                        VpnStatus.SERVER_UNREACHABLE -> "Server Unreachable • Retry"
                                        VpnStatus.AUTH_FAILED -> "Auth Failed • Retry"
                                        VpnStatus.ERROR -> "Error • Tap to Retry"
                                        VpnStatus.DISCONNECTED -> "Tap to Connect"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = statusBannerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor
                        )
                        Text(
                            text = if (vpnState.status == VpnStatus.CONNECTED || vpnState.status == VpnStatus.NO_INTERNET) {
                                "${vpnState.activeServerName} • ${vpnState.activeEndpoint}"
                            } else {
                                "${servers.count { it.isEnabled }} configured WireGuard node(s)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )

                        if (vpnState.status == VpnStatus.NO_INTERNET) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AmberWarning.copy(alpha = 0.16f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.border(1.dp, AmberWarning.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.CloudOff, contentDescription = null, tint = AmberWarning)
                                        Text(
                                            "Connected — No Internet Detected",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = AmberWarning
                                        )
                                    }
                                    Text(
                                        text = vpnState.errorMessage ?: "Handshake verified with server (${vpnState.activeEndpoint}), but outbound internet traffic is blocked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Common server causes: missing IP forwarding (`sysctl -w net.ipv4.ip_forward=1`) or missing NAT masquerade (`iptables -t nat -A POSTROUTING -o eth0 -j MASQUERADE`).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                onRunDiagnostics()
                                                showDiagnosticsDialog = true
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Diagnostics", color = AmberWarning)
                                        }
                                        Button(
                                            onClick = onDisconnect,
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning.copy(alpha = 0.35f))
                                        ) {
                                            Text("Disconnect", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        if (vpnState.status == VpnStatus.SERVER_UNREACHABLE || vpnState.status == VpnStatus.AUTH_FAILED) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.16f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.border(1.dp, CrimsonAlert.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonAlert)
                                        Text(
                                            if (vpnState.status == VpnStatus.AUTH_FAILED) "Authentication Failed" else "Server Unreachable",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = CrimsonAlert
                                        )
                                    }
                                    Text(
                                        text = vpnState.errorMessage ?: "Could not establish WireGuard handshake with peer.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { triggerConnect() },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Retry", color = CrimsonAlert)
                                        }
                                        TextButton(onClick = onOpenSettings) {
                                            Text("Check Config", color = VpnGlow)
                                        }
                                    }
                                }
                            }
                        }

                        if (servers.none { it.isEnabled }) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = RoyalGold.copy(alpha = 0.14f)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = RoyalGold)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("WireGuard Config Required", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                                        Text(
                                            "No server endpoint, PublicKey, or client PrivateKey loaded. Configure in VPN Settings or Admin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White
                                        )
                                    }
                                    TextButton(onClick = onOpenSettings) {
                                        Text("Configure", color = VpnGlow)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unsecured / Captive Wi-Fi warning
            if (vpnState.isUnsecuredWifi && vpnState.status != VpnStatus.CONNECTED) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AmberWarning.copy(alpha = 0.16f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarning)
                            Text(
                                text = vpnState.wifiSecurityNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Server Selector Pill (like USA | Fast Server >)
            item {
                val selectedServer = servers.firstOrNull { it.id == settings.selectedServerId }
                    ?: servers.firstOrNull { it.isPreferred }
                    ?: servers.firstOrNull { it.isEnabled }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, VpnPrimary.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .clickable { showServerPicker = true }
                        .testTag("vpn_server_selector_card"),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF011F16).copy(alpha = 0.92f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(VpnPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = VpnGlow, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedServer?.let { "${it.country} • ${it.name}" } ?: "Select Server Location",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (settings.autoSelectServer) "Automatic Fast Server" else (selectedServer?.endpoint ?: "Manual WireGuard Node"),
                                style = MaterialTheme.typography.labelSmall,
                                color = VpnSecondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Switch server", tint = VpnGlow)
                    }
                }
            }

            // Side-by-Side Download & Upload + Connected Time + Protocol/Network Telemetry
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TelemetryTile(
                            icon = Icons.Default.ArrowDownward,
                            label = "Download",
                            value = "${formatRate(vpnState.rxBytesPerSec)} • ${formatBytes(vpnState.rxBytes)}",
                            accent = VpnGlow,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            icon = Icons.Default.ArrowUpward,
                            label = "Upload",
                            value = "${formatRate(vpnState.txBytesPerSec)} • ${formatBytes(vpnState.txBytes)}",
                            accent = VpnSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TelemetryTile(
                            icon = Icons.Default.Timer,
                            label = "Connected Time",
                            value = formatSeconds(vpnState.durationSec),
                            accent = VpnGlow,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            icon = Icons.Default.Dns,
                            label = if (vpnState.latencyMs > 0) "Latency (${vpnState.latencyMs}ms)" else "Network",
                            value = vpnState.networkTransport,
                            accent = VpnSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Digital Neon World Map & Real IP / Tunnel Address Card
            item {
                val displayedIp = if (vpnState.status == VpnStatus.CONNECTED) {
                    vpnState.tunnelIpAddress
                } else {
                    vpnState.localIpAddress
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, VpnPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF011B13).copy(alpha = 0.92f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NeonWorldMapCanvas(
                            isConnected = vpnState.status == VpnStatus.CONNECTED,
                            serverLabel = vpnState.activeLocation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (vpnState.status == VpnStatus.CONNECTED) "Active WireGuard Tunnel Address" else "Actual Local Interface IP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VpnSecondary
                                )
                                Text(
                                    text = displayedIp,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                if (vpnState.status == VpnStatus.CONNECTED) {
                                    Text(
                                        text = "Physical Interface: ${vpnState.localIpAddress}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(displayedIp))
                                    Toast.makeText(context, "IP copied: $displayedIp", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy IP address", tint = VpnGlow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy", color = VpnGlow)
                            }
                        }
                    }
                }
            }

            // Strict Kill Switch & Quick Settings Tile Controls
            item {
                Card(
                    modifier = Modifier.border(1.dp, VpnPrimary.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF011B13).copy(alpha = 0.9f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.GppGood, contentDescription = null, tint = VpnGlow)
                            Text("Strict Kill Switch & Quick Tile", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                        Text(
                            "Enable Android Always-on VPN & Block connections without VPN for zero traffic leaks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showKillSwitchDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Kill Switch", color = VpnGlow)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                OutlinedButton(
                                    onClick = {
                                        val sbm = context.getSystemService(StatusBarManager::class.java)
                                        sbm?.requestAddTileService(
                                            ComponentName(context, SeptisTileService::class.java),
                                            "SEPTIS VPN",
                                            Icon.createWithResource(context, R.drawable.ic_tile_septis),
                                            Executors.newSingleThreadExecutor()
                                        ) { result ->
                                            val msg = when (result) {
                                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "SEPTIS VPN tile added to Quick Settings!"
                                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "SEPTIS VPN tile is already in Quick Settings."
                                                else -> "Add SEPTIS VPN from Quick Settings edit menu."
                                            }
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Widgets, contentDescription = null, tint = VpnGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("QS Tile", color = VpnGlow)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Row: Speed Test, Diagnostics, Settings, Admin
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTileButton(
                        icon = Icons.Default.Speed,
                        label = "Speed Test",
                        onClick = onOpenSpeedTest,
                        modifier = Modifier.weight(1f)
                    )
                    ActionTileButton(
                        icon = Icons.Default.HealthAndSafety,
                        label = "WireGuard",
                        onClick = {
                            onRunDiagnostics()
                            showDiagnosticsDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTileButton(
                        icon = Icons.Default.Tune,
                        label = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f)
                    )
                    ActionTileButton(
                        icon = Icons.Default.AdminPanelSettings,
                        label = "Admin",
                        onClick = onOpenAdmin,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showServerPicker) {
        ModalBottomSheet(onDismissRequest = { showServerPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select WireGuard Server", style = MaterialTheme.typography.headlineSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VpnGlow)
                        Text("Automatic Best Server (by latency)", style = MaterialTheme.typography.titleMedium)
                    }
                    Switch(
                        checked = settings.autoSelectServer,
                        onCheckedChange = { auto ->
                            scope.launch {
                                settingsStore.setSelectedServer(settings.selectedServerId, auto)
                            }
                        }
                    )
                }

                if (servers.isEmpty()) {
                    Text(
                        "No servers configured yet. Open Admin Panel to import .conf or add servers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(servers, key = { it.id }) { srv ->
                            val selected = settings.selectedServerId == srv.id
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            settingsStore.setSelectedServer(srv.id, autoSelect = false)
                                        }
                                        showServerPicker = false
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = {
                                            scope.launch {
                                                settingsStore.setSelectedServer(srv.id, autoSelect = false)
                                            }
                                            showServerPicker = false
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${srv.name} (${srv.city}, ${srv.country})", style = MaterialTheme.typography.titleMedium)
                                        Text("${srv.endpoint} • ${srv.lastHealthStatus}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (srv.latencyMs > 0) {
                                        Text("${srv.latencyMs}ms", color = VpnGlow, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showDiagnosticsDialog) {
        val rep = vpnState.lastReport
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = VpnGlow)
                    Text("WireGuard & Internet Diagnostics")
                }
            },
            text = {
                if (rep == null) {
                    Text("Running active network, handshake, and DNS verification...")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = when (vpnState.status) {
                                        VpnStatus.CONNECTED -> VpnGlow.copy(alpha = 0.15f)
                                        VpnStatus.NO_INTERNET -> AmberWarning.copy(alpha = 0.18f)
                                        else -> CrimsonAlert.copy(alpha = 0.15f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (rep.internetConnectivityWorking) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                        contentDescription = null,
                                        tint = if (rep.internetConnectivityWorking) VpnGlow else AmberWarning
                                    )
                                    Column {
                                        Text(
                                            "Status: ${vpnState.status.name}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            if (rep.internetConnectivityWorking) "Internet traffic verified through tunnel"
                                            else "Handshake verified but outbound internet is blocked",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text("WireGuard Peer Status", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VpnSecondary)
                            Text("Latest Handshake: ${if (rep.latestHandshakeAgoSec >= 0) "${rep.latestHandshakeAgoSec}s ago" else "No handshake response"}")
                            Text("Data Transferred: RX ${formatBytes(rep.rxBytes)} • TX ${formatBytes(rep.txBytes)}")
                            Text("Endpoint Reachability: ${if (rep.endpointReachable) "Reachable (${rep.endpointLatencyMs}ms)" else "Unreachable / Port Filtered"}")
                        }

                        item {
                            Text("Connectivity & DNS Probes", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VpnSecondary)
                            Text("DNS Resolution: ${if (rep.dnsResolutionWorking) "Passed (${rep.dnsResolutionLatencyMs}ms)" else "Failed"}")
                            Text("Internet Reachability (1.1.1.1): ${if (rep.internetConnectivityWorking) "Passed (${rep.internetProbeLatencyMs}ms)" else "Failed (TCP port 53 timeout)"}")
                            Text("Active DNS Servers: ${rep.dnsServersDetected.ifEmpty { listOf("Fallback Cloudflare/Google") }.joinToString(", ")}")
                        }

                        item {
                            Text("Routing & Leak Protection", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VpnSecondary)
                            Text("VpnService Permission: ${if (rep.vpnPermissionGranted) "Granted" else "Missing"}")
                            Text("OS VPN Active: ${if (rep.systemVpnTransportActive) "Yes" else "No"}")
                            Text("Physical Transport: ${rep.activeTransportLabel}")
                            Text("IPv4 Default Route: ${if (rep.hasIpv4Route) "Active (0.0.0.0/0)" else "Inactive"}")
                            Text("IPv6 Leak Protection: ${if (rep.hasIpv6Route) "Active" else "Standard"}")
                            if (rep.ipv6LeakWarning != null) {
                                Text(rep.ipv6LeakWarning, color = AmberWarning, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        item {
                            Text("Server Routing & Firewall Advice", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = RoyalGold)
                            Text(
                                rep.routingFirewallStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) { Text("Close") }
            },
            dismissButton = {
                TextButton(onClick = { onRunDiagnostics() }) { Text("Re-Test Now", color = VpnGlow) }
            }
        )
    }

    if (showKillSwitchDialog) {
        AlertDialog(
            onDismissRequest = { showKillSwitchDialog = false },
            title = { Text("Strict Android Kill Switch") },
            text = {
                Text(
                    "To prevent any non-VPN IPv4/IPv6 traffic leaks if the tunnel drops or restarts:\n\n" +
                        "1. Open Android System VPN Settings below.\n" +
                        "2. Tap the gear icon next to SEPTIS VPN.\n" +
                        "3. Enable 'Always-on VPN' and 'Block connections without VPN'."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showKillSwitchDialog = false
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                ) { Text("Open System VPN Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showKillSwitchDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(1.dp, VpnPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF011B13).copy(alpha = 0.9f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionTileButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .border(1.dp, VpnPrimary.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF011F16).copy(alpha = 0.9f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = VpnGlow, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun NeonWorldMapCanvas(
    isConnected: Boolean,
    serverLabel: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF00140E))
            .border(0.75.dp, VpnPrimary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cols = 34
            val rows = 14
            val dx = w / cols
            val dy = h / rows

            for (r in 1 until rows) {
                for (c in 1 until cols) {
                    val nx = c.toFloat() / cols
                    val ny = r.toFloat() / rows
                    val inContinent =
                        (nx in 0.12f..0.28f && ny in 0.18f..0.46f) || // North America
                            (nx in 0.22f..0.33f && ny in 0.50f..0.84f) || // South America
                            (nx in 0.43f..0.56f && ny in 0.16f..0.38f) || // Europe
                            (nx in 0.44f..0.58f && ny in 0.41f..0.78f) || // Africa
                            (nx in 0.57f..0.84f && ny in 0.18f..0.54f) || // Asia
                            (nx in 0.74f..0.88f && ny in 0.62f..0.82f) // Australia
                    if (inContinent) {
                        drawCircle(
                            color = if (isConnected) VpnGlow.copy(alpha = 0.45f) else VpnPrimary.copy(alpha = 0.28f),
                            radius = 1.6.dp.toPx(),
                            center = Offset(c * dx, r * dy)
                        )
                    }
                }
            }

            val clientPt = Offset(w * 0.23f, h * 0.36f)
            val nodePt = Offset(w * 0.63f, h * 0.32f)
            val routePath = Path().apply {
                moveTo(clientPt.x, clientPt.y)
                quadraticTo(w * 0.43f, h * 0.12f, nodePt.x, nodePt.y)
            }
            drawPath(
                path = routePath,
                color = if (isConnected) VpnGlow else VpnSecondary.copy(alpha = 0.35f),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(color = VpnSecondary, radius = 4.dp.toPx(), center = clientPt)
            drawCircle(color = if (isConnected) VpnGlow else VpnPrimary, radius = 5.dp.toPx(), center = nodePt)
        }
        Text(
            text = if (isConnected && serverLabel != "--") "TUNNEL ROUTE: $serverLabel" else "DIGITAL WIRE-GUARD NODE MAP",
            style = MaterialTheme.typography.labelSmall,
            color = if (isConnected) VpnGlow else Color.White.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        )
    }
}

fun formatSeconds(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
        else -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

fun formatRate(bps: Long): String {
    return when {
        bps < 1024L -> "$bps B/s"
        bps < 1024L * 1024L -> "${bps / 1024L} KB/s"
        else -> "%.1f MB/s".format(bps / (1024.0 * 1024.0))
    }
}
