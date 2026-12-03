package com.example.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.VaultAlbumEntity
import com.example.data.local.VaultDao
import com.example.data.local.VaultItemEntity
import com.example.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class VaultImportResult(
    val importedItems: List<VaultItemEntity>,
    val verifiedEncryptedUris: List<Uri>,
    val failedCount: Int
)

data class VaultStorageBreakdown(
    val totalEncryptedBytes: Long,
    val photoCount: Int,
    val videoCount: Int,
    val documentCount: Int,
    val photoBytes: Long,
    val videoBytes: Long,
    val documentBytes: Long
)

data class VaultDocumentPreview(
    val title: String,
    val mimeType: String,
    val decryptedSizeBytes: Long,
    val sha256Short: String,
    val textSnippet: String?,
    val isTextReadable: Boolean
)

class VaultMediaManager(
    private val context: Context,
    private val vaultDao: VaultDao
) {
    private val vaultMediaDir = File(context.filesDir, "vault_media").apply { mkdirs() }
    private val vaultThumbDir = File(context.filesDir, "vault_thumbs").apply { mkdirs() }
    private val tempPlaybackDir = File(context.cacheDir, "vault_tmp").apply { mkdirs() }

    val albumsFlow: Flow<List<VaultAlbumEntity>> = vaultDao.observeAlbums()
    val itemsFlow: Flow<List<VaultItemEntity>> = vaultDao.observeAllItems()

    suspend fun ensureDefaultAlbum(): Long = withContext(Dispatchers.IO) {
        val items = vaultDao.getAllItemsOnce()
        if (items.isEmpty()) {
            return@withContext vaultDao.insertAlbum(VaultAlbumEntity(id = 1L, name = "Private Gallery"))
        }
        1L
    }

    suspend fun importMediaUris(uris: List<Uri>, albumId: Long): VaultImportResult = withContext(Dispatchers.IO) {
        val imported = mutableListOf<VaultItemEntity>()
        val verifiedSourceUris = mutableListOf<Uri>()
        var failures = 0

        uris.forEach { uri ->
            runCatching {
                val resolvedName = resolveFileName(uri)
                val mime = context.contentResolver.getType(uri)
                    ?: inferMimeFromName(resolvedName)
                    ?: "application/octet-stream"
                val isVideo = mime.startsWith("video/")
                val isImage = mime.startsWith("image/")
                val mediaType = when {
                    isVideo -> "VIDEO"
                    isImage -> "PHOTO"
                    else -> "DOCUMENT"
                }

                val fileName = resolvedName ?: when (mediaType) {
                    "VIDEO" -> "Private_Video"
                    "PHOTO" -> "Private_Photo"
                    else -> "Private_Document"
                }

                val uuid = UUID.randomUUID().toString()
                val encFile = File(vaultMediaDir, "$uuid.enc")
                val thumbFile = File(vaultThumbDir, "$uuid.thumb.enc")

                var sizeBytes = 0L
                context.contentResolver.openInputStream(uri)?.use { input ->
                    encFile.outputStream().buffered().use { out ->
                        CryptoManager.encryptStream(input, out)
                    }
                    sizeBytes = encFile.length()
                } ?: throw IllegalStateException("Cannot read selected file")

                require(encFile.exists() && encFile.length() > 16) {
                    "Encrypted file verification failed"
                }

                var durationMs = 0L
                val thumbBytes = when (mediaType) {
                    "VIDEO" -> {
                        val retriever = MediaMetadataRetriever()
                        var frameBmp: Bitmap? = null
                        runCatching {
                            retriever.setDataSource(context, uri)
                            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            frameBmp = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        }
                        runCatching { retriever.release() }
                        frameBmp?.let { compressThumbnail(it) }
                    }
                    "PHOTO" -> {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            decodeSampledThumbnail(stream)
                        }
                    }
                    else -> null
                }

                if (thumbBytes != null) {
                    thumbFile.outputStream().buffered().use { out ->
                        CryptoManager.encryptStream(ByteArrayInputStream(thumbBytes), out)
                    }
                }

                val entity = VaultItemEntity(
                    albumId = albumId,
                    title = fileName,
                    mediaType = mediaType,
                    mimeType = mime,
                    encryptedPath = encFile.absolutePath,
                    thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else "",
                    originalSizeBytes = sizeBytes,
                    durationMs = durationMs
                )
                val insertedId = vaultDao.insertItem(entity)
                imported.add(entity.copy(id = insertedId))
                if (isImage || isVideo) {
                    verifiedSourceUris.add(uri)
                }
            }.onFailure {
                failures++
            }
        }

        VaultImportResult(imported, verifiedSourceUris, failures)
    }

    suspend fun decryptThumbnail(item: VaultItemEntity): Bitmap? = withContext(Dispatchers.IO) {
        val path = item.thumbnailPath.ifBlank { return@withContext null }
        val file = File(path)
        if (!file.exists()) return@withContext null
        runCatching {
            val bytes = CryptoManager.decryptFileToBytes(file)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    suspend fun decryptPhotoBytes(item: VaultItemEntity): ByteArray? = withContext(Dispatchers.IO) {
        val file = File(item.encryptedPath)
        if (!file.exists()) return@withContext null
        runCatching { CryptoManager.decryptFileToBytes(file) }.getOrNull()
    }

    suspend fun decryptDocumentPreview(item: VaultItemEntity): VaultDocumentPreview? = withContext(Dispatchers.IO) {
        val file = File(item.encryptedPath)
        if (!file.exists()) return@withContext null
        runCatching {
            val plain = CryptoManager.decryptFileToBytes(file)
            val digest = MessageDigest.getInstance("SHA-256").digest(plain)
            val shaShort = digest.take(8).joinToString("") { "%02x".format(it) }
            val ext = item.title.substringAfterLast('.', "").lowercase()
            val textLike = item.mimeType.startsWith("text/") ||
                item.mimeType.contains("json") ||
                item.mimeType.contains("xml") ||
                ext in setOf("txt", "md", "csv", "json", "xml", "log", "conf", "ini", "yaml", "yml")
            val snippet = if (textLike) {
                plain.copyOf(minOf(plain.size, 8192)).toString(Charsets.UTF_8)
            } else {
                null
            }
            VaultDocumentPreview(
                title = item.title,
                mimeType = item.mimeType,
                decryptedSizeBytes = plain.size.toLong(),
                sha256Short = shaShort,
                textSnippet = snippet,
                isTextReadable = textLike
            )
        }.getOrNull()
    }

    suspend fun prepareTempVideoFile(item: VaultItemEntity): File? = withContext(Dispatchers.IO) {
        purgeTempDecryptedFiles()
        val encFile = File(item.encryptedPath)
        if (!encFile.exists()) return@withContext null
        val ext = when {
            item.mimeType.contains("webm") -> "webm"
            item.mimeType.contains("3gpp") -> "3gp"
            else -> "mp4"
        }
        val tmp = File(tempPlaybackDir, "play_${UUID.randomUUID()}.$ext")
        runCatching {
            encFile.inputStream().buffered().use { input ->
                tmp.outputStream().buffered().use { output ->
                    CryptoManager.decryptStream(input, output)
                }
            }
            tmp
        }.getOrElse {
            CryptoManager.secureDelete(tmp)
            null
        }
    }

    fun purgeTempDecryptedFiles() {
        tempPlaybackDir.listFiles()?.forEach { file ->
            CryptoManager.secureDelete(file)
        }
    }

    suspend fun exportItemToUri(item: VaultItemEntity, destinationUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val encFile = File(item.encryptedPath)
        if (!encFile.exists()) return@withContext false
        runCatching {
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                encFile.inputStream().buffered().use { input ->
                    CryptoManager.decryptStream(input, out)
                }
            } ?: return@withContext false
            true
        }.getOrDefault(false)
    }

    suspend fun renameItem(item: VaultItemEntity, newTitle: String) = withContext(Dispatchers.IO) {
        if (newTitle.isNotBlank()) {
            vaultDao.updateItem(item.copy(title = newTitle.trim()))
        }
    }

    suspend fun moveItemsToAlbum(items: List<VaultItemEntity>, albumId: Long) = withContext(Dispatchers.IO) {
        items.forEach { item ->
            vaultDao.updateItem(item.copy(albumId = albumId))
        }
    }

    suspend fun deleteItemsSecurely(items: List<VaultItemEntity>) = withContext(Dispatchers.IO) {
        items.forEach { item ->
            CryptoManager.secureDelete(File(item.encryptedPath))
            if (item.thumbnailPath.isNotBlank()) {
                CryptoManager.secureDelete(File(item.thumbnailPath))
            }
        }
        vaultDao.deleteItemsByIds(items.map { it.id })
    }

    suspend fun createAlbum(name: String): Long = withContext(Dispatchers.IO) {
        vaultDao.insertAlbum(VaultAlbumEntity(name = name.trim()))
    }

    suspend fun renameAlbum(albumId: Long, name: String) = withContext(Dispatchers.IO) {
        if (name.isNotBlank()) vaultDao.renameAlbum(albumId, name.trim())
    }

    suspend fun deleteAlbum(albumId: Long) = withContext(Dispatchers.IO) {
        vaultDao.deleteAlbum(albumId)
    }

    fun computeVaultStorageBytes(): Long {
        val media = vaultMediaDir.listFiles()?.sumOf { it.length() } ?: 0L
        val thumbs = vaultThumbDir.listFiles()?.sumOf { it.length() } ?: 0L
        return media + thumbs
    }

    fun computeStorageBreakdown(items: List<VaultItemEntity>): VaultStorageBreakdown {
        val photos = items.filter { it.mediaType == "PHOTO" }
        val videos = items.filter { it.mediaType == "VIDEO" }
        val docs = items.filter { it.mediaType == "DOCUMENT" }
        return VaultStorageBreakdown(
            totalEncryptedBytes = computeVaultStorageBytes(),
            photoCount = photos.size,
            videoCount = videos.size,
            documentCount = docs.size,
            photoBytes = photos.sumOf { it.originalSizeBytes },
            videoBytes = videos.sumOf { it.originalSizeBytes },
            documentBytes = docs.sumOf { it.originalSizeBytes }
        )
    }

    private fun resolveFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    private fun inferMimeFromName(name: String?): String? {
        val ext = name?.substringAfterLast('.', "")?.lowercase() ?: return null
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "pdf" -> "application/pdf"
            "txt", "log", "md", "conf" -> "text/plain"
            "json" -> "application/json"
            "csv" -> "text/csv"
            else -> null
        }
    }

    private fun decodeSampledThumbnail(stream: java.io.InputStream): ByteArray? {
        val raw = stream.readBytes()
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
        var sample = 1
        while (opts.outWidth / sample > 480 || opts.outHeight / sample > 480) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOpts) ?: return null
        return compressThumbnail(bmp)
    }

    private fun compressThumbnail(bitmap: Bitmap): ByteArray {
        val maxDim = 360
        val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return out.toByteArray()
    }
}
