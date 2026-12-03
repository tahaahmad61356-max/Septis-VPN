package com.example.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AuthTarget {
    APP_LAUNCH,
    VAULT,
    VPN_DASHBOARD,
    ADMIN_PANEL,
    SENSITIVE_EXPORT
}

data class SecuritySessionState(
    val isAppLaunchVerified: Boolean = false,
    val isVaultUnlocked: Boolean = false,
    val isVpnUnlocked: Boolean = false,
    val isAdminUnlocked: Boolean = false,
    val lastInteractionMillis: Long = System.currentTimeMillis(),
    val adminUnlockedAtMillis: Long = 0L,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
)

class AppSecurityController {
    private val _state = MutableStateFlow(SecuritySessionState())
    val state: StateFlow<SecuritySessionState> = _state.asStateFlow()

    fun recordInteraction() {
        _state.update { it.copy(lastInteractionMillis = System.currentTimeMillis()) }
    }

    /**
     * Strictly enforces sequential 3-layer progression:
     * - APP_LAUNCH -> unlocks Music Player only.
     * - VAULT -> requires APP_LAUNCH and unlocks Vault only (never VPN).
     * - VPN_DASHBOARD -> requires VAULT and fresh multi-factor auth (never auto-reused).
     */
    fun canAttemptTarget(target: AuthTarget): Boolean {
        val s = _state.value
        return when (target) {
            AuthTarget.APP_LAUNCH -> true
            AuthTarget.VAULT -> s.isAppLaunchVerified
            AuthTarget.VPN_DASHBOARD -> s.isAppLaunchVerified && s.isVaultUnlocked
            AuthTarget.ADMIN_PANEL, AuthTarget.SENSITIVE_EXPORT -> s.isAppLaunchVerified && s.isVpnUnlocked
        }
    }

    fun unlockTarget(target: AuthTarget): Boolean {
        if (!canAttemptTarget(target)) return false
        val now = System.currentTimeMillis()
        _state.update { current ->
            when (target) {
                AuthTarget.APP_LAUNCH -> current.copy(
                    isAppLaunchVerified = true,
                    lastInteractionMillis = now,
                    failedAttempts = 0,
                    lockoutUntilMillis = 0L
                )
                AuthTarget.VAULT -> current.copy(
                    isVaultUnlocked = true,
                    lastInteractionMillis = now,
                    failedAttempts = 0,
                    lockoutUntilMillis = 0L
                )
                AuthTarget.VPN_DASHBOARD -> current.copy(
                    isVpnUnlocked = true,
                    lastInteractionMillis = now,
                    failedAttempts = 0,
                    lockoutUntilMillis = 0L
                )
                AuthTarget.ADMIN_PANEL -> current.copy(
                    isAdminUnlocked = true,
                    adminUnlockedAtMillis = now,
                    lastInteractionMillis = now,
                    failedAttempts = 0,
                    lockoutUntilMillis = 0L
                )
                AuthTarget.SENSITIVE_EXPORT -> current.copy(
                    lastInteractionMillis = now,
                    failedAttempts = 0,
                    lockoutUntilMillis = 0L
                )
            }
        }
        return true
    }

    fun recordFailedAttempt(): Long {
        val now = System.currentTimeMillis()
        var lockoutUntil = 0L
        _state.update { current ->
            val attempts = current.failedAttempts + 1
            lockoutUntil = when {
                attempts >= 8 -> now + 120_000L
                attempts >= 5 -> now + 30_000L
                attempts >= 3 -> now + 10_000L
                else -> 0L
            }
            current.copy(failedAttempts = attempts, lockoutUntilMillis = lockoutUntil)
        }
        return lockoutUntil
    }

    fun isLockedOut(): Boolean {
        val until = _state.value.lockoutUntilMillis
        return until > System.currentTimeMillis()
    }

    fun remainingLockoutSeconds(): Long {
        val diff = _state.value.lockoutUntilMillis - System.currentTimeMillis()
        return if (diff > 0) (diff / 1000L) + 1L else 0L
    }

    fun lockAllProtectedLayers() {
        _state.update {
            it.copy(
                isVaultUnlocked = false,
                isVpnUnlocked = false,
                isAdminUnlocked = false,
                adminUnlockedAtMillis = 0L
            )
        }
    }

    fun lockAllIncludingLaunch() {
        _state.update {
            it.copy(
                isAppLaunchVerified = false,
                isVaultUnlocked = false,
                isVpnUnlocked = false,
                isAdminUnlocked = false,
                adminUnlockedAtMillis = 0L
            )
        }
    }

    fun lockVaultOnly() {
        _state.update {
            it.copy(
                isVaultUnlocked = false,
                isVpnUnlocked = false,
                isAdminUnlocked = false,
                adminUnlockedAtMillis = 0L
            )
        }
    }

    fun lockVpnOnly() {
        _state.update {
            it.copy(
                isVpnUnlocked = false,
                isAdminUnlocked = false,
                adminUnlockedAtMillis = 0L
            )
        }
    }

    fun lockAdminOnly() {
        _state.update { it.copy(isAdminUnlocked = false, adminUnlockedAtMillis = 0L) }
    }

    fun checkTimeouts(inactivityTimeoutSec: Int, adminTimeoutSec: Int = 300) {
        val now = System.currentTimeMillis()
        val s = _state.value
        val hasProtectedSession = s.isVaultUnlocked || s.isVpnUnlocked
        if (hasProtectedSession && inactivityTimeoutSec > 0) {
            if (now - s.lastInteractionMillis > inactivityTimeoutSec * 1000L) {
                lockAllProtectedLayers()
                return
            }
        }
        if (s.isAdminUnlocked && now - s.adminUnlockedAtMillis > adminTimeoutSec * 1000L) {
            lockAdminOnly()
        }
    }
}
