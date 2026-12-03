package com.example.sensors

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

class MotionGestureManager(
    private val context: Context,
    private val onShakeDetected: () -> Unit,
    private val onFlipDetected: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val hasAccelerometer: Boolean get() = accelerometer != null

    private var shakeEnabled = false
    private var shakeThresholdG = 2.4f
    private var flipEnabled = false

    // Shake detection state
    private var lastShakeTime = 0L
    private var shakePeakCount = 0
    private var firstPeakTime = 0L

    // Phone flip detection state (face up -> face down -> face up deliberate sequence)
    private enum class FlipPhase { IDLE, FACE_DOWN }
    private var flipPhase = FlipPhase.IDLE
    private var faceDownTimestamp = 0L
    private var lastFlipTriggerTime = 0L

    fun updateConfig(shakeOn: Boolean, sensitivityG: Float, flipOn: Boolean) {
        val wasListening = shakeEnabled || flipEnabled
        shakeEnabled = shakeOn
        shakeThresholdG = sensitivityG.coerceIn(1.5f, 4.0f)
        flipEnabled = flipOn
        val shouldListen = (shakeEnabled || flipEnabled) && accelerometer != null

        if (shouldListen && !wasListening) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        } else if (!shouldListen && wasListening) {
            sensorManager.unregisterListener(this)
        }
    }

    fun startIfEnabled() {
        if ((shakeEnabled || flipEnabled) && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
        shakePeakCount = 0
        flipPhase = FlipPhase.IDLE
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val now = System.currentTimeMillis()

        if (shakeEnabled) {
            val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat() / SensorManager.GRAVITY_EARTH
            if (gForce > shakeThresholdG) {
                if (now - firstPeakTime > 900L) {
                    firstPeakTime = now
                    shakePeakCount = 1
                } else {
                    shakePeakCount++
                }
                if (shakePeakCount >= 2 && now - lastShakeTime > 2500L) {
                    lastShakeTime = now
                    shakePeakCount = 0
                    onShakeDetected()
                }
            }
        }

        if (flipEnabled) {
            // Deliberate flip: phone placed/turned face down (z < -7.5) then brought face up (z > 7.5) within 0.4s..3.0s
            when (flipPhase) {
                FlipPhase.IDLE -> {
                    if (z < -7.5f && now - lastFlipTriggerTime > 3000L) {
                        flipPhase = FlipPhase.FACE_DOWN
                        faceDownTimestamp = now
                    }
                }
                FlipPhase.FACE_DOWN -> {
                    val elapsed = now - faceDownTimestamp
                    if (elapsed > 3500L) {
                        flipPhase = FlipPhase.IDLE
                    } else if (z > 7.5f && elapsed >= 350L) {
                        flipPhase = FlipPhase.IDLE
                        lastFlipTriggerTime = now
                        onFlipDetected()
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun queryLaunchableApps(context: Context): List<InstalledAppInfo> {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            return runCatching {
                pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
                    .mapNotNull { info ->
                        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                        if (pkg == context.packageName) return@mapNotNull null
                        val label = info.loadLabel(pm).toString()
                        InstalledAppInfo(label = label, packageName = pkg)
                    }
                    .distinctBy { it.packageName }
                    .sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }

        fun launchInstalledApp(context: Context, packageName: String): Boolean {
            if (packageName.isBlank()) return false
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
