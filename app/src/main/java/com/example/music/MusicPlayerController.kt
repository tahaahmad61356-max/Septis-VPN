package com.example.music

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.LocalTrackEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlaylistEntity
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MusicPlaybackState(
    val currentTrack: LocalTrackEntity? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val volumeFraction: Float = 0.7f
)

class MusicPlayerController(
    private val context: Context,
    private val musicDao: MusicDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _playbackState = MutableStateFlow(
        MusicPlaybackState(volumeFraction = readSystemVolumeFraction())
    )
    val playbackState: StateFlow<MusicPlaybackState> = _playbackState.asStateFlow()

    private val _audioPermissionGranted = MutableStateFlow(hasAudioPermission())
    val audioPermissionGranted: StateFlow<Boolean> = _audioPermissionGranted.asStateFlow()

    private val _isScanningLibrary = MutableStateFlow(false)
    val isScanningLibrary: StateFlow<Boolean> = _isScanningLibrary.asStateFlow()

    val tracksFlow: Flow<List<LocalTrackEntity>> = musicDao.observeTracks()
    val playlistsFlow: Flow<List<PlaylistEntity>> = musicDao.observePlaylists()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var syncDebounceJob: Job? = null
    private var currentQueue: List<LocalTrackEntity> = emptyList()
    private var mediaStoreObserver: ContentObserver? = null

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshPermissionState(): Boolean {
        val granted = hasAudioPermission()
        _audioPermissionGranted.value = granted
        return granted
    }

    fun startObservingMediaStore() {
        if (mediaStoreObserver != null) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                scheduleLibrarySync()
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                scheduleLibrarySync()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            mediaStoreObserver = observer
        }
    }

    private fun scheduleLibrarySync() {
        syncDebounceJob?.cancel()
        syncDebounceJob = scope.launch {
            delay(450L)
            syncDeviceMediaStore()
        }
    }

    /**
     * Removes any legacy bundled demo tracks and scans real local audio files
     * from internal storage & mounted SD cards via Android MediaStore.
     */
    suspend fun syncDeviceMediaStore(): Int = withContext(Dispatchers.IO) {
        musicDao.deleteBundledTracks()

        val granted = hasAudioPermission()
        _audioPermissionGranted.value = granted
        if (!granted) {
            return@withContext 0
        }

        _isScanningLibrary.value = true
        try {
            val existingByUri = musicDao.getTracksOnce().associateBy { it.uriString }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.IS_MUSIC,
                MediaStore.Audio.Media.SIZE
            )

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

            val discovered = mutableListOf<LocalTrackEntity>()
            val discoveredUris = mutableListOf<String>()

            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val durationMs = cursor.getLong(durationCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    if (sizeBytes <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()

                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: cursor.getString(nameCol)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                        ?: "Unknown Track"

                    val rawArtist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "Unknown Artist"

                    val rawAlbum = cursor.getString(albumCol)
                        ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "Device Music"

                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = if (albumId > 0L) {
                        "content://media/external/audio/albumart/$albumId"
                    } else {
                        ""
                    }

                    val previous = existingByUri[contentUri]
                    val entity = LocalTrackEntity(
                        id = previous?.id ?: 0L,
                        title = rawTitle,
                        artist = rawArtist,
                        album = rawAlbum,
                        category = "Device Audio",
                        uriString = contentUri,
                        durationMs = durationMs.coerceAtLeast(0L),
                        artworkKey = artworkUri,
                        isFavorite = previous?.isFavorite ?: false,
                        lastPlayedAt = previous?.lastPlayedAt ?: 0L,
                        playCount = previous?.playCount ?: 0,
                        isBundled = false
                    )
                    discovered.add(entity)
                    discoveredUris.add(contentUri)
                }
            }

            if (discoveredUris.isEmpty()) {
                musicDao.deleteAllMediaStoreTracks()
            } else {
                // Keep chunk size safe for SQLite host parameter limits
                if (discoveredUris.size < 900) {
                    musicDao.deleteRemovedMediaStoreTracks(discoveredUris)
                } else {
                    val validSet = discoveredUris.toHashSet()
                    musicDao.getTracksOnce()
                        .filter { it.category != "Imported" && it.uriString !in validSet }
                        .forEach { musicDao.deleteTrack(it.id) }
                }
                musicDao.insertTracks(discovered)
            }

            withContext(Dispatchers.Main.immediate) {
                startObservingMediaStore()
            }
            discovered.size
        } finally {
            _isScanningLibrary.value = false
        }
    }

    fun connectController() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, SeptisMusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.setPlaybackSpeed(_playbackState.value.playbackSpeed)
                    attachPlayerListeners(controller)
                    syncFromPlayer(controller)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun attachPlayerListeners(player: MediaController) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncFromPlayer(player)
                if (isPlaying) startProgressLoop() else progressJob?.cancel()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncFromPlayer(player)
                val id = mediaItem?.mediaId?.toLongOrNull() ?: return
                scope.launch(Dispatchers.IO) {
                    val track = musicDao.getTracksOnce().firstOrNull { it.id == id } ?: return@launch
                    musicDao.updateTrack(
                        track.copy(
                            lastPlayedAt = System.currentTimeMillis(),
                            playCount = track.playCount + 1
                        )
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncFromPlayer(player)
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _playbackState.update { it.copy(playbackSpeed = playbackParameters.speed) }
            }
        })
    }

    private fun syncFromPlayer(player: MediaController) {
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val matched = currentQueue.firstOrNull { it.id == currentId } ?: _playbackState.value.currentTrack
        _playbackState.update {
            it.copy(
                currentTrack = matched,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { d -> d > 0 } ?: (matched?.durationMs ?: 0L),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                playbackSpeed = player.playbackParameters.speed,
                volumeFraction = readSystemVolumeFraction()
            )
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaController ?: break
                _playbackState.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.takeIf { d -> d > 0 } ?: it.durationMs,
                        volumeFraction = readSystemVolumeFraction()
                    )
                }
                delay(400L)
            }
        }
    }

    fun playTrack(track: LocalTrackEntity, queue: List<LocalTrackEntity>) {
        connectController()
        currentQueue = if (queue.isNotEmpty()) queue else listOf(track)
        scope.launch {
            var attempts = 0
            while (mediaController == null && attempts < 25) {
                delay(50)
                attempts++
            }
            val player = mediaController ?: return@launch
            val items = currentQueue.map { t ->
                val artUri = t.artworkKey.takeIf { it.startsWith("content://") }?.let { Uri.parse(it) }
                MediaItem.Builder()
                    .setMediaId(t.id.toString())
                    .setUri(Uri.parse(t.uriString))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(t.title)
                            .setArtist(t.artist)
                            .setAlbumTitle(t.album)
                            .apply { if (artUri != null) setArtworkUri(artUri) }
                            .build()
                    )
                    .build()
            }
            val startIndex = currentQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            player.setMediaItems(items, startIndex, 0L)
            player.setPlaybackSpeed(_playbackState.value.playbackSpeed)
            player.prepare()
            player.play()

            _playbackState.update {
                it.copy(currentTrack = track, isPlaying = true, durationMs = track.durationMs)
            }
            launch(Dispatchers.IO) {
                musicDao.updateTrack(
                    track.copy(
                        lastPlayedAt = System.currentTimeMillis(),
                        playCount = track.playCount + 1
                    )
                )
            }
        }
    }

    fun togglePlayPause() {
        val player = mediaController
        if (player == null) {
            connectController()
            scope.launch {
                val tracks = withContext(Dispatchers.IO) { musicDao.getTracksOnce() }
                tracks.firstOrNull()?.let { playTrack(it, tracks) }
            }
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.mediaItemCount == 0) {
                scope.launch {
                    val tracks = withContext(Dispatchers.IO) { musicDao.getTracksOnce() }
                    tracks.firstOrNull()?.let { playTrack(it, tracks) }
                }
            } else {
                player.play()
            }
        }
    }

    fun seekTo(ms: Long) {
        mediaController?.seekTo(ms.coerceAtLeast(0L))
        _playbackState.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val player = mediaController ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        } else if (currentQueue.isNotEmpty()) {
            playTrack(currentQueue.first(), currentQueue)
        }
    }

    fun skipPrevious() {
        val player = mediaController ?: return
        if (player.currentPosition > 3000L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else if (currentQueue.isNotEmpty()) {
            playTrack(currentQueue.last(), currentQueue)
        }
    }

    fun toggleShuffle() {
        val player = mediaController ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
        _playbackState.update { it.copy(shuffleEnabled = player.shuffleModeEnabled) }
    }

    fun cycleRepeatMode() {
        val player = mediaController ?: return
        val next = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = next
        _playbackState.update { it.copy(repeatMode = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSystemVolume(fraction: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        _playbackState.update { it.copy(volumeFraction = fraction.coerceIn(0f, 1f)) }
    }

    private fun readSystemVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return cur.toFloat() / max.toFloat()
    }

    suspend fun importLocalAudioUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var imported = 0
        val existingByUri = musicDao.getTracksOnce().associateBy { it.uriString }
        uris.forEach { uri ->
            val uriStr = uri.toString()
            if (existingByUri.containsKey(uriStr)) return@forEach
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDisplayName(uri) ?: "Local Audio"
            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.')
            var artist = "Unknown Artist"
            var album = "Device Audio"
            var durationMs = 0L
            runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }
            runCatching { retriever.release() }

            musicDao.insertTrack(
                LocalTrackEntity(
                    title = title,
                    artist = artist,
                    album = album,
                    category = "Imported",
                    uriString = uriStr,
                    durationMs = durationMs,
                    artworkKey = "",
                    isBundled = false
                )
            )
            imported++
        }
        imported
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun toggleFavorite(track: LocalTrackEntity) = withContext(Dispatchers.IO) {
        musicDao.updateTrack(track.copy(isFavorite = !track.isFavorite))
    }

    suspend fun createPlaylist(name: String, trackIds: List<Long>) = withContext(Dispatchers.IO) {
        musicDao.insertPlaylist(
            PlaylistEntity(name = name.trim(), trackIdsCsv = trackIds.joinToString(","))
        )
    }

    suspend fun addTrackToPlaylist(playlist: PlaylistEntity, trackId: Long) = withContext(Dispatchers.IO) {
        val currentIds = playlist.trackIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.toMutableSet()
        currentIds.add(trackId)
        musicDao.updatePlaylist(playlist.copy(trackIdsCsv = currentIds.joinToString(",")))
    }

    suspend fun deletePlaylist(id: Long) = withContext(Dispatchers.IO) {
        musicDao.deletePlaylist(id)
    }

    fun release() {
        syncDebounceJob?.cancel()
        progressJob?.cancel()
        mediaStoreObserver?.let { obs ->
            runCatching { context.contentResolver.unregisterContentObserver(obs) }
            mediaStoreObserver = null
        }
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
