package com.example.ui.screens

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.LocalTrackEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.SecretTriggerMode
import com.example.data.local.SeptisSettings
import com.example.data.local.SeptisSettingsStore
import com.example.data.local.ThemeMode
import com.example.music.MusicPlaybackState
import com.example.music.MusicPlayerController
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MusicBackground
import com.example.ui.theme.MusicGlow
import com.example.ui.theme.MusicPrimary
import com.example.ui.theme.MusicSecondary
import com.example.util.LauncherIconManager
import com.example.util.LauncherIconPreset
import kotlinx.coroutines.launch
import kotlin.math.sin

private enum class MusicTab {
    HOME, SEARCH, LIBRARY, FAVORITES
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MusicPlayerScreen(
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    tracks: List<LocalTrackEntity>,
    playlists: List<PlaylistEntity>,
    playbackState: MusicPlaybackState,
    audioPermissionGranted: Boolean,
    isScanningLibrary: Boolean,
    musicController: MusicPlayerController,
    onRefreshLocalMusic: () -> Unit,
    onImportAudioUris: (List<Uri>) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLauncherIconPresetChanged: (String) -> Unit,
    onSecretTriggerActivated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(MusicTab.HOME) }
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var showNowPlayingSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showMusicSettingsScreen by remember { mutableStateOf(false) }
    var selectedPlaylistFilter by remember { mutableStateOf<PlaylistEntity?>(null) }
    var requestedAudioPermissionOnce by remember { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshLocalMusic()
    }

    LaunchedEffect(Unit) {
        if (!audioPermissionGranted && !requestedAudioPermissionOnce) {
            requestedAudioPermissionOnce = true
            audioPermissionLauncher.launch(musicController.requiredAudioPermission())
        } else if (audioPermissionGranted) {
            onRefreshLocalMusic()
        }
    }

    // Secret multi-tap counter
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    fun handleHeaderTap() {
        if (settings.secretTriggerMode == SecretTriggerMode.HEADER_TAP_SEQUENCE) {
            val now = System.currentTimeMillis()
            tapCount = if (now - lastTapTime < 1500L) tapCount + 1 else 1
            lastTapTime = now
            if (tapCount >= settings.secretTapCount) {
                tapCount = 0
                onSecretTriggerActivated()
            }
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportAudioUris(uris)
    }

    val categories = listOf("All", "Recent", "Device Audio", "Imported", "Playlists")

    val filteredTracks = remember(tracks, activeTab, selectedCategory, searchQuery, selectedPlaylistFilter) {
        val base = when {
            selectedPlaylistFilter != null -> {
                val ids = selectedPlaylistFilter!!.trackIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                tracks.filter { it.id in ids }
            }
            activeTab == MusicTab.FAVORITES -> tracks.filter { it.isFavorite }
            selectedCategory == "Recent" -> tracks.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }
            selectedCategory == "All" || selectedCategory == "Playlists" -> tracks
            else -> tracks.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "musicEq")
    val eqPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPulse"
    )

    if (showMusicSettingsScreen) {
        BackHandler { showMusicSettingsScreen = false }
        MusicSettingsFullScreen(
            settings = settings,
            settingsStore = settingsStore,
            musicController = musicController,
            onRefreshLocalMusic = onRefreshLocalMusic,
            onThemeChange = onThemeChange,
            onLauncherIconPresetChanged = onLauncherIconPresetChanged,
            onSecretTriggerActivated = {
                showMusicSettingsScreen = false
                onSecretTriggerActivated()
            },
            onBack = { showMusicSettingsScreen = false }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MusicBackground,
                        Color(0xFF14002B),
                        MusicBackground
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MusicPrimary.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.26f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.5f, h * 0.26f)
            )
            val wavePath = Path().apply {
                moveTo(0f, h * 0.42f)
                cubicTo(w * 0.25f, h * 0.35f, w * 0.72f, h * 0.49f, w, h * 0.39f)
            }
            drawPath(
                path = wavePath,
                brush = Brush.horizontalGradient(listOf(MusicPrimary.copy(alpha = 0.25f), MusicGlow.copy(alpha = 0.35f), MusicSecondary.copy(alpha = 0.25f))),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = { handleHeaderTap() },
                                onLongClick = {
                                    if (settings.secretTriggerMode == SecretTriggerMode.LONG_PRESS_CREST) {
                                        onSecretTriggerActivated()
                                    }
                                }
                            )
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("music_brand_header")
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_music_player),
                            contentDescription = "SEPTIS Music Logo",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.5.dp, MusicGlow.copy(alpha = 0.85f), RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SEPTIS MUSIC",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CinzelFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Device Audio Library",
                                style = MaterialTheme.typography.labelSmall,
                                color = MusicGlow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                activeTab = if (activeTab == MusicTab.SEARCH) MusicTab.HOME else MusicTab.SEARCH
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_search_toggle")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search music", tint = Color.White)
                        }
                        IconButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_import_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Pick local audio file", tint = MusicGlow)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MusicPrimary.copy(alpha = 0.28f))
                                .border(1.dp, MusicGlow.copy(alpha = 0.75f), CircleShape)
                                .clickable { showMusicSettingsScreen = true }
                                .testTag("music_settings_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Music Settings",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF0E0220).copy(alpha = 0.96f),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .border(0.5.dp, MusicPrimary.copy(alpha = 0.4f))
                ) {
                    val navTabs = listOf(
                        Triple(MusicTab.HOME, "Home", Icons.Default.Home),
                        Triple(MusicTab.SEARCH, "Search", Icons.Default.Search),
                        Triple(MusicTab.LIBRARY, "Library", Icons.Default.LibraryMusic),
                        Triple(MusicTab.FAVORITES, "Favorites", Icons.Default.Favorite)
                    )
                    navTabs.forEach { (tab, label, icon) ->
                        val isSel = activeTab == tab
                        NavigationBarItem(
                            selected = isSel,
                            onClick = {
                                activeTab = tab
                                if (tab != MusicTab.LIBRARY) selectedPlaylistFilter = null
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MusicGlow,
                                selectedTextColor = MusicGlow,
                                indicatorColor = MusicPrimary.copy(alpha = 0.25f),
                                unselectedIconColor = Color.White.copy(alpha = 0.65f),
                                unselectedTextColor = Color.White.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (activeTab == MusicTab.SEARCH) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { query ->
                                searchQuery = query
                                if (settings.secretTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE &&
                                    query.trim() == settings.secretCode.trim()
                                ) {
                                    searchQuery = ""
                                    activeTab = MusicTab.HOME
                                    onSecretTriggerActivated()
                                }
                            },
                            placeholder = { Text("Search tracks, artists, albums...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MusicGlow) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("music_search_input")
                        )
                    }
                }

                // Featured Player Hero on Home tab
                if (activeTab == MusicTab.HOME) {
                    item {
                        val heroTrack = playbackState.currentTrack ?: tracks.firstOrNull()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                val eqBoost = when (settings.musicEqPreset) {
                                    "Neon Bass" -> 1.18f
                                    "Synth Glow" -> 1.1f
                                    "Vocal Clarity" -> 0.92f
                                    "Night" -> 0.78f
                                    else -> 1.0f
                                }
                                NeonEqualizerBars(
                                    phase = eqPulse,
                                    isPlaying = playbackState.isPlaying,
                                    intensity = eqBoost,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(120.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp)
                                        .size(164.dp)
                                        .shadow(18.dp, RoundedCornerShape(24.dp), ambientColor = MusicGlow, spotColor = MusicGlow)
                                        .clip(RoundedCornerShape(24.dp))
                                        .border(
                                            2.dp,
                                            Brush.linearGradient(listOf(MusicGlow, MusicPrimary, MusicSecondary)),
                                            RoundedCornerShape(24.dp)
                                        )
                                        .clickable {
                                            if (heroTrack != null) {
                                                if (playbackState.currentTrack == null) {
                                                    musicController.playTrack(heroTrack, tracks)
                                                } else {
                                                    showNowPlayingSheet = true
                                                }
                                            }
                                        }
                                ) {
                                    LocalTrackArtwork(
                                        artworkUri = heroTrack?.artworkKey.orEmpty(),
                                        contentDescription = heroTrack?.title ?: "Album artwork",
                                        iconSize = 56.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                NeonEqualizerBars(
                                    phase = eqPulse + 1.5f,
                                    isPlaying = playbackState.isPlaying,
                                    intensity = eqBoost,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(120.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = heroTrack?.title ?: "No Local Track Playing",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = heroTrack?.let { "${it.artist} • ${it.album}" }
                                    ?: "Phone local audio tracks will appear below",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            val dur = playbackState.durationMs.coerceAtLeast(heroTrack?.durationMs ?: 1L).coerceAtLeast(1L)
                            val pos = playbackState.positionMs.coerceIn(0L, dur)
                            Slider(
                                value = if (heroTrack == null) 0f else (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                                enabled = heroTrack != null,
                                onValueChange = { frac ->
                                    if (heroTrack != null) {
                                        if (playbackState.currentTrack == null) {
                                            musicController.playTrack(heroTrack, tracks)
                                        }
                                        musicController.seekTo((frac * dur).toLong())
                                    }
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = MusicGlow,
                                    activeTrackColor = MusicGlow,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(formatDuration(pos), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                Text(formatDuration(if (heroTrack == null) 0L else dur), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { musicController.toggleShuffle() },
                                    enabled = tracks.isNotEmpty()
                                ) {
                                    Icon(
                                        Icons.Default.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (playbackState.shuffleEnabled) MusicGlow else Color.White.copy(alpha = 0.75f)
                                    )
                                }
                                IconButton(
                                    onClick = { musicController.skipPrevious() },
                                    enabled = tracks.isNotEmpty(),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .shadow(16.dp, CircleShape, ambientColor = MusicGlow, spotColor = MusicGlow)
                                        .clip(CircleShape)
                                        .background(Brush.radialGradient(listOf(MusicPrimary, Color(0xFF42006E))))
                                        .border(2.5.dp, MusicGlow, CircleShape)
                                        .clickable(enabled = tracks.isNotEmpty()) {
                                            if (playbackState.currentTrack != null) {
                                                musicController.togglePlayPause()
                                            } else if (heroTrack != null) {
                                                musicController.playTrack(heroTrack, tracks)
                                            }
                                        }
                                        .testTag("music_hero_play_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { musicController.skipNext() },
                                    enabled = tracks.isNotEmpty(),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                                IconButton(
                                    onClick = { musicController.cycleRepeatMode() },
                                    enabled = tracks.isNotEmpty()
                                ) {
                                    Icon(
                                        if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                        contentDescription = "Repeat mode",
                                        tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) MusicGlow else Color.White.copy(alpha = 0.75f)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Playlists", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            TextButton(onClick = {
                                selectedCategory = "Playlists"
                                activeTab = MusicTab.LIBRARY
                            }) {
                                Text("See All >", color = MusicGlow)
                            }
                        }

                        val favCount = tracks.count { it.isFavorite }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .border(1.dp, MusicPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .clickable { activeTab = MusicTab.FAVORITES },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF17042E).copy(alpha = 0.85f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.linearGradient(listOf(MusicPrimary, MusicSecondary))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = Color.White)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Favorite Songs", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text("$favCount Songs", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                                }
                                if (playbackState.currentTrack != null) {
                                    TextButton(onClick = { showNowPlayingSheet = true }) {
                                        Text("Player", color = MusicGlow)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val current = playbackState.currentTrack
                    if (current != null) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .border(1.dp, MusicGlow.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                                    .clickable { showNowPlayingSheet = true }
                                    .testTag("music_mini_player"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF190433))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LocalTrackArtwork(
                                        artworkUri = current.artworkKey,
                                        contentDescription = current.title,
                                        iconSize = 22.dp,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(current.title, style = MaterialTheme.typography.titleSmall, color = MusicGlow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(current.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { musicController.togglePlayPause() }) {
                                        Icon(
                                            if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                            tint = MusicGlow
                                        )
                                    }
                                    IconButton(onClick = { musicController.skipNext() }) {
                                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Categories Chips
                if (activeTab == MusicTab.HOME || activeTab == MusicTab.LIBRARY) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categories) { category ->
                                val isSel = selectedCategory == category && selectedPlaylistFilter == null
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedPlaylistFilter = null
                                        selectedCategory = category
                                    },
                                    label = { Text(category) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MusicPrimary.copy(alpha = 0.45f),
                                        selectedLabelColor = Color.White,
                                        labelColor = Color.White.copy(alpha = 0.8f)
                                    )
                                )
                            }
                        }
                    }
                }

                if (selectedCategory == "Playlists" && selectedPlaylistFilter == null && activeTab != MusicTab.FAVORITES) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Your Playlists", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            TextButton(onClick = { showCreatePlaylistDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = MusicGlow)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Playlist", color = MusicGlow)
                            }
                        }
                    }
                    if (playlists.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF17042E))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = MusicGlow, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No playlists yet", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(
                                        "Create a playlist or add tracks from your device library.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.7f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(playlists, key = { "pl_${it.id}" }) { playlist ->
                            val count = playlist.trackIdsCsv.split(",").count { it.trim().isNotEmpty() }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .border(1.dp, MusicPrimary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .clickable { selectedPlaylistFilter = playlist },
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF17042E).copy(alpha = 0.85f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = MusicGlow)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(playlist.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("$count track(s)", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
                                    }
                                    IconButton(onClick = { scope.launch { musicController.deletePlaylist(playlist.id) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete playlist", tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val listLabel = when {
                                selectedPlaylistFilter != null -> selectedPlaylistFilter!!.name
                                activeTab == MusicTab.FAVORITES -> "Favorite Songs (${filteredTracks.size})"
                                else -> "$selectedCategory Tracks (${filteredTracks.size})"
                            }
                            Text(listLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isScanningLibrary) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = MusicGlow,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    IconButton(onClick = onRefreshLocalMusic) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Rescan local music", tint = MusicGlow)
                                    }
                                }
                                if (selectedPlaylistFilter != null) {
                                    TextButton(onClick = { selectedPlaylistFilter = null }) {
                                        Text("Back", color = MusicGlow)
                                    }
                                }
                            }
                        }
                    }

                    if (!audioPermissionGranted && tracks.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .border(1.dp, MusicGlow.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF17042E).copy(alpha = 0.9f)),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = MusicGlow, modifier = Modifier.size(44.dp))
                                    Text(
                                        "Audio Permission Required",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        "Allow access to your device audio files to load songs stored on your phone and SD card.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.75f),
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { audioPermissionLauncher.launch(musicController.requiredAudioPermission()) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MusicPrimary, contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("music_grant_audio_permission")
                                    ) {
                                        Text("Allow Audio Access", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else if (filteredTracks.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .border(1.dp, MusicPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF17042E).copy(alpha = 0.85f)),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(44.dp), tint = MusicGlow)
                                    Text(
                                        text = if (activeTab == MusicTab.FAVORITES) "No favorite songs yet" else "No Local Music Found",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (activeTab == MusicTab.FAVORITES) {
                                            "Tap the heart icon on any track to add it here."
                                        } else {
                                            "No audio files were found on your device storage. Add MP3/AAC/FLAC/WAV files or select audio manually."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.72f),
                                        textAlign = TextAlign.Center
                                    )
                                    if (activeTab != MusicTab.FAVORITES) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = onRefreshLocalMusic) {
                                                Text("Rescan", color = MusicGlow)
                                            }
                                            Button(
                                                onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MusicPrimary, contentColor = Color.White)
                                            ) {
                                                Text("Browse Files")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredTracks, key = { it.id }) { track ->
                            val isCurrent = playbackState.currentTrack?.id == track.id
                            var showPlaylistMenu by remember { mutableStateOf(false) }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .border(
                                        width = if (isCurrent) 1.5.dp else 0.75.dp,
                                        color = if (isCurrent) MusicGlow else MusicPrimary.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { musicController.playTrack(track, filteredTracks) }
                                    .testTag("track_item_${track.id}"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isCurrent) Color(0xFF28064E) else Color(0xFF15032B).copy(alpha = 0.85f)
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LocalTrackArtwork(
                                        artworkUri = track.artworkKey,
                                        contentDescription = track.title,
                                        iconSize = 24.dp,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isCurrent) MusicGlow else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.artist} • ${track.album} • ${formatDuration(track.durationMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.7f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isCurrent && playbackState.isPlaying) {
                                        Icon(
                                            Icons.Default.GraphicEq,
                                            contentDescription = "Playing",
                                            tint = MusicSecondary,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                    IconButton(onClick = { scope.launch { musicController.toggleFavorite(track) } }) {
                                        Icon(
                                            if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Toggle favorite",
                                            tint = if (track.isFavorite) MusicGlow else Color.White.copy(alpha = 0.7f)
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { showPlaylistMenu = true }) {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist", tint = Color.White.copy(alpha = 0.85f))
                                        }
                                        DropdownMenu(
                                            expanded = showPlaylistMenu,
                                            onDismissRequest = { showPlaylistMenu = false }
                                        ) {
                                            if (playlists.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = { Text("Create new playlist...") },
                                                    onClick = {
                                                        showPlaylistMenu = false
                                                        showCreatePlaylistDialog = true
                                                    }
                                                )
                                            } else {
                                                playlists.forEach { pl ->
                                                    DropdownMenuItem(
                                                        text = { Text("Add to ${pl.name}") },
                                                        onClick = {
                                                            showPlaylistMenu = false
                                                            scope.launch { musicController.addTrackToPlaylist(pl, track.id) }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNowPlayingSheet && playbackState.currentTrack != null) {
        val current = playbackState.currentTrack
        ModalBottomSheet(
            onDismissRequest = { showNowPlayingSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MusicBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showNowPlayingSheet = false }) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse player", tint = Color.White)
                    }
                    Text("NOW PLAYING", style = MaterialTheme.typography.labelLarge, color = MusicGlow)
                    IconButton(onClick = { scope.launch { musicController.toggleFavorite(current) } }) {
                        Icon(
                            if (current.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (current.isFavorite) MusicGlow else Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                LocalTrackArtwork(
                    artworkUri = current.artworkKey,
                    contentDescription = current.title,
                    iconSize = 84.dp,
                    modifier = Modifier
                        .size(230.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.dp, MusicGlow.copy(alpha = 0.8f), RoundedCornerShape(28.dp))
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(current.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${current.artist} • ${current.album}", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.75f))

                Spacer(modifier = Modifier.height(16.dp))
                val dur = playbackState.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (playbackState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac -> musicController.seekTo((frac * dur).toLong()) },
                    colors = SliderDefaults.colors(thumbColor = MusicGlow, activeTrackColor = MusicPrimary)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(playbackState.positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                    Text(formatDuration(playbackState.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { musicController.toggleShuffle() }) {
                        Icon(
                            Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playbackState.shuffleEnabled) MusicGlow else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(onClick = { musicController.skipPrevious() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(MusicPrimary, Color(0xFF42006E))))
                            .border(2.dp, MusicGlow, CircleShape)
                            .clickable { musicController.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(onClick = { musicController.skipNext() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = { musicController.cycleRepeatMode() }) {
                        Icon(
                            if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = "Repeat",
                            tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) MusicGlow else Color.White.copy(alpha = 0.7f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume", tint = MusicGlow)
                    Slider(
                        value = playbackState.volumeFraction,
                        onValueChange = { musicController.setSystemVolume(it) },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = MusicGlow, activeTrackColor = MusicSecondary)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var playlistName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (playlistName.isNotBlank()) {
                            scope.launch {
                                musicController.createPlaylist(playlistName, emptyList())
                            }
                            showCreatePlaylistDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicSettingsFullScreen(
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    musicController: MusicPlayerController,
    onRefreshLocalMusic: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLauncherIconPresetChanged: (String) -> Unit,
    onSecretTriggerActivated: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showMenu by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showCrossfadeDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showVirtualizerDialog by remember { mutableStateOf(false) }
    var showReverbDialog by remember { mutableStateOf(false) }
    var showAppearanceIconDialog by remember { mutableStateOf(false) }

    var settingsTapCount by remember { mutableIntStateOf(0) }
    var settingsLastTap by remember { mutableLongStateOf(0L) }
    var settingsCodeDraft by remember { mutableStateOf("") }

    val outputDeviceLabel = remember { detectActiveAudioOutputLabel(context) }

    fun saveMusicPrefs(
        audioQuality: String = settings.musicAudioQuality,
        playbackSpeed: Float = settings.musicPlaybackSpeed,
        gaplessPlayback: Boolean = settings.musicGaplessPlayback,
        crossfadeSec: Int = settings.musicCrossfadeSec,
        rememberPosition: Boolean = settings.musicRememberPosition,
        autoPlay: Boolean = settings.musicAutoPlay,
        volumeNormalization: Boolean = settings.musicVolumeNormalization,
        eqPreset: String = settings.musicEqPreset,
        bassBoost: Boolean = settings.musicBassBoost,
        virtualizer: String = settings.musicVirtualizer,
        reverb: String = settings.musicReverb
    ) {
        scope.launch {
            settingsStore.setMusicPreferences(
                audioQuality = audioQuality,
                playbackSpeed = playbackSpeed,
                gaplessPlayback = gaplessPlayback,
                crossfadeSec = crossfadeSec,
                rememberPosition = rememberPosition,
                autoPlay = autoPlay,
                volumeNormalization = volumeNormalization,
                eqPreset = eqPreset,
                bassBoost = bassBoost,
                virtualizer = virtualizer,
                reverb = reverb
            )
        }
    }

    val neonBorderColor = Color(0xFF7A56FF)
    val togglePurple = Color(0xFF9C42FF)
    val cardBg = Color(0xFF0E0926).copy(alpha = 0.92f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF060516), Color(0xFF150836), Color(0xFF070514))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: < Music Settings [Bell] [More]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Music Player", tint = Color.White)
                }
                Text(
                    text = "Music Settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onRefreshLocalMusic()
                        Toast.makeText(context, "Scanning device music library", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = "Refresh music library", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More audio options", tint = Color.White)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("App Icon & Theme") },
                            onClick = { showMenu = false; showAppearanceIconDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Rescan Device Audio") },
                            onClick = { showMenu = false; onRefreshLocalMusic() }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Banner Card: SEPTIS MUSIC • Feel the Music • Live the Beat
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF2B0F63), Color(0xFF14184E), Color(0xFF0A0D2B))
                            )
                        )
                        .border(1.2.dp, neonBorderColor.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .shadow(16.dp, CircleShape, ambientColor = MusicGlow, spotColor = MusicGlow)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Color(0xFF4F2BFF), Color(0xFF1E114F))))
                                .border(2.dp, Brush.linearGradient(listOf(CyberCyan, MusicGlow)), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("SEPTIS", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                Text("MUSIC", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = CyberCyan)
                            }
                            Text(
                                "Feel the Music • Live the Beat",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            NeonEqualizerBars(
                                phase = 1.1f,
                                isPlaying = true,
                                intensity = 0.9f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                            )
                        }
                    }
                }

                // Card 1: Playback
                NeonSettingsCard(
                    title = "Playback",
                    icon = Icons.Default.GraphicEq,
                    accent = Color(0xFFB388FF),
                    borderColor = neonBorderColor,
                    backgroundColor = cardBg
                ) {
                    SettingsNavRow(
                        icon = Icons.Default.Equalizer,
                        iconTint = Color(0xFF5CE1FF),
                        title = "Audio Quality",
                        valueText = settings.musicAudioQuality,
                        onClick = { showQualityDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsNavRow(
                        icon = Icons.Default.Speed,
                        iconTint = Color(0xFF5CE1FF),
                        title = "Playback Speed",
                        valueText = "${settings.musicPlaybackSpeed}x",
                        onClick = { showSpeedDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsSwitchRow(
                        icon = Icons.Default.PlayArrow,
                        iconTint = Color(0xFFBA68FF),
                        title = "Gapless Playback",
                        checked = settings.musicGaplessPlayback,
                        switchColor = togglePurple,
                        onCheckedChange = { saveMusicPrefs(gaplessPlayback = it) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsNavRow(
                        icon = Icons.Default.Shuffle,
                        iconTint = Color(0xFFBA68FF),
                        title = "Crossfade",
                        valueText = if (settings.musicCrossfadeSec == 0) "Off" else "${settings.musicCrossfadeSec} sec",
                        onClick = { showCrossfadeDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsSwitchRow(
                        icon = Icons.Default.FastForward,
                        iconTint = Color(0xFFBA68FF),
                        title = "Remember Last Position",
                        checked = settings.musicRememberPosition,
                        switchColor = togglePurple,
                        onCheckedChange = { saveMusicPrefs(rememberPosition = it) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsSwitchRow(
                        icon = Icons.Default.PlayArrow,
                        iconTint = Color(0xFF5CE1FF),
                        title = "Auto Play",
                        checked = settings.musicAutoPlay,
                        switchColor = togglePurple,
                        onCheckedChange = { saveMusicPrefs(autoPlay = it) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsSwitchRow(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        iconTint = Color(0xFFBA68FF),
                        title = "Volume Normalization",
                        checked = settings.musicVolumeNormalization,
                        switchColor = togglePurple,
                        onCheckedChange = { saveMusicPrefs(volumeNormalization = it) }
                    )
                }

                // Card 2: Audio & Equalizer
                NeonSettingsCard(
                    title = "Audio & Equalizer",
                    icon = Icons.Default.Headphones,
                    accent = Color(0xFFB388FF),
                    borderColor = neonBorderColor,
                    backgroundColor = cardBg
                ) {
                    SettingsNavRow(
                        icon = Icons.Default.Equalizer,
                        iconTint = Color(0xFFBA68FF),
                        title = "Equalizer",
                        valueText = settings.musicEqPreset,
                        onClick = { showEqDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsSwitchRow(
                        icon = Icons.Default.GraphicEq,
                        iconTint = Color(0xFFBA68FF),
                        title = "Bass Boost",
                        checked = settings.musicBassBoost,
                        switchColor = togglePurple,
                        onCheckedChange = { saveMusicPrefs(bassBoost = it) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsNavRow(
                        icon = Icons.Default.SurroundSound,
                        iconTint = Color(0xFFBA68FF),
                        title = "Virtualizer",
                        valueText = settings.musicVirtualizer,
                        onClick = { showVirtualizerDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsNavRow(
                        icon = Icons.Default.Tune,
                        iconTint = Color(0xFFBA68FF),
                        title = "Reverb",
                        valueText = settings.musicReverb,
                        onClick = { showReverbDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsNavRow(
                        icon = Icons.Default.Headphones,
                        iconTint = Color(0xFFBA68FF),
                        title = "Audio Effects & App Icon",
                        valueText = "",
                        onClick = { showAppearanceIconDialog = true }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SettingsNavRow(
                        icon = Icons.Default.Speaker,
                        iconTint = Color(0xFF5CE1FF),
                        title = "Output Device",
                        valueText = outputDeviceLabel,
                        onClick = {
                            Toast.makeText(context, "Active Output: $outputDeviceLabel", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                if (settings.secretTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                    OutlinedTextField(
                        value = settingsCodeDraft,
                        onValueChange = { code ->
                            settingsCodeDraft = code
                            if (code.trim() == settings.secretCode.trim()) {
                                settingsCodeDraft = ""
                                onSecretTriggerActivated()
                            }
                        },
                        label = { Text("Audio Calibration Code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_settings_hidden_code_input")
                    )
                }

                // Concealed Vault Trigger inside Music Settings (zero Vault or VPN labels)
                Surface(
                    color = Color(0xFF150B38).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, neonBorderColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = {
                                if (settings.secretTriggerMode == SecretTriggerMode.HEADER_TAP_SEQUENCE) {
                                    val now = System.currentTimeMillis()
                                    settingsTapCount = if (now - settingsLastTap < 1500L) settingsTapCount + 1 else 1
                                    settingsLastTap = now
                                    if (settingsTapCount >= settings.secretTapCount) {
                                        settingsTapCount = 0
                                        onSecretTriggerActivated()
                                    }
                                }
                            },
                            onLongClick = {
                                if (settings.secretTriggerMode == SecretTriggerMode.LONG_PRESS_CREST) {
                                    onSecretTriggerActivated()
                                }
                            }
                        )
                        .testTag("music_settings_hidden_entry")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Audio Engine Diagnostics", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Text(
                            "SEPTIS Music Engine • Media3 Local Audio Decoder",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }

    if (showQualityDialog) {
        OptionPickerDialog(
            title = "Audio Quality",
            options = listOf("High Quality", "Lossless", "Balanced"),
            selected = settings.musicAudioQuality,
            onSelect = { saveMusicPrefs(audioQuality = it); showQualityDialog = false },
            onDismiss = { showQualityDialog = false }
        )
    }
    if (showSpeedDialog) {
        val speeds = listOf("0.75x" to 0.75f, "1.0x" to 1.0f, "1.25x" to 1.25f, "1.5x" to 1.5f, "2.0x" to 2.0f)
        OptionPickerDialog(
            title = "Playback Speed",
            options = speeds.map { it.first },
            selected = "${settings.musicPlaybackSpeed}x",
            onSelect = { label ->
                val sp = speeds.firstOrNull { it.first == label }?.second ?: 1.0f
                musicController.setPlaybackSpeed(sp)
                saveMusicPrefs(playbackSpeed = sp)
                showSpeedDialog = false
            },
            onDismiss = { showSpeedDialog = false }
        )
    }
    if (showCrossfadeDialog) {
        val opts = listOf("Off" to 0, "3 sec" to 3, "5 sec" to 5, "8 sec" to 8)
        OptionPickerDialog(
            title = "Crossfade",
            options = opts.map { it.first },
            selected = if (settings.musicCrossfadeSec == 0) "Off" else "${settings.musicCrossfadeSec} sec",
            onSelect = { label ->
                val sec = opts.firstOrNull { it.first == label }?.second ?: 5
                saveMusicPrefs(crossfadeSec = sec)
                showCrossfadeDialog = false
            },
            onDismiss = { showCrossfadeDialog = false }
        )
    }
    if (showEqDialog) {
        OptionPickerDialog(
            title = "Equalizer Profile",
            options = listOf("Flat", "Neon Bass", "Vocal Clarity", "Synth Glow", "Night"),
            selected = settings.musicEqPreset,
            onSelect = { saveMusicPrefs(eqPreset = it); showEqDialog = false },
            onDismiss = { showEqDialog = false }
        )
    }
    if (showVirtualizerDialog) {
        OptionPickerDialog(
            title = "Virtualizer",
            options = listOf("Off", "Wide Stereo", "Spatial 3D"),
            selected = settings.musicVirtualizer,
            onSelect = { saveMusicPrefs(virtualizer = it); showVirtualizerDialog = false },
            onDismiss = { showVirtualizerDialog = false }
        )
    }
    if (showReverbDialog) {
        OptionPickerDialog(
            title = "Reverb",
            options = listOf("Off", "Studio", "Concert Hall"),
            selected = settings.musicReverb,
            onSelect = { saveMusicPrefs(reverb = it); showReverbDialog = false },
            onDismiss = { showReverbDialog = false }
        )
    }
    if (showAppearanceIconDialog) {
        val activePreset = remember(settings.launcherIconPreset, context) {
            runCatching { LauncherIconPreset.valueOf(settings.launcherIconPreset) }
                .getOrElse { LauncherIconManager.getActivePreset(context) }
        }
        AlertDialog(
            onDismissRequest = { showAppearanceIconDialog = false },
            title = { Text("Theme & App Icon Style") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Music App Icon Style", style = MaterialTheme.typography.titleSmall)
                    LauncherIconPreset.entries.forEach { preset ->
                        val selected = activePreset == preset
                        Surface(
                            color = if (selected) MusicPrimary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (LauncherIconManager.applyIconPreset(context, preset)) {
                                        onLauncherIconPresetChanged(preset.name)
                                        Toast.makeText(context, "Icon updated to ${preset.displayName}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .testTag("icon_preset_${preset.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = preset.previewRes),
                                    contentDescription = preset.displayName,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(preset.displayName, modifier = Modifier.weight(1f))
                                if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MusicGlow)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearanceIconDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun LocalTrackArtwork(
    artworkUri: String,
    contentDescription: String,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    if (artworkUri.startsWith("content://")) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(Uri.parse(artworkUri))
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            error = {
                FallbackArtworkBox(iconSize = iconSize, modifier = Modifier.fillMaxSize())
            },
            loading = {
                FallbackArtworkBox(iconSize = iconSize, modifier = Modifier.fillMaxSize())
            }
        )
    } else {
        FallbackArtworkBox(iconSize = iconSize, modifier = modifier)
    }
}

@Composable
private fun FallbackArtworkBox(
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(Color(0xFF330C66), Color(0xFF15042E)))
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = MusicGlow,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
internal fun NeonSettingsCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    borderColor: Color,
    backgroundColor: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.1.dp, borderColor.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(borderColor.copy(alpha = 0.10f))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
internal fun SettingsNavRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    valueText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        if (valueText.isNotEmpty()) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    checked: Boolean,
    switchColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = switchColor,
                uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.18f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
internal fun OptionPickerDialog(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(option, style = MaterialTheme.typography.bodyLarge)
                        if (option == selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = CyberCyan)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun detectActiveAudioOutputLabel(context: Context): String {
    val audioMgr = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val devices = runCatching { audioMgr.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
    return when {
        devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        } -> "Bluetooth Audio"
        devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        } -> "Wired Headset"
        else -> "Speaker"
    }
}

@Composable
private fun NeonEqualizerBars(
    phase: Float,
    isPlaying: Boolean,
    intensity: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 8
        val totalW = size.width
        val totalH = size.height
        val barW = (totalW / (barCount * 1.8f)).coerceAtLeast(3.dp.toPx())
        val gap = (totalW - barCount * barW) / (barCount + 1).coerceAtLeast(1)
        for (i in 0 until barCount) {
            val factor = if (isPlaying) {
                ((0.35f + 0.55f * ((sin(phase + i * 0.85f) + 1f) / 2f)) * intensity).coerceIn(0.18f, 0.98f)
            } else {
                0.22f + 0.25f * ((i % 3) / 2f)
            }
            val barH = totalH * factor
            val x = gap + i * (barW + gap)
            val y = (totalH - barH) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(MusicGlow, MusicSecondary, MusicPrimary)),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                alpha = 0.82f
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
