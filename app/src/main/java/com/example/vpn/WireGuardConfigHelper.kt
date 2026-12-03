package com.example.vpn

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.local.SeptisSettings
import com.example.data.local.SplitTunnelMode
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.wireguard.config.Config
import com.wireguard.config.InetEndpoint
import com.wireguard.config.InetNetwork
import com.wireguard.config.Interface
import com.wireguard.config.Peer
import com.wireguard.crypto.Key
import com.wireguard.crypto.KeyPair
import java.io.BufferedReader
import java.io.StringReader
import java.net.InetAddress

data class ParsedWireGuardSummary(
    val endpoint: String,
    val peerPublicKey: String,
    val addresses: String,
    val dnsServers: String,
    val allowedIps: String,
    val hasPrivateKey: Boolean,
    val config: Config
)

object WireGuardConfigHelper {

    fun generateKeyPair(): Pair<String, String> {
        val kp = KeyPair()
        return kp.privateKey.toBase64() to kp.publicKey.toBase64()
    }

    fun parseAndValidate(configText: String): Result<ParsedWireGuardSummary> = runCatching {
        val trimmed = configText.trim()
        require(trimmed.isNotEmpty()) { "Configuration text is empty" }
        require(!trimmed.contains("<REDACTED_ON_EXPORT>")) {
            "This backup redacted its PrivateKey. Re-enter a valid WireGuard PrivateKey."
        }
        val config = Config.parse(BufferedReader(StringReader(trimmed)))
        val firstPeer = config.peers.firstOrNull()
            ?: throw IllegalArgumentException("WireGuard config must contain at least one [Peer] block")
        val endpoint = firstPeer.endpoint.orElse(null)?.toString()
            ?: throw IllegalArgumentException("[Peer] must define a valid Endpoint (host:port)")
        val pubKey = firstPeer.publicKey.toBase64()
        val addresses = config.`interface`.addresses.joinToString(", ")
        val dns = config.`interface`.dnsServers.joinToString(", ") { it.hostAddress ?: "" }
        val allowed = firstPeer.allowedIps.joinToString(", ")
        ParsedWireGuardSummary(
            endpoint = endpoint,
            peerPublicKey = pubKey,
            addresses = addresses,
            dnsServers = dns,
            allowedIps = allowed,
            hasPrivateKey = true,
            config = config
        )
    }

    fun buildConfigText(
        privateKey: String,
        address: String,
        dns: String,
        peerPublicKey: String,
        endpoint: String,
        allowedIps: String = "0.0.0.0/0, ::/0",
        persistentKeepalive: Int = 25,
        mtu: Int = 1280
    ): String = buildString {
        appendLine("[Interface]")
        appendLine("PrivateKey = ${privateKey.trim()}")
        appendLine("Address = ${address.trim()}")
        val resolvedDns = dns.trim().ifBlank { "1.1.1.1, 1.0.0.1" }
        appendLine("DNS = $resolvedDns")
        if (mtu in 1200..1500) appendLine("MTU = $mtu")
        appendLine()
        appendLine("[Peer]")
        appendLine("PublicKey = ${peerPublicKey.trim()}")
        appendLine("Endpoint = ${endpoint.trim()}")
        appendLine("AllowedIPs = ${allowedIps.trim().ifBlank { "0.0.0.0/0, ::/0" }}")
        val keepalive = if (persistentKeepalive > 0) persistentKeepalive else 25
        appendLine("PersistentKeepalive = $keepalive")
    }

    fun applySettingsOverrides(baseConfigText: String, settings: SeptisSettings): Config {
        val base = Config.parse(BufferedReader(StringReader(baseConfigText.trim())))
        val baseIface = base.`interface`

        val ifaceBuilder = Interface.Builder()
            .setKeyPair(baseIface.keyPair)
            .addAddresses(baseIface.addresses)

        // DNS handling: ensure reliable DNS servers are ALWAYS present
        val dnsToApply = mutableListOf<InetAddress>()
        if (settings.useCustomDns && settings.customDns.isNotBlank()) {
            val custom = settings.customDns.split(",", " ", ";").mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty()) null else runCatching { InetAddress.getByName(clean) }.getOrNull()
            }
            dnsToApply.addAll(custom)
        }
        if (dnsToApply.isEmpty() && baseIface.dnsServers.isNotEmpty()) {
            dnsToApply.addAll(baseIface.dnsServers)
        }
        // Critical fix: If no DNS servers are configured, inject reliable fallback DNS!
        // Leaving Android VpnService interface with 0 DNS servers causes instant "Connected but No Internet"
        if (dnsToApply.isEmpty()) {
            listOf("1.1.1.1", "1.0.0.1", "8.8.8.8", "8.8.4.4").forEach { fallbackIp ->
                runCatching { InetAddress.getByName(fallbackIp) }.getOrNull()?.let { dnsToApply.add(it) }
            }
        }
        dnsToApply.forEach { ifaceBuilder.addDnsServer(it) }

        // MTU override
        ifaceBuilder.setMtu(settings.vpnMtu.coerceIn(1200, 1500))

        // Split tunneling
        when (settings.splitTunnelMode) {
            SplitTunnelMode.BYPASS_SELECTED -> {
                settings.splitTunnelPackages.forEach { pkg ->
                    if (pkg.isNotBlank()) ifaceBuilder.excludeApplication(pkg)
                }
            }
            SplitTunnelMode.ONLY_SELECTED -> {
                settings.splitTunnelPackages.forEach { pkg ->
                    if (pkg.isNotBlank()) ifaceBuilder.includeApplication(pkg)
                }
            }
            SplitTunnelMode.DISABLED -> Unit
        }

        val configBuilder = Config.Builder().setInterface(ifaceBuilder.build())

        base.peers.forEach { peer ->
            val peerBuilder = Peer.Builder()
                .setPublicKey(peer.publicKey)
            peer.preSharedKey.ifPresent { peerBuilder.setPreSharedKey(it) }
            peer.endpoint.ifPresent { peerBuilder.setEndpoint(it) }
            
            // PersistentKeepalive: crucial for NAT traversal and maintaining stateful firewall routes
            val keepalive = when {
                settings.persistentKeepalive > 0 -> settings.persistentKeepalive
                peer.persistentKeepalive.orElse(0) > 0 -> peer.persistentKeepalive.get()
                else -> 25
            }
            peerBuilder.setPersistentKeepalive(keepalive)

            // AllowedIPs routing: ensure full internet (0.0.0.0/0) is routed through tunnel when IPv4 is enabled
            val baseAllowed = peer.allowedIps.toMutableList()
            val hasV4Default = baseAllowed.any { it.address.hostAddress == "0.0.0.0" && it.mask == 0 }
            if (settings.ipv4Enabled && !hasV4Default) {
                runCatching { baseAllowed.add(InetNetwork.parse("0.0.0.0/0")) }
            }
            val hasV6Default = baseAllowed.any {
                (it.address.hostAddress == "::" || it.address.hostAddress == "0:0:0:0:0:0:0:0") && it.mask == 0
            }
            if (settings.ipv6LeakProtection && !hasV6Default) {
                runCatching { baseAllowed.add(InetNetwork.parse("::/0")) }
            }

            val filteredAllowed = baseAllowed.filter { net ->
                val isV6 = net.address.hostAddress?.contains(":") == true
                if (!settings.ipv4Enabled && !isV6) false
                else true
            }
            if (filteredAllowed.isNotEmpty()) {
                peerBuilder.addAllowedIps(filteredAllowed)
            } else {
                peerBuilder.addAllowedIp(InetNetwork.parse("0.0.0.0/0"))
            }
            configBuilder.addPeer(peerBuilder.build())
        }

        return configBuilder.build()
    }

    fun extractHostAndPort(endpoint: String): Pair<String, Int>? {
        val clean = endpoint.trim()
        val lastColon = clean.lastIndexOf(':')
        if (lastColon <= 0 || lastColon == clean.lastIndex) return null
        val host = clean.substring(0, lastColon).removePrefix("[").removeSuffix("]")
        val port = clean.substring(lastColon + 1).toIntOrNull() ?: return null
        return host to port
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        bmp
    }.getOrNull()

    fun decodeQrFromBitmap(bitmap: Bitmap): String? = runCatching {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        MultiFormatReader().decode(binary).text
    }.getOrNull()

    fun buildDevicePeerSnippet(deviceName: String, publicKey: String, assignedIp: String): String {
        return """
            # SEPTIS Personal Device Peer: $deviceName
            [Peer]
            PublicKey = $publicKey
            AllowedIPs = $assignedIp
        """.trimIndent()
    }
}
