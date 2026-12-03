package com.example.vpn

import com.example.data.local.SpeedTestDao
import com.example.data.local.SpeedTestEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class SpeedTestPhase {
    IDLE, PING, DOWNLOAD, UPLOAD, COMPLETE, ERROR
}

data class SpeedTestLiveState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val progress: Float = 0f,
    val pingMs: Int = 0,
    val jitterMs: Int = 0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val errorMessage: String? = null
)

class SpeedTestEngine(
    private val speedTestDao: SpeedTestDao
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(SpeedTestLiveState())
    val state: StateFlow<SpeedTestLiveState> = _state.asStateFlow()

    suspend fun runSpeedTest(isVpnActive: Boolean, serverLabel: String) = withContext(Dispatchers.IO) {
        _state.value = SpeedTestLiveState(phase = SpeedTestPhase.PING, progress = 0.05f)

        try {
            // 1. Ping & Jitter (5 probes)
            val pings = mutableListOf<Int>()
            repeat(5) { idx ->
                val t0 = System.nanoTime()
                val req = Request.Builder()
                    .url("https://speed.cloudflare.com/__down?bytes=0")
                    .header("Cache-Control", "no-store")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Test endpoint HTTP ${resp.code}")
                    resp.body?.close()
                }
                val ms = ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
                pings.add(ms)
                _state.update { it.copy(progress = 0.05f + (idx + 1) * 0.04f, pingMs = pings.min()) }
            }
            val avgPing = pings.average().toInt()
            val jitter = if (pings.size > 1) {
                pings.zipWithNext { a, b -> abs(a - b) }.average().toInt()
            } else 0

            // 2. Download test (5 MB payload)
            _state.update { it.copy(phase = SpeedTestPhase.DOWNLOAD, pingMs = avgPing, jitterMs = jitter, progress = 0.25f) }
            val dlBytesTarget = 5_000_000L
            val dlStart = System.nanoTime()
            val dlReq = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=$dlBytesTarget")
                .header("Cache-Control", "no-store")
                .build()
            var totalDownloaded = 0L
            client.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Download test HTTP ${resp.code}")
                val stream = resp.body?.byteStream() ?: throw IllegalStateException("Empty body")
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    totalDownloaded += read
                    val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                    val mbps = (totalDownloaded * 8.0) / (elapsedSec * 1_000_000.0)
                    val frac = (totalDownloaded.toFloat() / dlBytesTarget.toFloat()).coerceIn(0f, 1f)
                    _state.update {
                        it.copy(
                            downloadMbps = mbps,
                            progress = 0.25f + frac * 0.40f
                        )
                    }
                }
            }
            val finalDlSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.01)
            val finalDlMbps = (totalDownloaded * 8.0) / (finalDlSec * 1_000_000.0)

            // 3. Upload test (1.5 MB payload)
            _state.update { it.copy(phase = SpeedTestPhase.UPLOAD, downloadMbps = finalDlMbps, progress = 0.65f) }
            val ulSize = 1_500_000
            val ulStart = System.nanoTime()
            val body = object : RequestBody() {
                override fun contentType() = "application/octet-stream".toMediaType()
                override fun contentLength() = ulSize.toLong()
                override fun writeTo(sink: BufferedSink) {
                    val chunk = ByteArray(16 * 1024) { 0x5A }
                    var sent = 0
                    while (sent < ulSize) {
                        val toWrite = minOf(chunk.size, ulSize - sent)
                        sink.write(chunk, 0, toWrite)
                        sent += toWrite
                        val elapsedSec = ((System.nanoTime() - ulStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                        val mbps = (sent * 8.0) / (elapsedSec * 1_000_000.0)
                        val frac = (sent.toFloat() / ulSize.toFloat()).coerceIn(0f, 1f)
                        _state.update {
                            it.copy(
                                uploadMbps = mbps,
                                progress = 0.65f + frac * 0.35f
                            )
                        }
                    }
                }
            }
            val ulReq = Request.Builder()
                .url("https://speed.cloudflare.com/__up")
                .post(body)
                .build()
            client.newCall(ulReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Upload test HTTP ${resp.code}")
            }
            val finalUlSec = ((System.nanoTime() - ulStart) / 1_000_000_000.0).coerceAtLeast(0.01)
            val finalUlMbps = (ulSize * 8.0) / (finalUlSec * 1_000_000.0)

            speedTestDao.insert(
                SpeedTestEntity(
                    downloadMbps = finalDlMbps,
                    uploadMbps = finalUlMbps,
                    pingMs = avgPing,
                    jitterMs = jitter,
                    serverLabel = serverLabel,
                    isVpnActive = isVpnActive
                )
            )
            _state.update {
                it.copy(
                    phase = SpeedTestPhase.COMPLETE,
                    progress = 1f,
                    downloadMbps = finalDlMbps,
                    uploadMbps = finalUlMbps,
                    pingMs = avgPing,
                    jitterMs = jitter,
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    phase = SpeedTestPhase.ERROR,
                    errorMessage = e.message ?: "Speed test failed (check internet connection)"
                )
            }
        }
    }
}
