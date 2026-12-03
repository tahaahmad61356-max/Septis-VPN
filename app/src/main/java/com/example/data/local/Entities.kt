package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "servers")
data class ServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val country: String,
    val city: String,
    val endpoint: String,
    val publicKey: String,
    val encryptedConfigPayload: String,
    val isEnabled: Boolean = true,
    val isPreferred: Boolean = false,
    val priority: Int = 100,
    val latencyMs: Int = -1,
    val lastConnectedAt: Long = 0L,
    val failureCount: Int = 0,
    val lastHealthStatus: String = "Untested",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "device_profiles")
data class DeviceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val deviceName: String,
    val publicKey: String,
    val encryptedPrivateKey: String,
    val assignedAddress: String,
    val dns: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "connection_logs")
data class ConnectionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val serverId: Long,
    val serverName: String,
    val endpoint: String,
    val connectedAt: Long,
    val disconnectedAt: Long = 0L,
    val durationSec: Long = 0L,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val reconnectCount: Int = 0,
    val disconnectReason: String = "Active"
)

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Int,
    val jitterMs: Int,
    val serverLabel: String,
    val isVpnActive: Boolean
)

@Entity(tableName = "vault_albums")
data class VaultAlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val albumId: Long = 1L,
    val title: String,
    val mediaType: String, // "PHOTO" or "VIDEO"
    val mimeType: String,
    val encryptedPath: String,
    val thumbnailPath: String = "",
    val originalSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_tracks")
data class LocalTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val artist: String,
    val album: String,
    val category: String,
    val uriString: String,
    val durationMs: Long,
    val artworkKey: String,
    val isFavorite: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val isBundled: Boolean = false
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val trackIdsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val level: String, // INFO, WARN, ERROR
    val category: String,
    val message: String // Sanitized: never contains keys or vault filenames
)

@Serializable
data class BackupServerRecord(
    val name: String,
    val country: String,
    val city: String,
    val endpoint: String,
    val publicKey: String,
    val configText: String,
    val isEnabled: Boolean,
    val isPreferred: Boolean,
    val priority: Int
)

@Serializable
data class BackupPayload(
    val formatVersion: Int = 1,
    val exportedAt: Long,
    val appVersion: String = "1.0",
    val includePrivateKeys: Boolean,
    val servers: List<BackupServerRecord>,
    val customDns: String,
    val useCustomDns: Boolean,
    val vpnMtu: Int,
    val persistentKeepalive: Int,
    val ipv6LeakProtection: Boolean,
    val playlists: List<Pair<String, String>>
)
