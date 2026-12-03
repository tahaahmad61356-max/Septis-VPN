package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SecretTriggerMode
import androidx.compose.material3.OutlinedButton
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricCapability
import com.example.security.FaceScanMode
import com.example.security.FaceScannerComponent
import com.example.ui.components.SheruAnimatedMascot
import com.example.ui.components.SheruSequence
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepRoyalNavy
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VaultGlow
import com.example.ui.theme.VaultPrimary
import com.example.ui.theme.VaultSecondary

@Composable
fun SheruSplashScreen(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianBlack, DeepRoyalNavy, MidnightNavy))
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            SheruAnimatedMascot(
                sequence = SheruSequence.LOADING,
                size = 210.dp,
                progress = progress,
                statusMessage = "SHERU IS PREPARING SEPTIS",
                showBrandingLabel = true
            )
        }
    }
}

@Composable
fun OwnerOnboardingScreen(
    onCompleteSetup: (
        pin: String,
        biometricEnabled: Boolean,
        requireLaunchFaceAuth: Boolean,
        encryptedFaceTemplate: String,
        vaultTriggerMode: SecretTriggerMode,
        vaultTapCount: Int,
        vaultSecretCode: String,
        vpnTriggerMode: SecretTriggerMode,
        vpnTapCount: Int,
        vpnSecretCode: String
    ) -> Unit
) {
    val context = LocalContext.current
    val bioCap = remember { BiometricAuthHelper.checkCapability(context) }
    val hwReport = remember { BiometricAuthHelper.inspectHardwareReport(context) }

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var biometricEnabled by remember { mutableStateOf(bioCap != BiometricCapability.UNAVAILABLE) }
    var requireLaunchFaceAuth by remember { mutableStateOf(true) }
    var showOnboardingFaceScanner by remember { mutableStateOf(false) }
    var enrolledFaceTemplate by remember { mutableStateOf("") }

    var vaultTriggerMode by remember { mutableStateOf(SecretTriggerMode.HEADER_TAP_SEQUENCE) }
    val vaultTapCount by remember { mutableIntStateOf(5) }
    var vaultSecretCode by remember { mutableStateOf("#7378") }

    var vpnTriggerMode by remember { mutableStateOf(SecretTriggerMode.HEADER_TAP_SEQUENCE) }
    val vpnTapCount by remember { mutableIntStateOf(5) }
    var vpnSecretCode by remember { mutableStateOf("#8489") }

    var errorMsg by remember { mutableStateOf<String?>(null) }

    val cyberCardShape = CutCornerShape(14.dp)
    val cyberBgDark = Color(0xFF02091B)
    val cyberCardBg = Color(0xFF051332).copy(alpha = 0.88f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF01040D),
                        cyberBgDark,
                        Color(0xFF010510)
                    )
                )
            )
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Banner from SHERU Kingdom Artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(941f / 578f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hero_sheru_kingdom_banner),
                    contentDescription = "SEPTIS Powered by Sheru",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to cyberBgDark
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(VaultPrimary, VaultGlow)))
                            .shadow(10.dp, RoundedCornerShape(8.dp), ambientColor = VaultGlow, spotColor = VaultGlow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Secure Your Kingdom",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Set up your private access to SEPTIS",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 2-Step Indicator: (1) Security ---- (2) Secret Gesture
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(0.75f)
                ) {
                    StepPill(number = "1", label = "Security", active = pin.length >= 4 && pin == confirmPin || pin.isEmpty())
                    HorizontalDivider(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        thickness = 1.5.dp,
                        color = VaultGlow.copy(alpha = 0.55f)
                    )
                    StepPill(number = "2", label = "Secret Gesture", active = pin.length >= 4 && pin == confirmPin)
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Card 1: Owner Master PIN / Password
                Surface(
                    shape = cyberCardShape,
                    color = cyberCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.4.dp,
                            brush = Brush.linearGradient(listOf(VaultGlow, VaultPrimary, VaultSecondary)),
                            shape = cyberCardShape
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = VaultGlow, modifier = Modifier.size(28.dp))
                            Column {
                                Text(
                                    text = "1. Owner Master PIN / Password",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = "Protect app launch, Private Vault, and SEPTIS VPN.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it; errorMsg = null },
                            label = { Text("Create PIN / Password (min 4 chars)") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = VaultGlow) },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            trailingIcon = {
                                IconButton(onClick = { showPin = !showPin }) {
                                    Icon(
                                        if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle PIN visibility",
                                        tint = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VaultGlow,
                                unfocusedBorderColor = VaultPrimary.copy(alpha = 0.6f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = VaultGlow,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.65f)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_pin_input")
                        )

                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { confirmPin = it; errorMsg = null },
                            label = { Text("Confirm PIN / Password") },
                            leadingIcon = { Icon(Icons.Default.Security, contentDescription = null, tint = VaultSecondary) },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VaultGlow,
                                unfocusedBorderColor = VaultPrimary.copy(alpha = 0.6f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = VaultGlow,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.65f)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_confirm_pin_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Face, contentDescription = null, tint = VaultGlow, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("App Launch Face Lock", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Text(
                                        hwReport.statusDetail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                }
                            }
                            Switch(checked = requireLaunchFaceAuth, onCheckedChange = { requireLaunchFaceAuth = it })
                        }

                        if (bioCap != BiometricCapability.UNAVAILABLE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                                    Text("Biometric Prompts (Face + Fingerprint)", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                                Switch(checked = biometricEnabled, onCheckedChange = { biometricEnabled = it })
                            }
                        }

                        if (requireLaunchFaceAuth) {
                            OutlinedButton(
                                onClick = { showOnboardingFaceScanner = !showOnboardingFaceScanner },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Face, contentDescription = null, tint = if (enrolledFaceTemplate.isNotBlank()) RoyalGold else CyberCyan)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (enrolledFaceTemplate.isNotBlank()) {
                                        "Face Enrolled (Tap to Re-enroll)"
                                    } else if (showOnboardingFaceScanner) {
                                        "Hide Front Camera Scanner"
                                    } else {
                                        "Enroll Face via Front Camera"
                                    },
                                    color = Color.White
                                )
                            }
                            if (showOnboardingFaceScanner) {
                                FaceScannerComponent(
                                    mode = FaceScanMode.ENROLL,
                                    encryptedFaceTemplate = enrolledFaceTemplate,
                                    accentColor = CyberCyan,
                                    onVerificationSuccess = {},
                                    onEnrollmentCompleted = { template ->
                                        enrolledFaceTemplate = template
                                        showOnboardingFaceScanner = false
                                    },
                                    onVerificationFailed = { msg -> errorMsg = msg }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Card 2: Secret Entry Sequence (3-Tile Neon Grid + Layer 3 VPN Trigger)
                Surface(
                    shape = cyberCardShape,
                    color = cyberCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.4.dp,
                            brush = Brush.linearGradient(listOf(VaultGlow, VaultPrimary, VaultSecondary)),
                            shape = cyberCardShape
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = VaultGlow, modifier = Modifier.size(28.dp))
                            Column {
                                Text(
                                    text = "2. Secret Entry Sequence",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = "Music Settings unlocks Private Vault; Vault Security unlocks VPN.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }

                        Text("Hidden Vault Trigger (in Music Player)", style = MaterialTheme.typography.labelMedium, color = VaultGlow)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SecretOptionTile(
                                title = "Tap Diagnostics\n${vaultTapCount}x rapidly",
                                icon = Icons.Default.TouchApp,
                                iconTint = RoyalGold,
                                selected = vaultTriggerMode == SecretTriggerMode.HEADER_TAP_SEQUENCE,
                                onClick = { vaultTriggerMode = SecretTriggerMode.HEADER_TAP_SEQUENCE },
                                modifier = Modifier.weight(1f)
                            )
                            SecretOptionTile(
                                title = "Enter code in\nMusic Search",
                                icon = Icons.Default.Search,
                                iconTint = VaultGlow,
                                selected = vaultTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE,
                                onClick = { vaultTriggerMode = SecretTriggerMode.SEARCH_SECRET_CODE },
                                modifier = Modifier.weight(1f)
                            )
                            SecretOptionTile(
                                title = "Long-press\nCrest / Audio (2s)",
                                drawableRes = R.drawable.sheru_crest_icon_1796283532359,
                                selected = vaultTriggerMode == SecretTriggerMode.LONG_PRESS_CREST,
                                onClick = { vaultTriggerMode = SecretTriggerMode.LONG_PRESS_CREST },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (vaultTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                            OutlinedTextField(
                                value = vaultSecretCode,
                                onValueChange = { vaultSecretCode = it },
                                label = { Text("Vault Secret Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        HorizontalDivider(color = VaultPrimary.copy(alpha = 0.35f))

                        Text("Independent Hidden VPN Trigger (in Vault Security)", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SecretOptionTile(
                                title = "Tap Integrity\nAudit ${vpnTapCount}x",
                                icon = Icons.Default.TouchApp,
                                iconTint = CyberCyan,
                                selected = vpnTriggerMode == SecretTriggerMode.HEADER_TAP_SEQUENCE,
                                onClick = { vpnTriggerMode = SecretTriggerMode.HEADER_TAP_SEQUENCE },
                                modifier = Modifier.weight(1f)
                            )
                            SecretOptionTile(
                                title = "Enter code in\nVault Search",
                                icon = Icons.Default.Search,
                                iconTint = VaultGlow,
                                selected = vpnTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE,
                                onClick = { vpnTriggerMode = SecretTriggerMode.SEARCH_SECRET_CODE },
                                modifier = Modifier.weight(1f)
                            )
                            SecretOptionTile(
                                title = "Long-press\nAudit (2 sec)",
                                icon = Icons.Default.Security,
                                iconTint = RoyalGold,
                                selected = vpnTriggerMode == SecretTriggerMode.LONG_PRESS_CREST,
                                onClick = { vpnTriggerMode = SecretTriggerMode.LONG_PRESS_CREST },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (vpnTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                            OutlinedTextField(
                                value = vpnSecretCode,
                                onValueChange = { vpnSecretCode = it },
                                label = { Text("VPN Secret Code (must differ from Vault code)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Glowing Cyber CTA Button matching reference
                Button(
                    onClick = {
                        when {
                            pin.length < 4 -> errorMsg = "Please enter at least 4 characters for your Owner PIN."
                            pin != confirmPin -> errorMsg = "PIN confirmation does not match."
                            else -> onCompleteSetup(
                                pin,
                                biometricEnabled,
                                requireLaunchFaceAuth,
                                enrolledFaceTemplate,
                                vaultTriggerMode,
                                vaultTapCount,
                                vaultSecretCode,
                                vpnTriggerMode,
                                vpnTapCount,
                                vpnSecretCode
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultPrimary,
                        contentColor = Color.White
                    ),
                    shape = CutCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(16.dp, CutCornerShape(16.dp), ambientColor = VaultGlow, spotColor = VaultGlow)
                        .border(1.5.dp, Brush.horizontalGradient(listOf(VaultGlow, CyberCyan, VaultGlow)), CutCornerShape(16.dp))
                        .testTag("complete_onboarding_button")
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Finish Setup & Open Music Player", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "SEPTIS  •  Your Privacy, Our Priority",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CinzelFontFamily,
                        letterSpacing = 1.sp
                    ),
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
private fun StepPill(
    number: String,
    label: String,
    active: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (active) VaultPrimary else Color(0xFF0A1D42))
                .border(1.5.dp, if (active) VaultGlow else VaultPrimary.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, color = if (active) Color.White else Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SecretOptionTile(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = VaultGlow,
    drawableRes: Int? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF0A275E) else Color(0xFF04112B),
        modifier = modifier
            .height(106.dp)
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) VaultGlow else VaultPrimary.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            Icon(
                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (selected) "Selected" else "Not selected",
                tint = if (selected) VaultGlow else Color.White.copy(alpha = 0.4f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
            )
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (drawableRes != null) {
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = null,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .border(1.dp, RoyalGold, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else if (icon != null) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(28.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 14.sp
                )
            }
        }
    }
}
