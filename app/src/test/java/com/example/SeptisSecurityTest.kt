package com.example

import com.example.data.local.SeptisSettings
import com.example.security.AppSecurityController
import com.example.security.AuthTarget
import com.example.security.CryptoManager
import com.example.util.LauncherIconPreset
import com.example.vpn.WireGuardConfigHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
