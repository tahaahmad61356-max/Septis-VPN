package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DeviceProfileEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.ServerEntity
import com.example.security.CryptoManager
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldSecured
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.vpn.WireGuardConfigHelper
import kotlinx.coroutines.launch

@Composable
fun AdminPanelScreen(
    servers: List<ServerEntity>,
    deviceProfiles: List<DeviceProfileEntity>,
    diagnosticLogs: List<DiagnosticLogEntity>,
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
    onToggleServerEnabled: (ServerEntity) -> Unit,
    onSetPreferred: (ServerEntity) -> Unit,
    onDeleteServer: (Long) -> Unit,
    onTestAllServers: () -> Unit,
    onCreateDeviceProfile: (name: String, address: String, dns: String) -> Unit,
    onDeleteDeviceProfile: (Long) -> Unit,
    onClearLogs: () -> Unit,
    onLockAdmin: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var editingServer by remember { mutableStateOf<ServerEntity?>(null) }
    var showServerEditor by remember { mutableStateOf(false) }
    var importedConfPrefill by remember { mutableStateOf("") }
    var serverToExport by remember { mutableStateOf<ServerEntity?>(null) }
    var revealedExportConfig by remember { mutableStateOf<String?>(null) }
    var showNewDeviceDialog by remember { mutableStateOf(false) }

    val confImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            }.onSuccess { text ->
                importedConfPrefill = text
                editingServer = null
                showServerEditor = true
            }.onFailure {
                Toast.makeText(context, "Unable to read .conf file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val qrImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val decoded = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.let { WireGuardConfigHelper.decodeQrFromBitmap(it) }
                }
            }.getOrNull()
            if (!decoded.isNullOrBlank()) {
                importedConfPrefill = decoded
                editingServer = null
                showServerEditor = true
            } else {
                Toast.makeText(context, "No valid WireGuard QR code found in image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Admin Top Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("OWNER ADMIN PANEL", style = MaterialTheme.typography.titleLarge, color = RoyalGold)
                            Text("Auto-locks after 5 min session", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = onLockAdmin) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Lock")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                editingServer = null
                                importedConfPrefill = ""
                                showServerEditor = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_add_server_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Server")
                        }
                        OutlinedButton(
                            onClick = { confImportLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(".conf")
                        }
                        OutlinedButton(
                            onClick = {
                                qrImagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("QR")
                        }
                    }

                    OutlinedButton(onClick = onTestAllServers, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = CyberCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test All Servers Reachability & Latency")
                    }
                }
            }
        }

        // Server Management List
        item {
            Text("Configured WireGuard Servers (${servers.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (servers.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        "No WireGuard servers added yet. Tap 'Add Server', '.conf', or 'QR' above to load a genuine configuration.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(servers, key = { it.id }) { srv ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${srv.name} (${srv.city}, ${srv.country})", style = MaterialTheme.typography.titleMedium)
                                Text("${srv.endpoint} • Priority ${srv.priority}", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "Health: ${srv.lastHealthStatus} • Fails: ${srv.failureCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (srv.latencyMs > 0) EmeraldSecured else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = srv.isEnabled, onCheckedChange = { onToggleServerEnabled(srv) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { onSetPreferred(srv) }) {
                                Icon(
                                    if (srv.isPreferred) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Set preferred",
                                    tint = RoyalGold
                                )
                            }
                            IconButton(onClick = {
                                editingServer = srv
                                importedConfPrefill = runCatching { CryptoManager.decryptString(srv.encryptedConfigPayload) }.getOrDefault("")
                                showServerEditor = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit server")
                            }
                            IconButton(onClick = { serverToExport = srv }) {
                                Icon(Icons.Default.QrCode2, contentDescription = "Export server config", tint = CyberCyan)
                            }
                            IconButton(onClick = { onDeleteServer(srv.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete server", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }

        // Personal Device Profiles (Multi-Device Support without Cloud Accounts)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Devices, contentDescription = null, tint = CyberCyan)
                    Text("Personal Device Keys (${deviceProfiles.size})", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = { showNewDeviceDialog = true }) {
                    Text("+ New Device Key")
                }
            }
        }
        items(deviceProfiles, key = { "dev_${it.id}" }) { dev ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dev.deviceName, style = MaterialTheme.typography.titleMedium)
                        Text("Address: ${dev.assignedAddress} • DNS: ${dev.dns}", style = MaterialTheme.typography.labelSmall)
                        Text(
                            "PubKey: ${dev.publicKey}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = {
                        val snippet = WireGuardConfigHelper.buildDevicePeerSnippet(dev.deviceName, dev.publicKey, dev.assignedAddress)
                        clipboard.setText(AnnotatedString(snippet))
                        Toast.makeText(context, "Peer public snippet copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy Peer") }
                    IconButton(onClick = { onDeleteDeviceProfile(dev.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete device", tint = CrimsonAlert)
                    }
                }
            }
        }

        // Sanitized Diagnostic Logs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sanitized Diagnostics (${diagnosticLogs.size})", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onClearLogs) { Text("Clear") }
            }
        }
        items(diagnosticLogs.take(25), key = { "log_${it.id}" }) { log ->
            Text(
                "[${log.level}] ${formatTimestamp(log.timestamp)} ${log.category}: ${log.message}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Add / Edit Server Dialog
    if (showServerEditor) {
        var name by remember(editingServer) { mutableStateOf(editingServer?.name ?: "") }
        var country by remember(editingServer) { mutableStateOf(editingServer?.country ?: "") }
        var city by remember(editingServer) { mutableStateOf(editingServer?.city ?: "") }
        var priority by remember(editingServer) { mutableStateOf((editingServer?.priority ?: 100).toString()) }
        var configText by remember(importedConfPrefill) { mutableStateOf(importedConfPrefill) }
        var editorError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showServerEditor = false },
            title = { Text(if (editingServer == null) "Add WireGuard Server" else "Edit Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Server Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = priority, onValueChange = { priority = it }, label = { Text("Priority (lower = higher)") }, singleLine = true)
                    OutlinedTextField(
                        value = configText,
                        onValueChange = { configText = it; editorError = null },
                        label = { Text("WireGuard .conf ([Interface] & [Peer])") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (editorError != null) {
                        Text(editorError!!, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddOrUpdateServer(
                        editingServer?.id ?: 0L,
                        name,
                        country,
                        city,
                        configText,
                        priority.toIntOrNull() ?: 100,
                        editingServer?.isPreferred ?: false,
                        editingServer?.isEnabled ?: true
                    ) { result ->
                        if (result.isSuccess) {
                            showServerEditor = false
                        } else {
                            editorError = result.exceptionOrNull()?.message ?: "Invalid WireGuard config"
                        }
                    }
                }) { Text("Validate & Save") }
            },
            dismissButton = {
                TextButton(onClick = { showServerEditor = false }) { Text("Cancel") }
            }
        )
    }

    // Explicit Confirmation before exporting Private Key / Server Config
    if (serverToExport != null) {
        val srv = serverToExport!!
        AlertDialog(
            onDismissRequest = { serverToExport = null },
            title = { Text("Confirm Sensitive Key Export") },
            text = {
                Text(
                    "Exporting '${srv.name}' will reveal its WireGuard PrivateKey in QR and text form. Keep this configuration strictly private."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
                    onClick = {
                        revealedExportConfig = runCatching { CryptoManager.decryptString(srv.encryptedConfigPayload) }.getOrNull()
                        serverToExport = null
                    }
                ) { Text("Reveal & Export") }
            },
            dismissButton = {
                TextButton(onClick = { serverToExport = null }) { Text("Cancel") }
            }
        )
    }

    if (revealedExportConfig != null) {
        val cfg = revealedExportConfig!!
        val qrBmp = remember(cfg) { WireGuardConfigHelper.generateQrBitmap(cfg, 440) }
        AlertDialog(
            onDismissRequest = { revealedExportConfig = null },
            title = { Text("WireGuard Export") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (qrBmp != null) {
                        Image(
                            bitmap = qrBmp.asImageBitmap(),
                            contentDescription = "WireGuard Config QR",
                            modifier = Modifier.size(220.dp)
                        )
                    }
                    Text("Scan with WireGuard or copy text below:", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(cfg))
                    Toast.makeText(context, "WireGuard config copied", Toast.LENGTH_SHORT).show()
                    revealedExportConfig = null
                }) { Text("Copy .conf") }
            },
            dismissButton = {
                TextButton(onClick = { revealedExportConfig = null }) { Text("Close") }
            }
        )
    }

    if (showNewDeviceDialog) {
        var devName by remember { mutableStateOf("") }
        var devIp by remember { mutableStateOf("10.66.66.${deviceProfiles.size + 2}/32") }
        var devDns by remember { mutableStateOf("1.1.1.1") }
        AlertDialog(
            onDismissRequest = { showNewDeviceDialog = false },
            title = { Text("Generate Personal Device KeyPair") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = devName, onValueChange = { devName = it }, label = { Text("Device Name (e.g. Pixel / Tablet)") }, singleLine = true)
                    OutlinedTextField(value = devIp, onValueChange = { devIp = it }, label = { Text("Assigned Tunnel IP") }, singleLine = true)
                    OutlinedTextField(value = devDns, onValueChange = { devDns = it }, label = { Text("DNS") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateDeviceProfile(devName, devIp, devDns)
                    showNewDeviceDialog = false
                }) { Text("Generate Keys") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDeviceDialog = false }) { Text("Cancel") }
            }
        )
    }
}
