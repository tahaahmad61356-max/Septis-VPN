package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupRestoreSummary(
    val serversRestored: Int,
    val playlistsRestored: Int,
    val vaultFilesRestored: Int,
    val exportedAt: Long
)

class BackupManager(
    private val context: Context,
    private val db: SeptisDatabase,
    private val settingsStore: SeptisSettingsStore
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    suspend fun createEncryptedBackupBytes(
        passphrase: String,
        includePrivateKeys: Boolean,
        includeVaultMedia: Boolean
    ): ByteArray = withContext(Dispatchers.IO) {
        val settings = settingsStore.settingsFlow.first()
        val servers = db.serverDao().getAllOnce().map { server ->
            val rawConfig = runCatching { CryptoManager.decryptString(server.encryptedConfigPayload) }
                .getOrDefault("")
            val safeConfig = if (includePrivateKeys) {
                rawConfig
            } else {
                rawConfig.lines().joinToString("\n") { line ->
                    if (line.trim().startsWith("PrivateKey", ignoreCase = true)) {
                        "PrivateKey = <REDACTED_ON_EXPORT>"
                    } else line
                }
            }
            BackupServerRecord(
                name = server.name,
                country = server.country,
                city = server.city,
                endpoint = server.endpoint,
                publicKey = server.publicKey,
                configText = safeConfig,
                isEnabled = server.isEnabled,
                isPreferred = server.isPreferred,
                priority = server.priority
            )
        }
        val playlists = db.musicDao().getPlaylistsOnce().map { it.name to it.trackIdsCsv }

        val payload = BackupPayload(
            exportedAt = System.currentTimeMillis(),
            includePrivateKeys = includePrivateKeys,
            servers = servers,
            customDns = settings.customDns,
            useCustomDns = settings.useCustomDns,
            vpnMtu = settings.vpnMtu,
            persistentKeepalive = settings.persistentKeepalive,
            ipv6LeakProtection = settings.ipv6LeakProtection,
            playlists = playlists
        )

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(json.encodeToString(payload).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            if (includeVaultMedia) {
                val vaultItems = db.vaultDao().getAllItemsOnce()
                val vaultMetaJson = json.encodeToString(
                    vaultItems.map {
                        listOf(
                            it.title,
                            it.mediaType,
                            it.mimeType,
                            File(it.encryptedPath).name,
                            it.originalSizeBytes.toString(),
                            it.durationMs.toString()
                        )
                    }
                )
                zos.putNextEntry(ZipEntry("vault_index.json"))
                zos.write(vaultMetaJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                vaultItems.forEach { item ->
                    val encFile = File(item.encryptedPath)
                    if (encFile.exists()) {
                        val plainMedia = CryptoManager.decryptFileToBytes(encFile)
                        zos.putNextEntry(ZipEntry("vault/${encFile.name}.bin"))
                        zos.write(plainMedia)
                        zos.closeEntry()
                    }
                }
            }
        }
        CryptoManager.encryptWithPassphrase(zipOut.toByteArray(), passphrase)
    }

    suspend fun exportBackupToUri(
        uri: Uri,
        passphrase: String,
        includePrivateKeys: Boolean,
        includeVaultMedia: Boolean
    ) = withContext(Dispatchers.IO) {
        val bytes = createEncryptedBackupBytes(passphrase, includePrivateKeys, includeVaultMedia)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: throw IllegalStateException("Unable to open backup destination")
        settingsStore.setBackupConfig(
            autoBackup = settingsStore.settingsFlow.first().autoBackupEnabled,
            lastTs = System.currentTimeMillis()
        )
    }

    suspend fun saveAutomaticLocalBackup(passphrase: String): File = withContext(Dispatchers.IO) {
        val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
        val target = File(backupDir, "septis_auto_backup_latest.septisbackup")
        val bytes = createEncryptedBackupBytes(
            passphrase = passphrase,
            includePrivateKeys = true,
            includeVaultMedia = false
        )
        target.writeBytes(bytes)
        settingsStore.setBackupConfig(
            autoBackup = true,
            lastTs = System.currentTimeMillis()
        )
        target
    }

    suspend fun restoreBackupFromUri(uri: Uri, passphrase: String): BackupRestoreSummary =
        withContext(Dispatchers.IO) {
            val encryptedBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read backup file")
            val zipBytes = CryptoManager.decryptWithPassphrase(encryptedBytes, passphrase)

            var payload: BackupPayload? = null
            var vaultMeta: List<List<String>> = emptyList()
            val vaultBinaries = mutableMapOf<String, ByteArray>()

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val data = zis.readBytes()
                    when {
                        entry.name == "manifest.json" -> {
                            payload = json.decodeFromString<BackupPayload>(String(data, Charsets.UTF_8))
                        }
                        entry.name == "vault_index.json" -> {
                            vaultMeta = json.decodeFromString(String(data, Charsets.UTF_8))
                        }
                        entry.name.startsWith("vault/") && entry.name.endsWith(".bin") -> {
                            val key = entry.name.removePrefix("vault/").removeSuffix(".bin")
                            vaultBinaries[key] = data
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val parsed = payload ?: throw IllegalStateException("Backup archive missing manifest")
            require(parsed.formatVersion == 1) { "Unsupported backup version ${parsed.formatVersion}" }

            var serversRestored = 0
            parsed.servers.forEach { rec ->
                val enc = CryptoManager.encryptString(rec.configText)
                db.serverDao().insert(
                    ServerEntity(
                        name = rec.name,
                        country = rec.country,
                        city = rec.city,
                        endpoint = rec.endpoint,
                        publicKey = rec.publicKey,
                        encryptedConfigPayload = enc,
                        isEnabled = rec.isEnabled,
                        isPreferred = rec.isPreferred,
                        priority = rec.priority
                    )
                )
                serversRestored++
            }

            var playlistsRestored = 0
            parsed.playlists.forEach { (name, csv) ->
                db.musicDao().insertPlaylist(PlaylistEntity(name = name, trackIdsCsv = csv))
                playlistsRestored++
            }

            val current = settingsStore.settingsFlow.first()
            settingsStore.setVpnPreferences(
                autoConnect = current.autoConnectVpn,
                autoReconnect = current.autoReconnectVpn,
                wifiAlerts = current.wifiSecurityAlerts,
                autoUntrustedWifi = current.autoConnectUntrustedWifi,
                useCustomDns = parsed.useCustomDns,
                customDns = parsed.customDns,
                mtu = parsed.vpnMtu,
                keepalive = parsed.persistentKeepalive,
                ipv4 = current.ipv4Enabled,
                ipv6LeakProtection = parsed.ipv6LeakProtection,
                timeoutSec = current.connectionTimeoutSec
            )

            var vaultRestored = 0
            if (vaultMeta.isNotEmpty()) {
                val vaultDir = File(context.filesDir, "vault_media").apply { mkdirs() }
                val albums = db.vaultDao().observeAlbums().first()
                val targetAlbumId = albums.firstOrNull()?.id ?: db.vaultDao().insertAlbum(VaultAlbumEntity(name = "Restored Vault"))
                vaultMeta.forEach { row ->
                    if (row.size >= 6) {
                        val fileKey = row[3]
                        val plainBytes = vaultBinaries[fileKey]
                        if (plainBytes != null) {
                            val outFile = File(vaultDir, "restored_${System.nanoTime()}.enc")
                            outFile.outputStream().buffered().use { out ->
                                CryptoManager.encryptStream(ByteArrayInputStream(plainBytes), out)
                            }
                            db.vaultDao().insertItem(
                                VaultItemEntity(
                                    albumId = targetAlbumId,
                                    title = row[0],
                                    mediaType = row[1],
                                    mimeType = row[2],
                                    encryptedPath = outFile.absolutePath,
                                    originalSizeBytes = row[4].toLongOrNull() ?: plainBytes.size.toLong(),
                                    durationMs = row[5].toLongOrNull() ?: 0L
                                )
                            )
                            vaultRestored++
                        }
                    }
                }
            }

            BackupRestoreSummary(
                serversRestored = serversRestored,
                playlistsRestored = playlistsRestored,
                vaultFilesRestored = vaultRestored,
                exportedAt = parsed.exportedAt
            )
        }
}
