package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricCapability {
    AVAILABLE_BIOMETRIC_AND_CREDENTIAL,
    AVAILABLE_CREDENTIAL_ONLY,
    UNAVAILABLE
}

enum class BiometricModality {
    FACE,
    FINGERPRINT,
    ANY
}

data class BiometricModalityReport(
    val hasFaceHardware: Boolean,
    val hasFingerprintHardware: Boolean,
    val canStrongBiometric: Boolean,
    val canWeakBiometric: Boolean,
    val canDeviceCredential: Boolean,
    val faceReady: Boolean,
    val fingerprintReady: Boolean,
    val statusDetail: String
)

object BiometricAuthHelper {

    fun checkCapability(context: Context): BiometricCapability {
        val manager = BiometricManager.from(context)
        val strongOrWeak = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        val withCredential = strongOrWeak or BiometricManager.Authenticators.DEVICE_CREDENTIAL

        val canBiometric = manager.canAuthenticate(strongOrWeak) == BiometricManager.BIOMETRIC_SUCCESS
        val canCredential = manager.canAuthenticate(withCredential) == BiometricManager.BIOMETRIC_SUCCESS

        return when {
            canBiometric -> BiometricCapability.AVAILABLE_BIOMETRIC_AND_CREDENTIAL
            canCredential -> BiometricCapability.AVAILABLE_CREDENTIAL_ONLY
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun inspectHardwareReport(context: Context): BiometricModalityReport {
        val pm = context.packageManager
        val hasFace = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        } else {
            false
        }
        val hasFinger = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val mgr = BiometricManager.from(context)
        val canStrong = mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
        val canWeak = mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        val canCred = mgr.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

        val faceReady = hasFace && (canWeak || canStrong)
        val fingerReady = hasFinger && canStrong

        val detail = buildString {
            append(if (faceReady) "Face hardware ready" else if (hasFace) "Face hardware present (not enrolled)" else "No Face sensor detected")
            append(" • ")
            append(if (fingerReady) "Fingerprint ready" else if (hasFinger) "Fingerprint sensor present (not enrolled)" else "No Fingerprint sensor detected")
            if (!faceReady || !fingerReady) {
                append(" • Fallback policy: Owner PIN / Device Credential required.")
            } else {
                append(" • Note: Android BiometricPrompt delegates sensor selection to the OS when multiple biometrics are enrolled.")
            }
        }

        return BiometricModalityReport(
            hasFaceHardware = hasFace,
            hasFingerprintHardware = hasFinger,
            canStrongBiometric = canStrong,
            canWeakBiometric = canWeak,
            canDeviceCredential = canCred,
            faceReady = faceReady,
            fingerprintReady = fingerReady,
            statusDetail = detail
        )
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        modality: BiometricModality = BiometricModality.ANY,
        allowDeviceCredential: Boolean = false,
        onSuccess: () -> Unit,
        onFallbackPin: (String?) -> Unit,
        onError: (String) -> Unit
    ) {
        val report = inspectHardwareReport(activity)
        when (modality) {
            BiometricModality.FACE -> {
                if (!report.canWeakBiometric && !report.canStrongBiometric) {
                    onFallbackPin("Face/biometric authentication unavailable on this device. Use Fingerprint or Owner PIN fallback.")
                    return
                }
            }
            BiometricModality.FINGERPRINT -> {
                if (!report.canStrongBiometric) {
                    onFallbackPin("Fingerprint authentication unavailable on this device. Use Owner PIN fallback.")
                    return
                }
            }
            BiometricModality.ANY -> {
                if (!report.canWeakBiometric && !report.canStrongBiometric && !allowDeviceCredential) {
                    onFallbackPin("Biometrics unavailable on this device. Enter Owner PIN.")
                    return
                }
            }
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onFallbackPin(null)
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED -> onError("Authentication canceled")
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE,
                        BiometricPrompt.ERROR_HW_NOT_PRESENT -> onFallbackPin(errString.toString())
                        else -> onError(errString.toString())
                    }
                }
            }
        )

        val authenticators = when (modality) {
            BiometricModality.FACE -> BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.BIOMETRIC_STRONG
            BiometricModality.FINGERPRINT -> BiometricManager.Authenticators.BIOMETRIC_STRONG
            BiometricModality.ANY -> BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setConfirmationRequired(false)

        if (allowDeviceCredential && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(authenticators or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else {
            builder.setAllowedAuthenticators(authenticators)
            builder.setNegativeButtonText("Use Fallback / PIN")
        }

        runCatching {
            prompt.authenticate(builder.build())
        }.onFailure {
            onFallbackPin(it.message)
        }
    }
}
