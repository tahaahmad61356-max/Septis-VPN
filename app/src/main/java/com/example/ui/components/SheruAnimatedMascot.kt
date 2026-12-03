package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSecured
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VaultGlow
import com.example.ui.theme.VaultSecondary
import com.example.ui.theme.VpnGlow
import com.example.ui.theme.VpnPrimary
import com.example.ui.theme.VpnSecondary
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

enum class SheruSequence {
    ROYAL_APPEARANCE,
    IDLE_BLINK,
    CROWN_GLOW,
    LOADING,
    VPN_CONNECTING,
    VPN_CONNECTED,
    VAULT_UNLOCKING,
    ERROR_ALERT
}

@Composable
fun SheruAnimatedMascot(
    sequence: SheruSequence,
    modifier: Modifier = Modifier,
    size: Dp = 176.dp,
    progress: Float? = null,
    statusMessage: String? = null,
    showBrandingLabel: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLifecycleActive by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isLifecycleActive = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isLifecycleActive
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    var appeared by remember { mutableStateOf(sequence != SheruSequence.ROYAL_APPEARANCE) }
    LaunchedEffect(sequence) {
        if (sequence == SheruSequence.ROYAL_APPEARANCE) {
            appeared = false
            delay(80L)
            appeared = true
        } else {
            appeared = true
        }
    }

    val revealScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "sheruRevealScale"
    )
    val revealAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "sheruRevealAlpha"
    )

    // Natural periodic eye blink (Animation 2) without facial distortion
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(isLifecycleActive, reducedMotion) {
        if (!isLifecycleActive || reducedMotion) return@LaunchedEffect
        while (true) {
            delay(3200L)
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "sheruMotion")
    val shouldAnimate = isLifecycleActive && !reducedMotion

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (shouldAnimate) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = if (shouldAnimate) 1.3f else 0.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crownShimmer"
    )

    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 0.99f,
        targetValue = if (shouldAnimate) 1.02f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val ringPrimaryColor = when (sequence) {
        SheruSequence.VPN_CONNECTED -> VpnGlow
        SheruSequence.VPN_CONNECTING -> VpnSecondary
        SheruSequence.ERROR_ALERT -> AmberWarning
        SheruSequence.VAULT_UNLOCKING -> VaultGlow
        else -> RoyalGold
    }

    val ringSecondaryColor = when (sequence) {
        SheruSequence.VPN_CONNECTED -> VpnPrimary
        SheruSequence.VPN_CONNECTING -> CyberCyan
        SheruSequence.ERROR_ALERT -> CrimsonAlert
        SheruSequence.VAULT_UNLOCKING -> VaultSecondary
        else -> CyberCyan
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = revealScale
                    scaleY = revealScale
                    alpha = revealAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            // Outer energy / crown / loading / shield canvas layer
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerRadius = this.size.minDimension / 2f - 6.dp.toPx()

                // Ambient royal or cyber halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringPrimaryColor.copy(alpha = 0.24f),
                            ringSecondaryColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerRadius * 1.05f
                    ),
                    radius = outerRadius * 1.05f,
                    center = center
                )

                // Futuristic shield polygon for VPN states
                if (sequence == SheruSequence.VPN_CONNECTING ||
                    sequence == SheruSequence.VPN_CONNECTED ||
                    sequence == SheruSequence.ERROR_ALERT
                ) {
                    val shieldPath = Path().apply {
                        val sides = 6
                        for (i in 0 until sides) {
                            val angle = Math.toRadians((60.0 * i) - 90.0)
                            val x = center.x + (outerRadius * 0.96f) * cos(angle).toFloat()
                            val y = center.y + (outerRadius * 0.96f) * sin(angle).toFloat()
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    drawPath(
                        path = shieldPath,
                        color = ringPrimaryColor.copy(alpha = 0.55f),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }

                // Rotating energy / loading arc
                val arcTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
                val arcSize = Size(outerRadius * 2f, outerRadius * 2f)
                if (sequence == SheruSequence.LOADING && progress != null) {
                    drawArc(
                        color = ringPrimaryColor.copy(alpha = 0.2f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.5.dp.toPx())
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(RoyalGold, CyberCyan, LuminousGold)),
                        startAngle = -90f,
                        sweepAngle = (progress.coerceIn(0f, 1f) * 360f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else {
                    rotate(orbitAngle, pivot = center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ringPrimaryColor,
                                    ringSecondaryColor,
                                    Color.Transparent
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = if (sequence == SheruSequence.VPN_CONNECTED) 360f else 220f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                // Crown golden sparkle particles (Animation 1 & 3)
                if (sequence == SheruSequence.ROYAL_APPEARANCE ||
                    sequence == SheruSequence.CROWN_GLOW ||
                    sequence == SheruSequence.VAULT_UNLOCKING
                ) {
                    for (i in 0 until 5) {
                        val rad = Math.toRadians((orbitAngle + i * 72f).toDouble())
                        val px = center.x + (outerRadius * 0.88f) * cos(rad).toFloat()
                        val py = center.y + (outerRadius * 0.88f) * sin(rad).toFloat() - 8.dp.toPx()
                        drawCircle(
                            color = LuminousGold.copy(alpha = 0.85f),
                            radius = (2.2f + (i % 2)).dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // SHERU Portrait inside circular royal frame
            Box(
                modifier = Modifier
                    .size(size * 0.80f)
                    .graphicsLayer {
                        scaleX = breatheScale
                        scaleY = breatheScale
                    }
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(RoyalGold, ringSecondaryColor, LuminousGold)),
                        shape = CircleShape
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sheru_mascot_1796283531856),
                    contentDescription = "SHERU Official Royal Mascot",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Subtle golden crown highlight sweep (top 28% of portrait)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sweepX = this.size.width * shimmerPhase
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                LuminousGold.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            start = Offset(sweepX - 40f, 0f),
                            end = Offset(sweepX + 40f, this.size.height * 0.35f)
                        ),
                        size = Size(this.size.width, this.size.height * 0.32f)
                    )

                    // Gentle natural blink overlay positioned subtly over eyes
                    if (isBlinking) {
                        val eyeY = this.size.height * 0.355f
                        val leftEyeX = this.size.width * 0.41f
                        val rightEyeX = this.size.width * 0.59f
                        drawOval(
                            color = Color(0xFFE7ECF4).copy(alpha = 0.72f),
                            topLeft = Offset(leftEyeX - 10.dp.toPx(), eyeY - 3.dp.toPx()),
                            size = Size(20.dp.toPx(), 6.dp.toPx())
                        )
                        drawOval(
                            color = Color(0xFFE7ECF4).copy(alpha = 0.72f),
                            topLeft = Offset(rightEyeX - 10.dp.toPx(), eyeY - 3.dp.toPx()),
                            size = Size(20.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }

            // Secondary Vault logo badge beside SHERU during Vault Unlocking (Animation 6)
            if (sequence == SheruSequence.VAULT_UNLOCKING) {
                Image(
                    painter = painterResource(id = R.drawable.logo_private_vault),
                    contentDescription = "Private Vault Crest",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(size * 0.34f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, VaultGlow, RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
            }
        }

        if (showBrandingLabel) {
            Spacer(modifier = Modifier.height(12.dp))
            AnimatedVisibility(visible = appeared, enter = fadeIn(tween(500))) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "SEPTIS",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = CinzelFontFamily,
                            letterSpacing = 4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LuminousGold
                    )
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.labelLarge,
                color = ringPrimaryColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
