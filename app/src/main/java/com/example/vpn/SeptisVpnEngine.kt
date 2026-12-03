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
    DISCONNECTING,
    RECONNECTING,
    ERROR
}

data class VpnDiagnosticReport(
    val vpnPermissionGranted: Boolean,
    val systemVpnTransportActive: Boolean,
    val activeTransportLabel: String,
    val dnsServersDetected: List<String>,
    val hasIpv4Route: Boolean,
    val hasIpv6Route: Boolean,
    val ipv6LeakWarning: String?,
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
            withContext(Dispatchers.IO) {
                runCatching { InetAddress.getByName(hostPort.first) }
                    .getOrElse {
                        throw IllegalStateException("Cannot resolve WireGuard server host '${hostPort.first}'. Check DNS or network connectivity.")
                    }
            }

            val measuredLatency = probeServerLatency(server.endpoint)

            val tunnel = object : Tunnel {
                override fun getName(): String = "septis_wg_${server.id}"
                override fun onStateChange(newState: Tunnel.State) {
                    if (newState == Tunnel.State.DOWN && !userRequestedDisconnect &&
                        _state.value.status == VpnStatus.CONNECTED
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
            var lastTxBytes = 0L
            var lastRxBytes = 0L
            while (System.currentTimeMillis() < deadline && !userRequestedDisconnect) {
                val stats = withContext(Dispatchers.IO) {
                    runCatching { backend.getStatistics(tunnel) }.getOrNull()
                }
                if (stats != null) {
                    var txSum = 0L
                    var rxSum = 0L
                    var hasHandshake = false
                    stats.peers().forEach { peerKey ->
                        val pStats = stats.peer(peerKey)
                        if (pStats != null) {
                            txSum += pStats.txBytes()
                            rxSum += pStats.rxBytes()
                            if (pStats.latestHandshakeEpochMillis() > 0L) {
                                hasHandshake = true
                            }
                        }
                    }
                    lastTxBytes = txSum
                    lastRxBytes = rxSum
                    if (hasHandshake || rxSum > 0L) {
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
                throw IllegalStateException(
                    "WireGuard peer handshake timed out with ${server.endpoint} " +
                        "(sent ${lastTxBytes}B, received ${lastRxBytes}B). " +
                        "Verify Server Endpoint, Peer PublicKey, Client PrivateKey, and UDP firewall."
                )
            }

            activeTunnel = tunnel
            val now = System.currentTimeMillis()
            db.serverDao().update(
                server.copy(
                    latencyMs = if (measuredLatency > 0) measuredLatency else server.latencyMs,
                    lastConnectedAt = now,
                    lastHealthStatus = "Handshake Verified"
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
                    status = VpnStatus.CONNECTED,
                    tunnelIpAddress = tunnelAddr,
                    localIpAddress = readActiveInterfaceIp(preferVpn = false) ?: it.localIpAddress,
                    connectedSinceMillis = now,
                    durationSec = 0L,
                    rxBytes = lastRxBytes,
                    txBytes = lastTxBytes,
                    latencyMs = if (measuredLatency > 0) measuredLatency else it.latencyMs,
                    errorMessage = null
                )
            }

            if (settings.notifyVpnEvents) {
                SeptisNotificationHelper.postTunnelOngoing(
                    context,
                    "SEPTIS VPN Connected",
                    "${server.name} (${server.city}) • WireGuard handshake verified"
                )
                SeptisNotificationHelper.postVpnEvent(
                    context,
                    "Connection Secured",
                    "Connected to ${server.name} (${server.endpoint})"
                )
            }
            logDiagnostic("INFO", "VPN", "Handshake verified & connected to ${server.name} (${server.endpoint})")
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

    private fun startStatsMonitor(tunnel: Tunnel) {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            var prevRx = 0L
            var prevTx = 0L
            while (isActive) {
                delay(1000L)
                val currentTunnel = activeTunnel ?: break
                val stateNow = runCatching { backend.getState(currentTunnel) }.getOrNull()
                if (stateNow != Tunnel.State.UP) {
                    if (!userRequestedDisconnect) handleUnexpectedDrop()
                    break
                }
                val stats = runCatching { backend.getStatistics(tunnel) }.getOrNull()
                if (stats != null) {
                    var totalRx = 0L
                    var totalTx = 0L
                    stats.peers().forEach { peerKey ->
                        val peerStats = stats.peer(peerKey)
                        totalRx += peerStats?.rxBytes ?: 0L
                        totalTx += peerStats?.txBytes ?: 0L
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

        val report = VpnDiagnosticReport(
            vpnPermissionGranted = permGranted,
            systemVpnTransportActive = isVpnActive,
            activeTransportLabel = transport,
            dnsServersDetected = dnsServers,
            hasIpv4Route = hasV4,
            hasIpv6Route = hasV6,
            ipv6LeakWarning = v6Warning
        )
        _state.update { it.copy(lastReport = report) }
        logDiagnostic("INFO", "Diagnostics", "Transport=$transport, VPN=$isVpnActive, DNS=${dnsServers.size}")
        report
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
