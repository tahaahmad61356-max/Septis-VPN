package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionLogEntity
import com.example.data.local.SpeedTestEntity
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VpnBackground
import com.example.ui.theme.VpnGlow
import com.example.ui.theme.VpnPrimary
import com.example.ui.theme.VpnSecondary
import com.example.vpn.SpeedTestLiveState
import com.example.vpn.SpeedTestPhase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpeedTestAndStatsScreen(
    speedState: SpeedTestLiveState,
    speedHistory: List<SpeedTestEntity>,
    connectionLogs: List<ConnectionLogEntity>,
    isVpnConnected: Boolean,
    onRunSpeedTest: () -> Unit
) {
    val isRunning = speedState.phase == SpeedTestPhase.PING ||
        speedState.phase == SpeedTestPhase.DOWNLOAD ||
        speedState.phase == SpeedTestPhase.UPLOAD

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isVpnConnected) "THROUGH WIREGUARD TUNNEL" else "DIRECT NETWORK",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isVpnConnected) VpnGlow else RoyalGold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = Color.Gray.copy(alpha = 0.2f),
                                startAngle = 140f,
                                sweepAngle = 260f,
                                useCenter = false,
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(VpnPrimary, VpnSecondary, VpnGlow)),
                                startAngle = 140f,
                                sweepAngle = 260f * speedState.progress.coerceIn(0f, 1f),
                                useCenter = false,
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val mainMbps = when (speedState.phase) {
                                SpeedTestPhase.UPLOAD -> speedState.uploadMbps
                                else -> speedState.downloadMbps
                            }
                            Text(
                                text = "%.1f".format(mainMbps),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = VpnGlow
                            )
                            Text("Mbps", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = speedState.phase.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = VpnSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatMini("Download", "%.1f Mbps".format(speedState.downloadMbps), VpnGlow)
                        StatMini("Upload", "%.1f Mbps".format(speedState.uploadMbps), VpnSecondary)
                        StatMini("Ping", "${speedState.pingMs} ms", VpnPrimary)
                        StatMini("Jitter", "${speedState.jitterMs} ms", RoyalGold)
                    }

                    if (speedState.errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(speedState.errorMessage, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRunSpeedTest,
                        enabled = !isRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = VpnPrimary, contentColor = VpnBackground),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_speed_test_button")
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (isRunning) "Measuring Real Throughput..." else "Start Real Speed Test",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Text("Speed Test History (${speedHistory.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (speedHistory.isEmpty()) {
            item {
                Text(
                    "No speed tests recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(speedHistory, key = { "st_${it.id}" }) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${item.serverLabel} (${if (item.isVpnActive) "VPN" else "Direct"})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(formatTimestamp(item.timestamp), style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "↓ %.1f  ↑ %.1f Mbps".format(item.downloadMbps, item.uploadMbps),
                                style = MaterialTheme.typography.labelMedium,
                                color = VpnGlow
                            )
                            Text("Ping ${item.pingMs}ms • Jitter ${item.jitterMs}ms", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = RoyalGold)
                Text("VPN Connection History (${connectionLogs.size})", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (connectionLogs.isEmpty()) {
            item {
                Text(
                    "No VPN sessions logged yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(connectionLogs, key = { "cl_${it.id}" }) { log ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.serverName, style = MaterialTheme.typography.titleMedium)
                            Text("${log.endpoint} • ${log.disconnectReason}", style = MaterialTheme.typography.labelSmall)
                            Text(formatTimestamp(log.connectedAt), style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatSeconds(log.durationSec), style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                            Text("↓${formatBytes(log.rxBytes)} ↑${formatBytes(log.txBytes)}", style = MaterialTheme.typography.labelSmall)
                            if (log.reconnectCount > 0) {
                                Text("Reconnects: ${log.reconnectCount}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

fun formatTimestamp(ms: Long): String {
    return SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(ms))
}
