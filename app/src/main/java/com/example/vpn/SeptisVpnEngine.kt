package com.example.vpn

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import com.example.data.local.ConnectionLogEntity
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.SeptisDatabase
import com.example.data.local.SeptisSettingsStore
import com.example.data.local.ServerEntity
import com.example.security.CryptoManager
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    NO_INTERNET,
    SERVER_UNREACHABLE,
    AUTH_FAILED,
    DISCONNECTING,
    RECONNECTING,
    ERROR
}

data class ConnectivityProbeResult(
    val dnsWorking: Boolean,
    val dnsLatencyMs: Long,
    val internetWorking: Boolean,
    val internetLatencyMs: Long,
    val probeTarget: String,
    val errorDetail: String? = null
)

data class VpnDiagnosticReport(
    val vpnPermissionGranted: Boolean,
    val systemVpnTransportActive: Boolean,
    val activeTransportLabel: String,
    val dnsServersDetected: List<String>,
    val hasIpv4Route: Boolean,
    val hasIpv6Route: Boolean,
    val ipv6LeakWarning: String?,
    val latestHandshakeEpochMillis: Long = 0L,
    val latestHandshakeAgoSec: Long = -1L,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val endpointReachable: Boolean = false,
    val endpointLatencyMs: Int = -1,
    val dnsResolutionWorking: Boolean = false,
    val dnsResolutionLatencyMs: Long = -1L,
    val internetConnectivityWorking: Boolean = false,
    val internetProbeLatencyMs: Long = -1L,
    val routingFirewallStatus: String = "Normal",
    val diagnosticSummary: String = "",
    val checkedAtMillis: Long = System.currentTimeMillis()
)

data class VpnEngineState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val activeServerId: Long = -1L,
    val activeServerName: String = "No Server Selected",
    val activeLocation: String = "--",
    val activeEndpoint: String = "--",
    val protocol: String = "WireGuard (Userspace GoBackend)",
    val localIpAddress: String = "Unavailable",
    val tunnelIpAddress: String = "Not Connected",
    val connectedSinceMillis: Long = 0L,
    val durationSec: Long = 0L,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L,
    val latencyMs: Int = -1,
    val reconnectCount: Int = 0,
    val networkTransport: String = "Unknown",
    val isUnsecuredWifi: Boolean = false,
    val wifiSecurityNote: String = "Monitoring active network",
    val errorMessage: String? = null,
    val needsVpnPermission: Boolean = false,
    val lastReport: VpnDiagnosticReport? = null
)

class SeptisVpnEngine(
    private val context: Context,
    private val db: SeptisDatabase,
    private val settingsStore: SeptisSettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(VpnEngineState())
    val state: StateFlow<VpnEngineState> = _state.asStateFlow()

    private val backend: GoBackend by lazy { GoBackend(context.applicationContext) }
    private var activeTunnel: Tunnel? = null
    private var activeLogId: Long = -1L
    private var monitorJob: Job? = null
    private var reconnectJob: Job? = null
    private var userRequestedDisconnect = false
    private var lastServerAttempted: ServerEntity? = null

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    init {
        registerNetworkCallback()
        refreshNetworkSnapshot()
    }

    fun prepareVpnIntent(): Intent? {
        return runCatching { VpnService.prepare(context) }.getOrNull()
    }

    fun clearPermissionFlag() {
        _state.update { it.copy(needsVpnPermission = false) }
    }

    suspend fun connect(preferredServerId: Long? = null) {
        val currentStatus = _state.value.status
        if (currentStatus == VpnStatus.CONNECTING || currentStatus == VpnStatus.CONNECTED) return

        userRequestedDisconnect = false
        reconnectJob?.cancel()

        val permIntent = prepareVpnIntent()
        if (permIntent != null) {
            _state.update {
                it.copy(
                    status = VpnStatus.DISCONNECTED,
                    needsVpnPermission = true,
                    errorMessage = "Android VPN permission is required before starting WireGuard."
                )
            }
            SeptisTileService.requestTileRefresh(context)
            return
        }

        val settings = settingsStore.settingsFlow.first()
        val server = selectServer(preferredServerId ?: settings.selectedServerId, settings.autoSelectServer)
        if (server == null) {
            val msg = "No valid WireGuard server configured. Import a genuine .conf file or add a server in the Admin Panel."
            _state.update {
                it.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = msg
                )
            }
            logDiagnostic("WARN", "VPN", "Connect blocked: no enabled WireGuard configuration found.")
            SeptisTileService.requestTileRefresh(context)
            return
        }

        lastServerAttempted = server
        _state.update {
            it.copy(
                status = VpnStatus.CONNECTING,
                activeServerId = server.id,
                activeServerName = server.name,
                activeLocation = "${server.city}, ${server.country}",
                activeEndpoint = server.endpoint,
                errorMessage = null,
                needsVpnPermission = false
            )
        }
        SeptisTileService.requestTileRefresh(context)

        var candidateTunnel: Tunnel? = null
        try {
            val rawConf = CryptoManager.decryptString(server.encryptedConfigPayload)
            val parsedSummary = WireGuardConfigHelper.parseAndValidate(rawConf).getOrThrow()
            val wgConfig = WireGuardConfigHelper.applySettingsOverrides(rawConf, settings)

            // Verify endpoint hostname can resolve before starting interface
            val hostPort = WireGuardConfigHelper.extractHostAndPort(parsedSummary.endpoint)
                ?: throw IllegalArgumentException("Invalid WireGuard Endpoint format '${parsedSummary.endpoint}'. Expected host:port.")
            val resolvedHost = withContext(Dispatchers.IO) {
                runCatching { InetAddress.getByName(hostPort.first) }.getOrNull()
            }
            if (resolvedHost == null) {
                val err = "Server Unreachable: Cannot resolve endpoint host '${hostPort.first}'. Check device internet or server domain."
                db.serverDao().update(
                    server.copy(
                        failureCount = server.failureCount + 1,
                        lastHealthStatus = "Host Unresolvable"
                    )
                )
                _state.update {
                    it.copy(
                        status = VpnStatus.SERVER_UNREACHABLE,
                        errorMessage = err
                    )
                }
                logDiagnostic("ERROR", "VPN", err)
                if (settings.notifySecurityAlerts) {
                    SeptisNotificationHelper.postSecurityAlert(context, "Server Unreachable", err)
                }
                return
            }

            val measuredLatency = probeServerLatency(server.endpoint)

            val tunnel = object : Tunnel {
                override fun getName(): String = "septis_wg_${server.id}"
                override fun onStateChange(newState: Tunnel.State) {
                    if (newState == Tunnel.State.DOWN && !userRequestedDisconnect &&
                        (_state.value.status == VpnStatus.CONNECTED || _state.value.status == VpnStatus.NO_INTERNET)
                    ) {
                        handleUnexpectedDrop()
                    }
                }
            }
            candidateTunnel = tunnel

            withTimeout(settings.connectionTimeoutSec * 1000L) {
                withContext(Dispatchers.IO) {
                    backend.setState(tunnel, Tunnel.State.UP, wgConfig)
                }
            }

            val verifiedState = withContext(Dispatchers.IO) { backend.getState(tunnel) }
            if (verifiedState != Tunnel.State.UP) {
                throw IllegalStateException("WireGuard backend returned $verifiedState instead of UP")
            }

            // Wait for genuine WireGuard cryptographic handshake with peer
            val handshakeWaitMs = (settings.connectionTimeoutSec.coerceIn(5, 12)) * 1000L
            val deadline = System.currentTimeMillis() + handshakeWaitMs
            var handshakeEstablished = false
            var latestHandshakeMs = 0L
            var lastTxBytes = 0L
            var lastRxBytes = 0L
            while (System.currentTimeMillis() < deadline && !userRequestedDisconnect) {
                val stats = withContext(Dispatchers.IO) {
                    runCatching { backend.getStatistics(tunnel) }.getOrNull()
                }
                if (stats != null) {
                    var txSum = 0L
                    var rxSum = 0L
                    var peerHs = 0L
                    stats.peers().forEach { peerKey ->
                        val pStats = stats.peer(peerKey)
                        if (pStats != null) {
                            txSum += pStats.txBytes()
                            rxSum += pStats.rxBytes()
                            if (pStats.latestHandshakeEpochMillis() > peerHs) {
                                peerHs = pStats.latestHandshakeEpochMillis()
                            }
                        }
                    }
                    lastTxBytes = txSum
                    lastRxBytes = rxSum
                    latestHandshakeMs = peerHs
                    if (peerHs > 0L || (rxSum > 0L && txSum > 0L)) {
                        handshakeEstablished = true
                        break
                    }
                }
                delay(300L)
            }

            if (!handshakeEstablished) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        backend.setState(tunnel, Tunnel.State.DOWN, null)
                    }
                }
                candidateTunnel = null

                val failStatus: VpnStatus
                val failTitle: String
                val failMsg: String
                if (lastTxBytes > 0L && lastRxBytes == 0L) {
                    failStatus = VpnStatus.AUTH_FAILED
                    failTitle = "Authentication Failed"
                    failMsg = "Authentication Failed: Handshake timed out with ${server.endpoint} (sent ${lastTxBytes}B, received 0B). Server rejected client key or UDP port ${hostPort.second} is filtered."
                } else {
                    failStatus = VpnStatus.SERVER_UNREACHABLE
                    failTitle = "Server Unreachable"
                    failMsg = "Server Unreachable: No UDP response from ${server.endpoint}. Verify server is online and port ${hostPort.second} is open."
                }

                db.serverDao().update(
                    server.copy(
                        failureCount = server.failureCount + 1,
                        lastHealthStatus = failTitle
                    )
                )
                _state.update {
                    it.copy(
                        status = failStatus,
                        errorMessage = failMsg,
                        rxBytes = lastRxBytes,
                        txBytes = lastTxBytes
                    )
                }
                logDiagnostic("ERROR", "VPN", failMsg)
                if (settings.notifySecurityAlerts) {
                    SeptisNotificationHelper.postSecurityAlert(context, failTitle, failMsg)
                }
                return
            }

            activeTunnel = tunnel
            val now = System.currentTimeMillis()

            // Stabilize interface and perform genuine internet and DNS reachability test
            delay(400L)
            val probeResult = probeInternetAccess()
            val isInternetLive = probeResult.internetWorking && probeResult.dnsWorking
            val initialStatus = if (isInternetLive) VpnStatus.CONNECTED else VpnStatus.NO_INTERNET

            val statusErrorMessage = if (!isInternetLive) {
                "No Internet: Handshake verified with ${server.endpoint}, but internet traffic is blocked. " +
                    (if (!probeResult.dnsWorking) "DNS resolution failed. " else "") +
                    (probeResult.errorDetail ?: "Server may lack IP forwarding (sysctl net.ipv4.ip_forward=1) or NAT masquerade.")
            } else null

            db.serverDao().update(
                server.copy(
                    latencyMs = if (measuredLatency > 0) measuredLatency else server.latencyMs,
                    lastConnectedAt = now,
                    lastHealthStatus = if (isInternetLive) "Handshake Verified • Internet Active" else "Handshake Verified • No Internet"
                )
            )
            activeLogId = db.connectionLogDao().insert(
                ConnectionLogEntity(
                    serverId = server.id,
                    serverName = server.name,
                    endpoint = server.endpoint,
                    connectedAt = now,
                    reconnectCount = _state.value.reconnectCount
                )
            )

            val tunnelAddr = wgConfig.`interface`.addresses.firstOrNull()?.toString()
                ?: readActiveInterfaceIp(preferVpn = true)
                ?: "Assigned"

            _state.update {
                it.copy(
                    status = initialStatus,
                    tunnelIpAddress = tunnelAddr,
                    localIpAddress = readActiveInterfaceIp(preferVpn = false) ?: it.localIpAddress,
                    connectedSinceMillis = now,
                    durationSec = 0L,
                    rxBytes = lastRxBytes,
                    txBytes = lastTxBytes,
                    latencyMs = if (measuredLatency > 0) measuredLatency else it.latencyMs,
                    errorMessage = statusErrorMessage
                )
            }

            if (settings.notifyVpnEvents) {
                if (initialStatus == VpnStatus.CONNECTED) {
                    SeptisNotificationHelper.postTunnelOngoing(
                        context,
                        "SEPTIS VPN Connected",
                        "${server.name} (${server.city}) • WireGuard handshake verified • Internet Active"
                    )
                    SeptisNotificationHelper.postVpnEvent(
                        context,
                        "Connection Secured",
                        "Connected to ${server.name} (${server.endpoint}) with verified internet traffic."
                    )
                } else {
                    SeptisNotificationHelper.postTunnelOngoing(
                        context,
                        "SEPTIS VPN: No Internet",
                        "${server.name} • Handshake verified but internet traffic blocked."
                    )
                    SeptisNotificationHelper.postSecurityAlert(
                        context,
                        "SEPTIS VPN Connected (No Internet)",
                        "Handshake verified with ${server.name}, but upstream internet packets are dropped by the server."
                    )
                }
            }
            logDiagnostic(
                if (initialStatus == VpnStatus.CONNECTED) "INFO" else "WARN",
                "VPN",
                "Status: $initialStatus (Handshake verified, inet=${probeResult.internetWorking}, dns=${probeResult.dnsWorking})"
            )
            startStatsMonitor(tunnel)
        } catch (e: Exception) {
            if (candidateTunnel != null && activeTunnel == null) {
                runCatching {
                    withContext(Dispatchers.IO) { backend.setState(candidateTunnel, Tunnel.State.DOWN, null) }
                }
            }
            activeTunnel = null
            val reason = e.message ?: "WireGuard handshake/interface error"
            db.serverDao().update(
                server.copy(
                    failureCount = server.failureCount + 1,
                    lastHealthStatus = "Error"
                )
            )
            _state.update {
                it.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = reason
                )
            }
            logDiagnostic("ERROR", "VPN", "Connection failed for ${server.name}: $reason")
            if (settings.notifySecurityAlerts) {
                SeptisNotificationHelper.postSecurityAlert(
                    context,
                    "SEPTIS VPN Connection Failed",
                    reason
                )
            }
        } finally {
            SeptisTileService.requestTileRefresh(context)
        }
    }

    suspend fun disconnect(userInitiated: Boolean = true, reason: String = "User disconnected") {
        userRequestedDisconnect = userInitiated
        reconnectJob?.cancel()
        monitorJob?.cancel()

        val tunnel = activeTunnel
        if (tunnel == null) {
            _state.update {
                it.copy(
                    status = VpnStatus.DISCONNECTED,
                    rxBytesPerSec = 0L,
                    txBytesPerSec = 0L
                )
            }
            SeptisNotificationHelper.cancelTunnelOngoing(context)
            SeptisTileService.requestTileRefresh(context)
            return
        }

        _state.update { it.copy(status = VpnStatus.DISCONNECTING) }
        SeptisTileService.requestTileRefresh(context)

        runCatching {
            withContext(Dispatchers.IO) {
                backend.setState(tunnel, Tunnel.State.DOWN, null)
            }
        }
        activeTunnel = null

        val snapshot = _state.value
        val now = System.currentTimeMillis()
        if (activeLogId > 0) {
            db.connectionLogDao().update(
                ConnectionLogEntity(
                    id = activeLogId,
                    serverId = snapshot.activeServerId,
                    serverName = snapshot.activeServerName,
                    endpoint = snapshot.activeEndpoint,
                    connectedAt = snapshot.connectedSinceMillis.takeIf { it > 0 } ?: now,
                    disconnectedAt = now,
                    durationSec = snapshot.durationSec,
                    rxBytes = snapshot.rxBytes,
                    txBytes = snapshot.txBytes,
                    reconnectCount = snapshot.reconnectCount,
                    disconnectReason = reason
                )
            )
            activeLogId = -1L
        }

        _state.update {
            it.copy(
                status = VpnStatus.DISCONNECTED,
                tunnelIpAddress = "Not Connected",
                localIpAddress = readActiveInterfaceIp(preferVpn = false) ?: "Unavailable",
                connectedSinceMillis = 0L,
                durationSec = 0L,
                rxBytesPerSec = 0L,
                txBytesPerSec = 0L,
                errorMessage = if (userInitiated) null else it.errorMessage
            )
        }
        SeptisNotificationHelper.cancelTunnelOngoing(context)
        val settings = settingsStore.settingsFlow.first()
        if (settings.notifyVpnEvents && userInitiated) {
            SeptisNotificationHelper.postVpnEvent(
                context,
                "SEPTIS VPN Disconnected",
                "Tunnel closed cleanly."
            )
        }
        logDiagnostic("INFO", "VPN", "Disconnected ($reason)")
        SeptisTileService.requestTileRefresh(context)
    }

    private fun handleUnexpectedDrop() {
        scope.launch {
            monitorJob?.cancel()
            activeTunnel = null
            SeptisNotificationHelper.cancelTunnelOngoing(context)
            val settings = settingsStore.settingsFlow.first()
            logDiagnostic("WARN", "VPN", "Tunnel dropped unexpectedly.")

            if (!settings.autoReconnectVpn || userRequestedDisconnect) {
                _state.update {
                    it.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = "VPN tunnel dropped. Auto-reconnect is disabled."
                    )
                }
                if (settings.notifySecurityAlerts) {
                    SeptisNotificationHelper.postSecurityAlert(
                        context,
                        "VPN Connection Lost",
                        "Tunnel closed unexpectedly. Traffic is no longer routed via WireGuard."
                    )
                }
                SeptisTileService.requestTileRefresh(context)
                return@launch
            }

            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                val backoffsMs = listOf(2_000L, 4_000L, 8_000L, 16_000L)
                for ((idx, waitMs) in backoffsMs.withIndex()) {
                    if (userRequestedDisconnect) return@launch
                    _state.update {
                        it.copy(
                            status = VpnStatus.RECONNECTING,
                            reconnectCount = it.reconnectCount + 1,
                            errorMessage = "Reconnecting (attempt ${idx + 1}/${backoffsMs.size})..."
                        )
                    }
                    SeptisTileService.requestTileRefresh(context)
                    if (settings.notifyVpnEvents) {
                        SeptisNotificationHelper.postVpnEvent(
                            context,
                            "Reconnecting SEPTIS VPN",
                            "Attempt ${idx + 1} of ${backoffsMs.size}"
                        )
                    }
                    delay(waitMs)
                    connect(lastServerAttempted?.id)
                    if (_state.value.status == VpnStatus.CONNECTED) {
                        if (settings.notifyVpnEvents) {
                            SeptisNotificationHelper.postVpnEvent(
                                context,
                                "SEPTIS VPN Reconnected",
                                "Secure tunnel restored."
                            )
                        }
                        return@launch
                    }
                }
                _state.update {
                    it.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = "Reconnect attempts exhausted. Tap Connect to retry."
                    )
                }
                SeptisTileService.requestTileRefresh(context)
            }
        }
    }

    suspend fun probeInternetAccess(): ConnectivityProbeResult = withContext(Dispatchers.IO) {
        var dnsWorking = false
        var dnsLatency = -1L
        var internetWorking = false
        var internetLatency = -1L
        var errorDetail: String? = null

        // 1. DNS Resolution Probe through the active tunnel
        val dnsStart = System.currentTimeMillis()
        val resolvedIp = runCatching {
            val addrs = InetAddress.getAllByName("connectivitycheck.gstatic.com")
            dnsLatency = (System.currentTimeMillis() - dnsStart).coerceAtLeast(1)
            addrs.firstOrNull()
        }.getOrElse { err1 ->
            runCatching {
                val addrs = InetAddress.getAllByName("one.one.one.one")
                dnsLatency = (System.currentTimeMillis() - dnsStart).coerceAtLeast(1)
                addrs.firstOrNull()
            }.getOrElse { err2 ->
                errorDetail = "DNS query failed: ${err1.message ?: err2.message}"
                null
            }
        }
        dnsWorking = resolvedIp != null

        // 2. Direct Socket Probe to public DNS root/anycast servers on port 53 (TCP)
        val probeTargets = listOf(
            InetSocketAddress("1.1.1.1", 53),
            InetSocketAddress("8.8.8.8", 53)
        )
        val netStart = System.currentTimeMillis()
        for (target in probeTargets) {
            val success = runCatching {
                Socket().use { sock ->
                    sock.soTimeout = 2500
                    sock.connect(target, 2500)
                    true
                }
            }.getOrDefault(false)

            if (success) {
                internetWorking = true
                internetLatency = (System.currentTimeMillis() - netStart).coerceAtLeast(1)
                break
            }
        }

        // 3. HTTP 204 Probe if DNS succeeded
        if (!internetWorking && resolvedIp != null) {
            val httpStart = System.currentTimeMillis()
            val httpSuccess = runCatching {
                val url = java.net.URL("http://connectivitycheck.gstatic.com/generate_204")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                conn.instanceFollowRedirects = false
                val code = conn.responseCode
                conn.disconnect()
                code in 200..204
            }.getOrDefault(false)

            if (httpSuccess) {
                internetWorking = true
                internetLatency = (System.currentTimeMillis() - httpStart).coerceAtLeast(1)
            }
        }

        if (!internetWorking && errorDetail == null) {
            errorDetail = "No TCP response from upstream internet gateways. Server may lack IP forwarding (sysctl net.ipv4.ip_forward=1) or NAT masquerade."
        }

        ConnectivityProbeResult(
            dnsWorking = dnsWorking,
            dnsLatencyMs = dnsLatency,
            internetWorking = internetWorking,
            internetLatencyMs = internetLatency,
            probeTarget = if (internetWorking) "1.1.1.1:53 / gstatic.com" else "None",
            errorDetail = errorDetail
        )
    }

    private fun startStatsMonitor(tunnel: Tunnel) {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            var prevRx = 0L
            var prevTx = 0L
            var consecutiveNoInternetCount = 0
            var tick = 0

            while (isActive) {
                delay(1000L)
                tick++
                val currentTunnel = activeTunnel ?: break
                val stateNow = runCatching { backend.getState(currentTunnel) }.getOrNull()
                if (stateNow != Tunnel.State.UP) {
                    if (!userRequestedDisconnect) handleUnexpectedDrop()
                    break
                }
                val stats = runCatching { backend.getStatistics(tunnel) }.getOrNull()
                var latestHandshakeMs = 0L
                if (stats != null) {
                    var totalRx = 0L
                    var totalTx = 0L
                    stats.peers().forEach { peerKey ->
                        val peerStats = stats.peer(peerKey)
                        if (peerStats != null) {
                            totalRx += peerStats.rxBytes()
                            totalTx += peerStats.txBytes()
                            if (peerStats.latestHandshakeEpochMillis() > latestHandshakeMs) {
                                latestHandshakeMs = peerStats.latestHandshakeEpochMillis()
                            }
                        }
                    }
                    val rxDelta = (totalRx - prevRx).coerceAtLeast(0L)
                    val txDelta = (totalTx - prevTx).coerceAtLeast(0L)
                    prevRx = totalRx
                    prevTx = totalTx
                    val since = _state.value.connectedSinceMillis
                    val elapsed = if (since > 0) (System.currentTimeMillis() - since) / 1000L else 0L
                    _state.update {
                        it.copy(
                            durationSec = elapsed,
                            rxBytes = totalRx,
                            txBytes = totalTx,
                            rxBytesPerSec = rxDelta,
                            txBytesPerSec = txDelta
                        )
                    }
                }

                // Periodic internet reachability check every 10 seconds
                if (tick % 10 == 0) {
                    val currentStatus = _state.value.status
                    if (currentStatus == VpnStatus.CONNECTED || currentStatus == VpnStatus.NO_INTERNET) {
                        val probe = probeInternetAccess()
                        if (probe.internetWorking && probe.dnsWorking) {
                            consecutiveNoInternetCount = 0
                            if (currentStatus == VpnStatus.NO_INTERNET) {
                                _state.update {
                                    it.copy(
                                        status = VpnStatus.CONNECTED,
                                        errorMessage = null
                                    )
                                }
                                val srvName = _state.value.activeServerName
                                SeptisNotificationHelper.postTunnelOngoing(
                                    context,
                                    "SEPTIS VPN Connected",
                                    "$srvName • WireGuard handshake verified • Internet Active"
                                )
                                logDiagnostic("INFO", "VPN", "Internet traffic restored through tunnel.")
                                SeptisTileService.requestTileRefresh(context)
                            }
                        } else {
                            consecutiveNoInternetCount++
                            if (consecutiveNoInternetCount >= 2 && currentStatus == VpnStatus.CONNECTED) {
                                val err = "No Internet: Server is dropping outbound traffic. " +
                                    (if (!probe.dnsWorking) "DNS resolution failed. " else "") +
                                    (probe.errorDetail ?: "Verify server NAT and IP forwarding.")
                                _state.update {
                                    it.copy(
                                        status = VpnStatus.NO_INTERNET,
                                        errorMessage = err
                                    )
                                }
                                val srvName = _state.value.activeServerName
                                SeptisNotificationHelper.postTunnelOngoing(
                                    context,
                                    "SEPTIS VPN: No Internet",
                                    "$srvName • Tunnel connected but internet traffic blocked."
                                )
                                logDiagnostic("WARN", "VPN", "Internet traffic lost through tunnel: $err")
                                SeptisTileService.requestTileRefresh(context)
                            }
                        }
                    }
                }
            }
        }
    }

    suspend fun selectServer(preferredId: Long, autoSelect: Boolean): ServerEntity? {
        val all = db.serverDao().getAllOnce().filter { it.isEnabled }
        if (all.isEmpty()) return null
        if (!autoSelect && preferredId > 0) {
            all.firstOrNull { it.id == preferredId }?.let { return it }
        }
        val manual = if (preferredId > 0) all.firstOrNull { it.id == preferredId } else null
        if (!autoSelect) return manual ?: all.first()

        // Measure reachability & latency across enabled servers to select best available
        val scored = all.map { server ->
            val lat = probeServerLatency(server.endpoint)
            val updated = server.copy(
                latencyMs = if (lat > 0) lat else server.latencyMs,
                lastHealthStatus = if (lat > 0) "Reachable" else "Unreachable (UDP/Restricted)"
            )
            db.serverDao().update(updated)
            val score = (if (lat > 0) lat else 9999) + (server.failureCount * 150) + server.priority
            updated to score
        }
        return scored.minByOrNull { it.second }?.first ?: all.first()
    }

    suspend fun testAllServersHealth(): List<ServerEntity> = withContext(Dispatchers.IO) {
        val all = db.serverDao().getAllOnce()
        all.map { server ->
            val lat = probeServerLatency(server.endpoint)
            val updated = server.copy(
                latencyMs = if (lat > 0) lat else -1,
                lastHealthStatus = if (lat > 0) "Reachable (${lat}ms)" else "No TCP response (WireGuard uses UDP)"
            )
            db.serverDao().update(updated)
            updated
        }
    }

    suspend fun probeServerLatency(endpoint: String): Int = withContext(Dispatchers.IO) {
        val parsed = WireGuardConfigHelper.extractHostAndPort(endpoint) ?: return@withContext -1
        val (host, port) = parsed
        val start = System.currentTimeMillis()
        // Measure DNS resolution + TCP probe (or ICMP reachability) as honest latency indicator
        return@withContext runCatching {
            val addr = InetAddress.getByName(host)
            Socket().use { socket ->
                socket.connect(InetSocketAddress(addr, port), 1800)
            }
            (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
        }.getOrElse {
            runCatching {
                val dnsStart = System.currentTimeMillis()
                val reachable = InetAddress.getByName(host).isReachable(1500)
                if (reachable) (System.currentTimeMillis() - dnsStart).toInt().coerceAtLeast(1) else -1
            }.getOrDefault(-1)
        }
    }

    suspend fun runDiagnostics(): VpnDiagnosticReport = withContext(Dispatchers.IO) {
        val permGranted = prepareVpnIntent() == null
        val activeNet = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNet)
        val linkProps = connectivityManager.getLinkProperties(activeNet)

        val isVpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }

        val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()
        val hasV4 = linkProps?.routes?.any { it.destination.address is java.net.Inet4Address } == true
        val hasV6 = linkProps?.routes?.any { it.destination.address is java.net.Inet6Address } == true

        val settings = settingsStore.settingsFlow.first()
        val v6Warning = if (settings.ipv6LeakProtection && !isVpnActive && hasV6) {
            "IPv6 interface active without VPN tunnel. Enable Always-on VPN in Android Settings for strict leak prevention."
        } else null

        // WireGuard stats inspection
        var latestHandshakeMs = 0L
        var totalRx = _state.value.rxBytes
        var totalTx = _state.value.txBytes
        val currentTunnel = activeTunnel
        if (currentTunnel != null) {
            val stats = runCatching { backend.getStatistics(currentTunnel) }.getOrNull()
            if (stats != null) {
                var rxSum = 0L
                var txSum = 0L
                stats.peers().forEach { peerKey ->
                    val p = stats.peer(peerKey)
                    if (p != null) {
                        rxSum += p.rxBytes()
                        txSum += p.txBytes()
                        if (p.latestHandshakeEpochMillis() > latestHandshakeMs) {
                            latestHandshakeMs = p.latestHandshakeEpochMillis()
                        }
                    }
                }
                totalRx = rxSum
                totalTx = txSum
            }
        }

        val handshakeAgoSec = if (latestHandshakeMs > 0L) {
            ((System.currentTimeMillis() - latestHandshakeMs) / 1000L).coerceAtLeast(0L)
        } else -1L

        // Endpoint reachability
        val endpoint = _state.value.activeEndpoint
        val endpLat = if (endpoint.isNotBlank() && endpoint != "--") {
            probeServerLatency(endpoint)
        } else -1
        val endpointReachable = endpLat > 0

        // Live Internet and DNS probe through tunnel
        val probe = probeInternetAccess()

        // Routing and firewall assessment
        val routingStatus = when {
            !isVpnActive && currentTunnel == null -> "VPN interface inactive (Direct physical network)"
            latestHandshakeMs == 0L && currentTunnel != null -> "Handshake pending/failed: Server endpoint not replying to UDP"
            !probe.internetWorking -> "Server Firewall/NAT Issue: Handshake verified, but server is dropping internet packets. Missing sysctl net.ipv4.ip_forward=1 or iptables MASQUERADE on server."
            !probe.dnsWorking -> "DNS Issue: TCP internet reachable but DNS queries failing through tunnel"
            else -> "Healthy: WireGuard tunnel, cryptographic handshake, and outbound internet routing verified"
        }

        val summary = buildString {
            appendLine("Status: ${_state.value.status.name}")
            if (latestHandshakeMs > 0L) {
                appendLine("Latest Handshake: ${handshakeAgoSec}s ago")
            } else {
                appendLine("Latest Handshake: None")
            }
            appendLine("Traffic: RX ${formatBytes(totalRx)} / TX ${formatBytes(totalTx)}")
            appendLine("Endpoint Reachability: ${if (endpointReachable) "${endpLat}ms" else "Unreachable / Filtered"}")
            appendLine("DNS Resolution: ${if (probe.dnsWorking) "Passed (${probe.dnsLatencyMs}ms)" else "Failed"}")
            appendLine("Internet Connectivity: ${if (probe.internetWorking) "Verified (${probe.internetLatencyMs}ms)" else "Failed"}")
            appendLine("Routing & Firewall: $routingStatus")
        }

        val report = VpnDiagnosticReport(
            vpnPermissionGranted = permGranted,
            systemVpnTransportActive = isVpnActive,
            activeTransportLabel = transport,
            dnsServersDetected = dnsServers,
            hasIpv4Route = hasV4,
            hasIpv6Route = hasV6,
            ipv6LeakWarning = v6Warning,
            latestHandshakeEpochMillis = latestHandshakeMs,
            latestHandshakeAgoSec = handshakeAgoSec,
            rxBytes = totalRx,
            txBytes = totalTx,
            endpointReachable = endpointReachable,
            endpointLatencyMs = endpLat,
            dnsResolutionWorking = probe.dnsWorking,
            dnsResolutionLatencyMs = probe.dnsLatencyMs,
            internetConnectivityWorking = probe.internetWorking,
            internetProbeLatencyMs = probe.internetLatencyMs,
            routingFirewallStatus = routingStatus,
            diagnosticSummary = summary
        )
        _state.update { it.copy(lastReport = report) }
        logDiagnostic("INFO", "Diagnostics", "Report: status=${_state.value.status}, inet=${probe.internetWorking}, handshakeAgo=${handshakeAgoSec}s")
        report
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.1f KB".format(java.util.Locale.US, kb)
        val mb = kb / 1024.0
        if (mb < 1024) return "%.1f MB".format(java.util.Locale.US, mb)
        val gb = mb / 1024.0
        return "%.2f GB".format(java.util.Locale.US, gb)
    }

    private fun registerNetworkCallback() {
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    refreshNetworkSnapshot()
                    scope.launch {
                        val settings = settingsStore.settingsFlow.first()
                        val st = _state.value
                        if (st.status == VpnStatus.DISCONNECTED && settings.autoConnectVpn && !userRequestedDisconnect) {
                            connect()
                        } else if (st.isUnsecuredWifi && settings.autoConnectUntrustedWifi &&
                            st.status == VpnStatus.DISCONNECTED && !userRequestedDisconnect
                        ) {
                            connect()
                        }
                    }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    refreshNetworkSnapshot()
                }

                override fun onLost(network: Network) {
                    refreshNetworkSnapshot()
                }
            })
        }
    }

    private fun refreshNetworkSnapshot() {
        val activeNet = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNet)
        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Network Active"
        }

        var unsecuredWifi = false
        var securityNote = if (transport == "Wi-Fi") "Wi-Fi transport active" else "$transport active"

        if (transport == "Wi-Fi") {
            if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true) {
                unsecuredWifi = true
                securityNote = "Captive portal / public Wi-Fi detected. VPN strongly recommended."
            } else if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) {
                securityNote = "Wi-Fi transport validated at OS level"
            } else {
                securityNote = "Wi-Fi transport active (unvalidated connectivity)"
            }
        }

        val currentIp = readActiveInterfaceIp(preferVpn = false) ?: "Unavailable"
        _state.update {
            it.copy(
                networkTransport = transport,
                localIpAddress = currentIp,
                isUnsecuredWifi = unsecuredWifi,
                wifiSecurityNote = securityNote
            )
        }
        if (unsecuredWifi) {
            scope.launch {
                val settings = settingsStore.settingsFlow.first()
                if (settings.wifiSecurityAlerts && _state.value.status != VpnStatus.CONNECTED) {
                    SeptisNotificationHelper.postSecurityAlert(
                        context,
                        "Unsecured / Captive Wi-Fi Detected",
                        "Consider enabling SEPTIS VPN to protect traffic on this network."
                    )
                }
            }
        }
    }

    private fun readActiveInterfaceIp(preferVpn: Boolean): String? {
        return runCatching {
            val activeNet = connectivityManager.activeNetwork
            val linkProps = connectivityManager.getLinkProperties(activeNet)
            val linkIps = linkProps?.linkAddresses
                ?.mapNotNull { it.address }
                ?.filter { !it.isLoopbackAddress }
                .orEmpty()
            val linkV4 = linkIps.firstOrNull { it is java.net.Inet4Address }?.hostAddress
            val linkAny = linkIps.firstOrNull()?.hostAddress

            if (!preferVpn) {
                if (linkV4 != null) return@runCatching linkV4
                if (linkAny != null) return@runCatching linkAny
            }

            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidate = interfaces
                .filter { it.isUp && !it.isLoopback }
                .sortedByDescending { iface ->
                    val isTun = iface.name.startsWith("tun") || iface.name.startsWith("wg")
                    if (preferVpn == isTun) 1 else 0
                }
                .flatMap { it.inetAddresses.toList() }
                .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            candidate.firstOrNull { it is java.net.Inet4Address }?.hostAddress
                ?: candidate.firstOrNull()?.hostAddress
        }.getOrNull()
    }

    private suspend fun logDiagnostic(level: String, category: String, message: String) {
        db.diagnosticLogDao().insert(
            DiagnosticLogEntity(level = level, category = category, message = message)
        )
        db.diagnosticLogDao().trimOldLogs()
    }
}
