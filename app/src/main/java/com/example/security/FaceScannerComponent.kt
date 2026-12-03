package com.example.security

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSecured
import com.example.ui.theme.ObsidianBlack
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.delay
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

enum class FaceScanMode {
    VERIFY,
    ENROLL
}

@Composable
fun FaceScannerComponent(
    mode: FaceScanMode,
    encryptedFaceTemplate: String,
    accentColor: Color,
    onVerificationSuccess: () -> Unit,
    onEnrollmentCompleted: (String) -> Unit,
    onVerificationFailed: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentMode by rememberUpdatedState(mode)
    val currentTemplate by rememberUpdatedState(encryptedFaceTemplate)
    val onSuccessCb by rememberUpdatedState(onVerificationSuccess)
    val onEnrollCb by rememberUpdatedState(onEnrollmentCompleted)
    val onFailCb by rememberUpdatedState(onVerificationFailed)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var scanProgress by remember(mode) { mutableFloatStateOf(0f) }
    var statusMessage by remember(mode) {
        mutableStateOf(
            if (mode == FaceScanMode.ENROLL) {
                "Center your face inside the circular frame to enroll"
            } else if (encryptedFaceTemplate.isBlank()) {
                "No enrolled face template found on this device"
            } else {
                "Position your face inside the frame"
            }
        )
    }
    var verifiedSuccess by remember(mode) { mutableStateOf(false) }
    var errorState by remember(mode) { mutableStateOf<String?>(null) }
    var resetCounter by remember { mutableStateOf(0) }

    val animatedProgress by animateFloatAsState(
        targetValue = if (verifiedSuccess) 1f else scanProgress,
        animationSpec = tween(durationMillis = 220),
        label = "faceProgress"
    )

    val scanLineTransition = rememberInfiniteTransition(label = "faceScanLine")
    val scanLineFraction by scanLineTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanLineY"
    )

    val enrolledFeatures = remember(encryptedFaceTemplate) {
        FaceProfileManager.decryptDescriptor(encryptedFaceTemplate)
    }

    LaunchedEffect(verifiedSuccess, mode) {
        if (verifiedSuccess && mode == FaceScanMode.VERIFY) {
            delay(700L)
            onSuccessCb()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasCameraPermission) {
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.85f))
                    .border(2.5.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        Icons.Default.CameraFront,
                        contentDescription = "Camera permission needed",
                        tint = accentColor,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Front camera access is required for live face verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = ObsidianBlack),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("face_grant_camera_button")
            ) {
                Icon(Icons.Default.CameraFront, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Allow Front Camera", fontWeight = FontWeight.Bold)
            }
            return@Column
        }

        if (currentMode == FaceScanMode.VERIFY && enrolledFeatures == null) {
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.85f))
                    .border(2.5.dp, accentColor.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = "Face profile not enrolled",
                        tint = accentColor,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Face profile not enrolled yet. Verify Owner PIN below to enroll with front camera.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Column
        }

        val collectedSamples = remember(mode, resetCounter) { mutableListOf<List<Float>>() }
        var cameraError by remember(mode, resetCounter) { mutableStateOf<String?>(null) }

        val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
        val faceDetector: FaceDetector = remember {
            val opts = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .enableTracking()
                .build()
            FaceDetection.getClient(opts)
        }

        val previewView = remember {
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }

        var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

        DisposableEffect(lifecycleOwner, hasCameraPermission, mode, resetCounter) {
            var disposed = false
            val providerFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)

            providerFuture.addListener(
                {
                    if (disposed) return@addListener
                    runCatching {
                        val cameraProvider = providerFuture.get()
                        boundProvider = cameraProvider

                        val selector = when {
                            cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                                cameraError = "Front camera unavailable; using fallback camera."
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            else -> throw IllegalStateException("No camera hardware found on this device.")
                        }

                        val preview = Preview.Builder().build().apply {
                            setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        var isProcessingFrame = false
                        var finished = false

                        analysis.setAnalyzer(cameraExecutor) { imageProxy: ImageProxy ->
                            if (finished || isProcessingFrame || disposed) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            val mediaImage = imageProxy.image
                            if (mediaImage == null) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            isProcessingFrame = true
                            val inputImage = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            faceDetector.process(inputImage)
                                .addOnSuccessListener(mainExecutor) { faces ->
                                    if (finished || disposed) return@addOnSuccessListener
                                    if (faces.isEmpty()) {
                                        if (collectedSamples.isNotEmpty()) {
                                            collectedSamples.clear()
                                        }
                                        scanProgress = 0.08f
                                        statusMessage = "Looking for your face in the circle..."
                                        return@addOnSuccessListener
                                    }

                                    val primaryFace = faces.maxByOrNull {
                                        it.boundingBox.width() * it.boundingBox.height()
                                    }!!
                                    val sample = FaceProfileManager.extractSample(primaryFace)
                                    if (sample == null) {
                                        scanProgress = 0.25f
                                        statusMessage = "Hold steady — full face landmarks needed"
                                        return@addOnSuccessListener
                                    }
                                    if (!FaceProfileManager.isFrontalAndOpen(sample)) {
                                        scanProgress = 0.35f
                                        statusMessage = "Look directly at the camera with eyes open"
                                        return@addOnSuccessListener
                                    }

                                    collectedSamples.add(sample.features)
                                    val count = collectedSamples.size
                                    val targetCount = FaceProfileManager.REQUIRED_SCAN_FRAMES
                                    scanProgress = (0.35f + (count.toFloat() / targetCount) * 0.55f)
                                        .coerceIn(0.35f, 0.90f)
                                    statusMessage = "Scanning facial features ($count/$targetCount)..."

                                    if (count >= targetCount) {
                                        val samplesSnapshot = collectedSamples.toList()
                                        if (!FaceProfileManager.hasNaturalMicroVariation(samplesSnapshot)) {
                                            collectedSamples.clear()
                                            scanProgress = 0.15f
                                            statusMessage = "Liveness check: blink or move slightly"
                                            return@addOnSuccessListener
                                        }

                                        if (currentMode == FaceScanMode.ENROLL) {
                                            finished = true
                                            val averaged = FaceProfileManager.averageDescriptors(samplesSnapshot)
                                            val encrypted = FaceProfileManager.encryptDescriptor(averaged)
                                            scanProgress = 1f
                                            verifiedSuccess = true
                                            statusMessage = "Face profile encrypted & enrolled"
                                            onEnrollCb(encrypted)
                                        } else {
                                            val stored = FaceProfileManager.decryptDescriptor(currentTemplate)
                                            val eval = FaceProfileManager.evaluateAgainstEnrolled(stored, samplesSnapshot)
                                            when (eval.status) {
                                                FaceMatchStatus.MATCHED -> {
                                                    finished = true
                                                    scanProgress = 1f
                                                    verifiedSuccess = true
                                                    statusMessage = eval.reason
                                                }
                                                FaceMatchStatus.MISMATCH -> {
                                                    collectedSamples.clear()
                                                    scanProgress = 0.12f
                                                    errorState = eval.reason
                                                    statusMessage = "Face verification did not match"
                                                    onFailCb(eval.reason)
                                                }
                                                FaceMatchStatus.NOT_ENROLLED -> {
                                                    finished = true
                                                    scanProgress = 0f
                                                    errorState = eval.reason
                                                    onFailCb(eval.reason)
                                                }
                                            }
                                        }
                                    }
                                }
                                .addOnFailureListener(mainExecutor) { ex ->
                                    Log.w("FaceScanner", "ML Kit detection error", ex)
                                    statusMessage = "Face analyzer error: retrying..."
                                }
                                .addOnCompleteListener {
                                    isProcessingFrame = false
                                    imageProxy.close()
                                }
                        }

                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            analysis
                        )
                    }.onFailure { ex ->
                        cameraError = ex.message ?: "Unable to start front camera"
                        errorState = cameraError
                    }
                },
                mainExecutor
            )

            onDispose {
                disposed = true
                runCatching { boundProvider?.unbindAll() }
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                runCatching { boundProvider?.unbindAll() }
                runCatching { faceDetector.close() }
                runCatching { cameraExecutor.shutdown() }
            }
        }

        // Circular camera scanning frame + progress arc + moving scan line + success checkmark
        Box(
            modifier = Modifier
                .size(224.dp)
                .testTag("face_scanner_frame"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(204.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack)
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Moving scanning laser line while active
                if (!verifiedSuccess && cameraError == null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = size.height * scanLineFraction
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    accentColor.copy(alpha = 0.95f),
                                    Color.White,
                                    accentColor.copy(alpha = 0.95f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                }

                // Success overlay ONLY after genuine verification/enrollment
                if (verifiedSuccess) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(EmeraldSecured.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Face verified successfully",
                            tint = EmeraldSecured,
                            modifier = Modifier
                                .size(78.dp)
                                .testTag("face_verified_checkmark")
                        )
                    }
                }
            }

            // Outer circular progress ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 6.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeW)
                )
                drawArc(
                    color = if (verifiedSuccess) EmeraldSecured else accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
        }

        Text(
            text = cameraError ?: statusMessage,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = when {
                verifiedSuccess -> EmeraldSecured
                cameraError != null -> CrimsonAlert
                else -> Color.White
            },
            textAlign = TextAlign.Center
        )

        if (errorState != null && !verifiedSuccess) {
            OutlinedButton(
                onClick = {
                    errorState = null
                    scanProgress = 0f
                    resetCounter++
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry Face Scan")
            }
        }
    }
}
