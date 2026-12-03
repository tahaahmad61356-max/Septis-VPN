package com.example.music

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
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

    val tracksFlow: Flow<List<LocalTrackEntity>> = musicDao.observeTracks()
    val playlistsFlow: Flow<List<PlaylistEntity>> = musicDao.observePlaylists()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var currentQueue: List<LocalTrackEntity> = emptyList()

    suspend fun ensureSeededTracks() = withContext(Dispatchers.IO) {
        val existing = musicDao.getTracksOnce()
        if (existing.isEmpty()) {
            val pkg = context.packageName
            val defaults = listOf(
                LocalTrackEntity(
                    title = "Royal Nocturne",
                    artist = "SHERU Chamber Ensemble",
                    album = "Crown Sessions",
                    category = "Ambient",
                    uriString = "android.resource://$pkg/${R.raw.track_royal_nocturne}",
                    durationMs = 12_600L,
                    artworkKey = "royal_nocturne",
                    isFavorite = true,
                    isBundled = true
                ),
                LocalTrackEntity(
                    title = "Electric Horizon",
                    artist = "Septis Acoustic Lab",
                    album = "Midnight Frequency",
                    category = "Synth",
                    uriString = "android.resource://$pkg/${R.raw.track_electric_horizon}",
                    durationMs = 9_200L,
                    artworkKey = "electric_horizon",
                    isBundled = true
                ),
                LocalTrackEntity(
                    title = "Cyan Pulse",
                    artist = "Septis Acoustic Lab",
                    album = "Midnight Frequency",
                    category = "Focus",
                    uriString = "android.resource://$pkg/${R.raw.track_cyan_pulse}",
                    durationMs = 10_400L,
                    artworkKey = "electric_horizon",
                    isBundled = true
                ),
                LocalTrackEntity(
                    title = "Velvet Vault",
                    artist = "SHERU Chamber Ensemble",
                    album = "Crown Sessions",
                    category = "Lo-Fi",
                    uriString = "android.resource://$pkg/${R.raw.track_velvet_vault}",
                    durationMs = 13_300L,
                    artworkKey = "royal_nocturne",
                    isBundled = true
                )
            )
            musicDao.insertTracks(defaults)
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
        currentQueue = queue
        scope.launch {
            // Wait briefly if controller is still connecting
            var attempts = 0
            while (mediaController == null && attempts < 20) {
                delay(50)
                attempts++
            }
            val player = mediaController ?: return@launch
            val items = queue.map { t ->
                MediaItem.Builder()
                    .setMediaId(t.id.toString())
                    .setUri(Uri.parse(t.uriString))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(t.title)
                            .setArtist(t.artist)
                            .setAlbumTitle(t.album)
                            .build()
                    )
                    .build()
            }
            val startIndex = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            player.setMediaItems(items, startIndex, 0L)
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
        _playbackState.update { it.copy(positionMs = ms) }
    }

    fun skipNext() {
        mediaController?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val player = mediaController ?: return
        if (player.currentPosition > 3000L) {
            player.seekTo(0L)
        } else {
            player.seekToPreviousMediaItem()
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
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDisplayName(uri) ?: "Local Audio"
            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.')
            var artist = "Local Artist"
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
                    uriString = uri.toString(),
                    durationMs = durationMs,
                    artworkKey = if (imported % 2 == 0) "royal_nocturne" else "electric_horizon",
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
        progressJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
