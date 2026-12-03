package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Password
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.security.AuthTarget
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricModality
import com.example.security.FaceScanMode
import com.example.security.FaceScannerComponent
import com.example.ui.components.SheruAnimatedMascot
import com.example.ui.components.SheruSequence
import com.example.ui.theme.MusicBackground
import com.example.ui.theme.MusicGlow
import com.example.ui.theme.MusicPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultGlow
import com.example.ui.theme.VaultPrimary
import com.example.ui.theme.VpnBackground
import com.example.ui.theme.VpnGlow
import com.example.ui.theme.VpnPrimary
import kotlinx.coroutines.delay

private enum class AuthStepType {
    FACE_VERIFY,
    FINGERPRINT_VERIFY,
    PIN_VERIFY
}

@Composable
fun AuthGateScreen(
    target: AuthTarget,
    biometricEnabled: Boolean,
    encryptedFaceTemplate: String,
    isLockedOut: () -> Boolean,
    remainingLockoutSeconds: () -> Long,
    onSaveFaceTemplate: (String) -> Unit,
    onVerifyPinOnly: (String) -> Boolean,
    onAllStepsVerified: (AuthTarget) -> Unit,
    onCancel: (() -> Unit)?
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val hwReport = remember { BiometricAuthHelper.inspectHardwareReport(context) }

    val requiredSteps = remember(target) {
        when (target) {
            AuthTarget.APP_LAUNCH -> listOf(AuthStepType.FACE_VERIFY)
            AuthTarget.VAULT -> listOf(AuthStepType.FINGERPRINT_VERIFY, AuthStepType.FACE_VERIFY)
            AuthTarget.VPN_DASHBOARD -> listOf(
                AuthStepType.FACE_VERIFY,
                AuthStepType.FINGERPRINT_VERIFY,
                AuthStepType.PIN_VERIFY
            )
            AuthTarget.ADMIN_PANEL, AuthTarget.SENSITIVE_EXPORT -> listOf(AuthStepType.PIN_VERIFY)
        }
    }

    var currentStepIndex by remember(target) { mutableIntStateOf(0) }
    var pinInput by remember(target, currentStepIndex) { mutableStateOf("") }
    var showPinFallback by remember(target, currentStepIndex) { mutableStateOf(false) }
    var enrollWithCameraActive by remember(target, currentStepIndex) { mutableStateOf(false) }
    var hardwareNotice by remember(target) { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var lockoutSec by remember { mutableLongStateOf(remainingLockoutSeconds()) }

    val currentStep = requiredSteps.getOrElse(currentStepIndex) { AuthStepType.PIN_VERIFY }

    fun advanceOrFinish() {
        errorText = null
        hardwareNotice = null
        pinInput = ""
        showPinFallback = false
        enrollWithCameraActive = false
        if (currentStepIndex + 1 < requiredSteps.size) {
            currentStepIndex++
        } else {
            onAllStepsVerified(target)
        }
    }

    LaunchedEffect(errorText) {
        while (isLockedOut()) {
            lockoutSec = remainingLockoutSeconds()
            delay(1000L)
        }
        lockoutSec = 0L
    }

    fun triggerFingerprintPrompt() {
        if (isLockedOut()) {
            errorText = "Locked out for ${remainingLockoutSeconds()}s due to repeated failed attempts."
            return
        }
        if (activity == null || !biometricEnabled) {
            showPinFallback = true
            hardwareNotice = if (!biometricEnabled) {
                "Biometric prompt disabled in settings. Enter Owner PIN/Password fallback."
            } else {
                "Biometric prompt unavailable in this host. Enter Owner PIN/Password fallback."
            }
            return
        }
        if (!hwReport.fingerprintReady) {
            showPinFallback = true
            hardwareNotice = "Fingerprint sensor is not enrolled/supported on this device. Complete this step using your Owner PIN."
            return
        }

        BiometricAuthHelper.authenticate(
            activity = activity,
            title = when (target) {
                AuthTarget.VAULT -> "Step 1: Fingerprint Verification"
                AuthTarget.VPN_DASHBOARD -> "Step 2: Fingerprint Verification"
                else -> "Fingerprint Verification"
            },
            subtitle = "Authenticate with device Fingerprint biometric hardware",
            modality = BiometricModality.FINGERPRINT,
            allowDeviceCredential = false,
            onSuccess = { advanceOrFinish() },
            onFallbackPin = { reason ->
                showPinFallback = true
                if (!reason.isNullOrBlank()) hardwareNotice = reason
            },
            onError = { msg -> errorText = msg }
        )
    }

    LaunchedEffect(target, currentStepIndex) {
        when (currentStep) {
            AuthStepType.PIN_VERIFY -> showPinFallback = true
            AuthStepType.FINGERPRINT_VERIFY -> triggerFingerprintPrompt()
            AuthStepType.FACE_VERIFY -> {
                if (encryptedFaceTemplate.isBlank()) {
                    showPinFallback = true
                    hardwareNotice = "No enrolled face profile stored yet. Enter Owner PIN to unlock or enroll your face via front camera."
                }
            }
        }
    }

    val targetLogo = when (target) {
        AuthTarget.APP_LAUNCH -> R.drawable.logo_music_player
        AuthTarget.VAULT -> R.drawable.logo_private_vault
        AuthTarget.VPN_DASHBOARD, AuthTarget.ADMIN_PANEL, AuthTarget.SENSITIVE_EXPORT -> R.drawable.logo_septis_vpn
    }
    val targetAccent = when (target) {
        AuthTarget.APP_LAUNCH -> MusicGlow
        AuthTarget.VAULT -> VaultGlow
        else -> VpnGlow
    }
    val targetButtonBg = when (target) {
        AuthTarget.APP_LAUNCH -> MusicPrimary
        AuthTarget.VAULT -> VaultPrimary
        else -> VpnPrimary
    }
    val targetButtonFg = when (target) {
        AuthTarget.APP_LAUNCH, AuthTarget.VAULT -> Color.White
        else -> VpnBackground
    }
    val targetBgEnd = when (target) {
        AuthTarget.APP_LAUNCH -> MusicBackground
        AuthTarget.VAULT -> VaultBackground
        else -> VpnBackground
    }

    val heading = when (target) {
        AuthTarget.APP_LAUNCH -> "SEPTIS SECURITY"
        AuthTarget.VAULT -> "PRIVATE VAULT GATE"
        AuthTarget.VPN_DASHBOARD -> "SEPTIS VPN GATE"
        AuthTarget.ADMIN_PANEL -> "OWNER ADMIN RE-AUTH"
        AuthTarget.SENSITIVE_EXPORT -> "SENSITIVE KEY EXPORT"
    }

    val sequence = when {
        errorText != null -> SheruSequence.ERROR_ALERT
        target == AuthTarget.VAULT -> SheruSequence.VAULT_UNLOCKING
        else -> SheruSequence.CROWN_GLOW
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianBlack, targetBgEnd)))
            .safeDrawingPadding()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (onCancel != null) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("auth_cancel_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close authentication", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = targetLogo),
                    contentDescription = heading,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, targetAccent.copy(alpha = 0.85f), RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = targetAccent
                )
            }

            if (currentStep != AuthStepType.FACE_VERIFY) {
                Spacer(modifier = Modifier.height(10.dp))
                SheruAnimatedMascot(
                    sequence = sequence,
                    size = 148.dp,
                    statusMessage = null
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (requiredSteps.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    requiredSteps.forEachIndexed { idx, step ->
                        val done = idx < currentStepIndex
                        val active = idx == currentStepIndex
                        val label = when (step) {
                            AuthStepType.FACE_VERIFY -> "${idx + 1}. Face"
                            AuthStepType.FINGERPRINT_VERIFY -> "${idx + 1}. Finger"
                            AuthStepType.PIN_VERIFY -> "${idx + 1}. PIN"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (done || active) targetAccent else Color.White.copy(alpha = 0.2f),
                                    RoundedCornerShape(10.dp)
                                ),
                            color = when {
                                done -> targetAccent.copy(alpha = 0.22f)
                                active -> targetButtonBg.copy(alpha = 0.28f)
                                else -> Color.Transparent
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (done) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = targetAccent, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (done || active) Color.White else Color.White.copy(alpha = 0.55f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, targetAccent.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val stepTitle = when (currentStep) {
                        AuthStepType.FACE_VERIFY -> if (enrollWithCameraActive) "Enroll Owner Face" else "Live Face Verification"
                        AuthStepType.FINGERPRINT_VERIFY -> "Fingerprint Verification Required"
                        AuthStepType.PIN_VERIFY -> "Enter Security Password / PIN"
                    }
                    val stepIcon = when (currentStep) {
                        AuthStepType.FACE_VERIFY -> Icons.Default.Face
                        AuthStepType.FINGERPRINT_VERIFY -> Icons.Default.Fingerprint
                        AuthStepType.PIN_VERIFY -> Icons.Default.Password
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(stepIcon, contentDescription = null, tint = targetAccent)
                        Text(
                            text = stepTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = targetAccent
                        )
                    }

                    // Live Front Camera + Circular Scanning + ML Kit Face Detection
                    if (currentStep == AuthStepType.FACE_VERIFY && lockoutSec <= 0L) {
                        val scanMode = if (enrollWithCameraActive) FaceScanMode.ENROLL else FaceScanMode.VERIFY
                        FaceScannerComponent(
                            mode = scanMode,
                            encryptedFaceTemplate = encryptedFaceTemplate,
                            accentColor = targetAccent,
                            onVerificationSuccess = { advanceOrFinish() },
                            onEnrollmentCompleted = { newEncrypted ->
                                onSaveFaceTemplate(newEncrypted)
                                enrollWithCameraActive = false
                                errorText = null
                                hardwareNotice = "Face enrolled cleanly. Starting verification..."
                            },
                            onVerificationFailed = { reason ->
                                errorText = reason
                            }
                        )

                        if (encryptedFaceTemplate.isBlank() && !enrollWithCameraActive) {
                            OutlinedButton(
                                onClick = {
                                    if (onVerifyPinOnly(pinInput)) {
                                        errorText = null
                                        pinInput = ""
                                        enrollWithCameraActive = true
                                    } else {
                                        errorText = "Enter valid Owner PIN above/below first to authorize Face Enrollment."
                                        showPinFallback = true
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_enroll_face_button")
                            ) {
                                Icon(Icons.Default.CameraFront, contentDescription = null, tint = targetAccent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Authorize PIN & Enroll Face Now", color = targetAccent)
                            }
                        }
                    }

                    if (lockoutSec > 0 || !hardwareNotice.isNullOrBlank()) {
                        Text(
                            text = if (lockoutSec > 0) "Too many failed attempts. Retry in ${lockoutSec}s"
                            else hardwareNotice!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (lockoutSec > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (currentStep == AuthStepType.FINGERPRINT_VERIFY) {
                        Button(
                            onClick = { triggerFingerprintPrompt() },
                            enabled = lockoutSec <= 0 && biometricEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = targetButtonBg, contentColor = targetButtonFg),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auth_biometric_button")
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verify Fingerprint", fontWeight = FontWeight.Bold)
                        }
                    } else if (currentStep == AuthStepType.FACE_VERIFY && hwReport.faceReady && biometricEnabled && activity != null) {
                        OutlinedButton(
                            onClick = {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    title = "System Face Biometric",
                                    subtitle = "Verify using device OS face unlock",
                                    modality = BiometricModality.FACE,
                                    allowDeviceCredential = false,
                                    onSuccess = { advanceOrFinish() },
                                    onFallbackPin = { showPinFallback = true },
                                    onError = { errorText = it }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Use OS Face Biometric Instead", color = targetAccent)
                        }
                    }

                    if (showPinFallback || currentStep == AuthStepType.PIN_VERIFY) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it; errorText = null },
                            label = {
                                Text(
                                    if (currentStep == AuthStepType.PIN_VERIFY) "Owner Security PIN / Password"
                                    else "Owner PIN (Unlock or Authorize Enrollment)"
                                )
                            },
                            singleLine = true,
                            enabled = lockoutSec <= 0,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (onVerifyPinOnly(pinInput)) {
                                        advanceOrFinish()
                                    } else {
                                        pinInput = ""
                                        lockoutSec = remainingLockoutSeconds()
                                        errorText = if (lockoutSec > 0) "Locked for ${lockoutSec}s" else "Invalid Owner PIN"
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_pin_input")
                        )

                        Button(
                            onClick = {
                                if (onVerifyPinOnly(pinInput)) {
                                    advanceOrFinish()
                                } else {
                                    pinInput = ""
                                    lockoutSec = remainingLockoutSeconds()
                                    errorText = if (lockoutSec > 0) "Locked for ${lockoutSec}s" else "Invalid Owner PIN"
                                }
                            },
                            enabled = lockoutSec <= 0 && pinInput.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = targetButtonBg, contentColor = targetButtonFg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_unlock_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (currentStepIndex + 1 < requiredSteps.size) "Verify & Next Step" else "Verify & Unlock",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showPinFallback = true },
                            enabled = lockoutSec <= 0,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Use Configured Fallback PIN", color = RoyalGold)
                        }
                    }

                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
