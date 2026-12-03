package com.example

import com.example.data.local.SeptisSettings
import com.example.security.AppSecurityController
import com.example.security.AuthTarget
import com.example.security.CryptoManager
import com.example.security.FaceMatchStatus
import com.example.security.FaceProfileManager
import com.example.util.LauncherIconPreset
import com.example.vpn.WireGuardConfigHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeptisSecurityTest {

    @Test
    fun `pbkdf2 secret hashing verifies valid and rejects invalid pins`() {
        val (hash, salt) = CryptoManager.hashSecret("849201")
        assertTrue(CryptoManager.verifySecret("849201", hash, salt))
        assertFalse(CryptoManager.verifySecret("000000", hash, salt))
        assertFalse(CryptoManager.verifySecret("", hash, salt))
    }

    @Test
    fun `passphrase backup encryption round-trips and rejects tampered payload`() {
        val sample = "SEPTIS-VAULT-PAYLOAD-CHECK".toByteArray(Charsets.UTF_8)
        val encrypted = CryptoManager.encryptWithPassphrase(sample, "RoyalLion#1")
        val decrypted = CryptoManager.decryptWithPassphrase(encrypted, "RoyalLion#1")
        assertEquals(String(sample, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))

        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        val failed = runCatching {
            CryptoManager.decryptWithPassphrase(tampered, "RoyalLion#1")
        }
        assertTrue(failed.isFailure)
    }

    @Test
    fun `three-layer security controller blocks layer skipping and session reuse`() {
        val controller = AppSecurityController()

        // Initially nothing is verified; cannot jump straight to Vault, VPN, or Admin
        assertTrue(controller.canAttemptTarget(AuthTarget.APP_LAUNCH))
        assertFalse(controller.canAttemptTarget(AuthTarget.VAULT))
        assertFalse(controller.canAttemptTarget(AuthTarget.VPN_DASHBOARD))
        assertFalse(controller.canAttemptTarget(AuthTarget.ADMIN_PANEL))
        assertFalse(controller.unlockTarget(AuthTarget.VAULT))
        assertFalse(controller.unlockTarget(AuthTarget.VPN_DASHBOARD))

        // Layer 1: App Launch Face Auth -> opens Music Player only; VPN still blocked directly
        assertTrue(controller.unlockTarget(AuthTarget.APP_LAUNCH))
        assertTrue(controller.state.value.isAppLaunchVerified)
        assertTrue(controller.canAttemptTarget(AuthTarget.VAULT))
        assertFalse(controller.canAttemptTarget(AuthTarget.VPN_DASHBOARD))
        assertFalse(controller.unlockTarget(AuthTarget.VPN_DASHBOARD))

        // Layer 2: Vault unlocked -> VPN attempt allowed, NEVER auto-unlocked by Vault session
        assertTrue(controller.unlockTarget(AuthTarget.VAULT))
        assertTrue(controller.state.value.isVaultUnlocked)
        assertFalse(controller.state.value.isVpnUnlocked)
        assertTrue(controller.canAttemptTarget(AuthTarget.VPN_DASHBOARD))
        assertFalse(controller.canAttemptTarget(AuthTarget.ADMIN_PANEL))

        // Layer 3: Fresh VPN verification unlocks VPN only; Admin still gated
        assertTrue(controller.unlockTarget(AuthTarget.VPN_DASHBOARD))
        assertTrue(controller.state.value.isVpnUnlocked)
        assertFalse(controller.state.value.isAdminUnlocked)
        assertTrue(controller.canAttemptTarget(AuthTarget.ADMIN_PANEL))

        // Locking Vault cascades to lock VPN & Admin
        controller.lockVaultOnly()
        assertFalse(controller.state.value.isVaultUnlocked)
        assertFalse(controller.state.value.isVpnUnlocked)
        assertFalse(controller.state.value.isAdminUnlocked)
        assertTrue(controller.state.value.isAppLaunchVerified)

        // Full lock resets everything including launch gate
        controller.lockAllIncludingLaunch()
        assertFalse(controller.state.value.isAppLaunchVerified)
    }

    @Test
    fun `repeated failed pin attempts trigger lockout backoff`() {
        val controller = AppSecurityController()
        assertFalse(controller.isLockedOut())
        controller.recordFailedAttempt()
        controller.recordFailedAttempt()
        assertFalse(controller.isLockedOut())
        val lockoutUntil = controller.recordFailedAttempt()
        assertTrue(lockoutUntil > System.currentTimeMillis())
        assertTrue(controller.isLockedOut())
        assertTrue(controller.remainingLockoutSeconds() > 0L)
    }

    @Test
    fun `wireguard keypair config validation and custom settings overrides work`() {
        val (priv, pub) = WireGuardConfigHelper.generateKeyPair()
        val (_, peerPub) = WireGuardConfigHelper.generateKeyPair()
        val conf = WireGuardConfigHelper.buildConfigText(
            privateKey = priv,
            address = "10.8.0.2/32",
            dns = "1.1.1.1",
            peerPublicKey = peerPub,
            endpoint = "203.0.113.10:51820"
        )
        val parsed = WireGuardConfigHelper.parseAndValidate(conf)
        assertTrue(parsed.isSuccess)
        val summary = parsed.getOrThrow()
        assertEquals("203.0.113.10:51820", summary.endpoint)
        assertEquals(peerPub, summary.peerPublicKey)
        assertTrue(pub.isNotBlank())

        val settings = SeptisSettings(
            useCustomDns = true,
            customDns = "9.9.9.9, 1.0.0.1",
            vpnMtu = 1380,
            persistentKeepalive = 30
        )
        val applied = WireGuardConfigHelper.applySettingsOverrides(conf, settings)
        assertEquals(1380, applied.`interface`.mtu.orElse(0))
        assertEquals(30, applied.peers.first().persistentKeepalive.orElse(0))
        assertTrue(applied.`interface`.dnsServers.any { it.hostAddress == "9.9.9.9" })

        val badConf = WireGuardConfigHelper.parseAndValidate("[Interface]\nAddress = 10.0.0.1/32")
        assertTrue(badConf.isFailure)
    }

    @Test
    fun `wireguard config missing dns automatically gets fallback dns and full internet default route`() {
        val (priv, _) = WireGuardConfigHelper.generateKeyPair()
        val (_, peerPub) = WireGuardConfigHelper.generateKeyPair()
        // Config with NO DNS line and only local subnet AllowedIPs
        val confNoDns = """
            [Interface]
            PrivateKey = $priv
            Address = 10.8.0.5/32

            [Peer]
            PublicKey = $peerPub
            Endpoint = 198.51.100.1:51820
            AllowedIPs = 10.8.0.0/24
        """.trimIndent()

        val settings = SeptisSettings(
            useCustomDns = false,
            ipv4Enabled = true,
            ipv6LeakProtection = true
        )
        val applied = WireGuardConfigHelper.applySettingsOverrides(confNoDns, settings)

        // Fallback DNS must be injected so Android doesn't route traffic into a blackhole without DNS
        assertTrue(applied.`interface`.dnsServers.isNotEmpty())
        assertTrue(applied.`interface`.dnsServers.any { it.hostAddress == "1.1.1.1" || it.hostAddress == "8.8.8.8" })

        // 0.0.0.0/0 must be present in AllowedIPs for full internet routing
        val allowedIps = applied.peers.first().allowedIps
        assertTrue(allowedIps.any { it.address.hostAddress == "0.0.0.0" && it.mask == 0 })
        assertTrue(applied.peers.first().persistentKeepalive.orElse(0) >= 25)
    }

    @Test
    fun `face profile descriptor encodes decodes matches owner and rejects mismatch or frozen frames`() {
        val owner = listOf(0.02f, 0.62f, 0.78f, 0.45f, 0.84f, 0.85f, 1.18f, 1.19f, 0.44f, 0.82f)
        val encoded = FaceProfileManager.encodeDescriptor(owner)
        val decoded = FaceProfileManager.decodeDescriptor(encoded)
        assertNotNull(decoded)
        assertEquals(10, decoded!!.size)
        assertNull(FaceProfileManager.decodeDescriptor("invalid"))

        val unEnrolled = FaceProfileManager.evaluateAgainstEnrolled(null, listOf(owner))
        assertEquals(FaceMatchStatus.NOT_ENROLLED, unEnrolled.status)

        val liveOwnerFrames = listOf(
            owner,
            owner.mapIndexed { idx, v -> if (idx == 1) v + 0.01f else v },
            owner.mapIndexed { idx, v -> if (idx == 2) v - 0.008f else v }
        )
        assertTrue(FaceProfileManager.hasNaturalMicroVariation(liveOwnerFrames))
        assertFalse(FaceProfileManager.hasNaturalMicroVariation(listOf(owner, owner, owner)))

        val matched = FaceProfileManager.evaluateAgainstEnrolled(decoded, liveOwnerFrames)
        assertEquals(FaceMatchStatus.MATCHED, matched.status)
        assertTrue(matched.similarity >= FaceProfileManager.MATCH_THRESHOLD)

        val intruder = listOf(0.42f, 1.15f, 1.32f, 0.90f, 1.40f, 0.55f, 1.80f, 0.72f, 0.25f, 1.35f)
        val rejected = FaceProfileManager.evaluateAgainstEnrolled(decoded, listOf(intruder))
        assertEquals(FaceMatchStatus.MISMATCH, rejected.status)
        assertTrue(rejected.similarity < FaceProfileManager.MATCH_THRESHOLD)
    }

    @Test
    fun `launcher icon presets use unique non-vpn neutral aliases`() {
        val presets = LauncherIconPreset.entries
        assertEquals(3, presets.size)
        assertEquals(presets.size, presets.map { it.aliasClassName }.toSet().size)
        presets.forEach { preset ->
            assertFalse(preset.displayName.contains("VPN", ignoreCase = true))
            assertFalse(preset.displayName.contains("Vault", ignoreCase = true))
        }
    }
}
