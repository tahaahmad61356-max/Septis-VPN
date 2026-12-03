package com.example.security

import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class FaceGeometrySample(
    val features: List<Float>,
    val leftEyeOpenProb: Float?,
    val rightEyeOpenProb: Float?,
    val yawDeg: Float,
    val rollDeg: Float
)

enum class FaceMatchStatus {
    MATCHED,
    MISMATCH,
    NOT_ENROLLED
}

data class FaceVerificationEvaluation(
    val status: FaceMatchStatus,
    val similarity: Float,
    val reason: String
)

object FaceProfileManager {
    const val MATCH_THRESHOLD = 0.78f
    const val REQUIRED_SCAN_FRAMES = 5

    fun extractSample(face: Face): FaceGeometrySample? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position ?: return null
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position ?: return null

        val eyeDist = hypot(rightEye.x - leftEye.x, rightEye.y - leftEye.y)
        if (eyeDist < 10f) return null

        val midX = (leftEye.x + rightEye.x) / 2f
        val midY = (leftEye.y + rightEye.y) / 2f
        val mouthMidY = (mouthLeft.y + mouthRight.y) / 2f
        val mouthWidth = hypot(mouthRight.x - mouthLeft.x, mouthRight.y - mouthLeft.y)
        val bw = face.boundingBox.width().toFloat().coerceAtLeast(1f)
        val bh = face.boundingBox.height().toFloat().coerceAtLeast(1f)

        val vector = listOf(
            (nose.x - midX) / eyeDist,
            (nose.y - midY) / eyeDist,
            mouthWidth / eyeDist,
            (mouthMidY - nose.y) / eyeDist,
            hypot(leftEye.x - nose.x, leftEye.y - nose.y) / eyeDist,
            hypot(rightEye.x - nose.x, rightEye.y - nose.y) / eyeDist,
            hypot(leftEye.x - mouthLeft.x, leftEye.y - mouthLeft.y) / eyeDist,
            hypot(rightEye.x - mouthRight.x, rightEye.y - mouthRight.y) / eyeDist,
            eyeDist / bw,
            bw / bh
        )

        return FaceGeometrySample(
            features = vector,
            leftEyeOpenProb = face.leftEyeOpenProbability,
            rightEyeOpenProb = face.rightEyeOpenProbability,
            yawDeg = face.headEulerAngleY,
            rollDeg = face.headEulerAngleZ
        )
    }

    fun isFrontalAndOpen(sample: FaceGeometrySample): Boolean {
        if (abs(sample.yawDeg) > 18f || abs(sample.rollDeg) > 16f) return false
        val leftOpen = sample.leftEyeOpenProb
        val rightOpen = sample.rightEyeOpenProb
        if (leftOpen != null && leftOpen < 0.20f && rightOpen != null && rightOpen < 0.20f) {
            return false
        }
        return true
    }

    fun averageDescriptors(samples: List<List<Float>>): List<Float> {
        if (samples.isEmpty()) return emptyList()
        val dim = samples.first().size
        val sums = FloatArray(dim)
        samples.forEach { vec ->
            if (vec.size == dim) {
                for (i in 0 until dim) sums[i] += vec[i]
            }
        }
        return sums.map { it / samples.size.toFloat() }
    }

    fun hasNaturalMicroVariation(samples: List<List<Float>>): Boolean {
        if (samples.size < 2) return false
        val dim = samples.first().size
        var maxDelta = 0f
        for (i in 1 until samples.size) {
            val prev = samples[i - 1]
            val cur = samples[i]
            if (prev.size != dim || cur.size != dim) continue
            for (d in 0 until dim) {
                val diff = abs(cur[d] - prev[d])
                if (diff > maxDelta) maxDelta = diff
            }
        }
        // Reject completely bit-identical frozen frames while accepting natural camera noise/micro-motion
        return maxDelta > 0.0005f
    }

    fun computeMatchScore(enrolled: List<Float>, live: List<Float>): Float {
        if (enrolled.isEmpty() || enrolled.size != live.size) return 0f
        var sqErrSum = 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in enrolled.indices) {
            val a = enrolled[i].toDouble()
            val b = live[i].toDouble()
            val diff = a - b
            sqErrSum += diff * diff
            dot += a * b
            normA += a * a
            normB += b * b
        }
        val rmsd = sqrt(sqErrSum / enrolled.size.toDouble()).toFloat()
        val denom = sqrt(normA) * sqrt(normB)
        val cosSim = if (denom > 1e-6) (dot / denom).toFloat() else 0f
        val distSim = (1f - (rmsd / 0.38f)).coerceIn(0f, 1f)
        return (distSim * 0.65f + cosSim.coerceIn(0f, 1f) * 0.35f).coerceIn(0f, 1f)
    }

    fun evaluateAgainstEnrolled(
        enrolledFeatures: List<Float>?,
        liveSamples: List<List<Float>>
    ): FaceVerificationEvaluation {
        if (enrolledFeatures.isNullOrEmpty()) {
            return FaceVerificationEvaluation(
                status = FaceMatchStatus.NOT_ENROLLED,
                similarity = 0f,
                reason = "No enrolled face profile found. Authorize with Owner PIN to enroll your face."
            )
        }
        val liveAvg = averageDescriptors(liveSamples)
        val score = computeMatchScore(enrolledFeatures, liveAvg)
        return if (score >= MATCH_THRESHOLD) {
            FaceVerificationEvaluation(
                status = FaceMatchStatus.MATCHED,
                similarity = score,
                reason = "Face geometry verified (${(score * 100).toInt()}% match)"
            )
        } else {
            FaceVerificationEvaluation(
                status = FaceMatchStatus.MISMATCH,
                similarity = score,
                reason = "Face did not match enrolled owner profile (${(score * 100).toInt()}%). Align face directly or use Owner PIN."
            )
        }
    }

    fun encodeDescriptor(features: List<Float>): String {
        return "v1:" + features.joinToString(",") { String.format(Locale.US, "%.5f", it) }
    }

    fun decodeDescriptor(raw: String): List<Float>? {
        if (!raw.startsWith("v1:")) return null
        val body = raw.removePrefix("v1:")
        if (body.isBlank()) return null
        val parsed = body.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (parsed.size == 10) parsed else null
    }

    fun encryptDescriptor(features: List<Float>): String {
        return CryptoManager.encryptString(encodeDescriptor(features))
    }

    fun decryptDescriptor(encryptedTemplate: String): List<Float>? {
        if (encryptedTemplate.isBlank()) return null
        return runCatching {
            val plain = CryptoManager.decryptString(encryptedTemplate)
            decodeDescriptor(plain)
        }.getOrNull()
    }
}
