package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.BackupManager
import com.example.data.local.SecretTriggerMode
import com.example.data.local.SeptisSettings
import com.example.data.local.SeptisSettingsStore
import com.example.data.local.VaultAlbumEntity
import com.example.data.local.VaultItemEntity
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultGlow
import com.example.ui.theme.VaultPrimary
import com.example.ui.theme.VaultSecondary
import com.example.vault.VaultDocumentPreview
import com.example.vault.VaultImportResult
import com.example.vault.VaultMediaManager
import kotlinx.coroutines.launch
import java.io.File

private enum class VaultMediaFilter {
    ALL, PHOTOS, VIDEOS, DOCUMENTS
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrivateVaultScreen(
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    albums: List<VaultAlbumEntity>,
    items: List<VaultItemEntity>,
    vaultManager: VaultMediaManager,
    backupManager: BackupManager,
    onInteraction: () -> Unit,
    onUpdatePin: (String) -> Unit,
    onLockVault: () -> Unit,
    onHiddenNextLayerActivated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedAlbumId by remember { mutableStateOf<Long?>(null) }
    var mediaFilter by remember { mutableStateOf(VaultMediaFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var isImporting by remember { mutableStateOf(false) }

    var pendingOriginalDeleteUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var previewPhotoItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var previewVideoItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var previewDocumentItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    var itemToRename by remember { mutableStateOf<VaultItemEntity?>(null) }
    var itemToExport by remember { mutableStateOf<VaultItemEntity?>(null) }
    var itemsToMove by remember { mutableStateOf<List<VaultItemEntity>>(emptyList()) }
    var showNewAlbumDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showVaultSettingsDialog by remember { mutableStateOf(false) }
    var showImportChooserDialog by remember { mutableStateOf(false) }

    val breakdown = remember(items) { vaultManager.computeStorageBreakdown(items) }

    val deleteOriginalLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            Toast.makeText(context, "Original media removed after encryption", Toast.LENGTH_SHORT).show()
        }
        pendingOriginalDeleteUris = emptyList()
    }

    fun handleImportedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        onInteraction()
        scope.launch {
            isImporting = true
            val targetAlbum = selectedAlbumId ?: albums.firstOrNull()?.id ?: 1L
            val result: VaultImportResult = vaultManager.importMediaUris(uris, targetAlbum)
            isImporting = false
            Toast.makeText(
                context,
                "Encrypted ${result.importedItems.size} file(s)" +
                    if (result.failedCount > 0) " (${result.failedCount} skipped)" else "",
                Toast.LENGTH_SHORT
            ).show()
            if (result.verifiedEncryptedUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pendingOriginalDeleteUris = result.verifiedEncryptedUris
            }
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris -> handleImportedUris(uris) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleImportedUris(uris) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val item = itemToExport ?: return@rememberLauncherForActivityResult
        itemToExport = null
        if (destUri != null) {
            scope.launch {
                val ok = vaultManager.exportItemToUri(item, destUri)
                Toast.makeText(
                    context,
                    if (ok) "Exported decrypted copy" else "Export failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val filteredItems = remember(items, selectedAlbumId, mediaFilter, searchQuery) {
        items.filter { item ->
            val albumMatch = selectedAlbumId == null || item.albumId == selectedAlbumId
            val typeMatch = when (mediaFilter) {
                VaultMediaFilter.ALL -> true
                VaultMediaFilter.PHOTOS -> item.mediaType == "PHOTO"
                VaultMediaFilter.VIDEOS -> item.mediaType == "VIDEO"
                VaultMediaFilter.DOCUMENTS -> item.mediaType == "DOCUMENT"
            }
            val searchMatch = searchQuery.isBlank() || item.title.contains(searchQuery, ignoreCase = true)
            albumMatch && typeMatch && searchMatch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        VaultBackground,
                        Color(0xFF041438),
                        VaultBackground
                    )
                )
            )
    ) {
        // Blue neon security circular light-trail backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.19f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(VaultPrimary.copy(alpha = 0.28f), VaultSecondary.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = VaultGlow.copy(alpha = 0.16f),
                radius = size.width * 0.42f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        onInteraction()
                        showImportChooserDialog = true
                    },
                    containerColor = VaultPrimary,
                    contentColor = Color.White,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("vault_import_fab")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Encrypt media or documents")
                }
            }
        ) { innerPadding ->
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp)
            ) {
                // Hero Armored Vault Card (Independent Blue Neon Identity — Zero VPN Branding)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.2.dp, VaultSecondary.copy(alpha = 0.55f), RoundedCornerShape(24.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF041538).copy(alpha = 0.92f)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("PRIVATE VAULT", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = VaultGlow)
                                Row {
                                    IconButton(
                                        onClick = { onInteraction(); showBackupDialog = true },
                                        modifier = Modifier.testTag("vault_backup_button")
                                    ) {
                                        Icon(Icons.Default.Backup, contentDescription = "Vault backup and restore", tint = VaultSecondary)
                                    }
                                    IconButton(
                                        onClick = { onInteraction(); showVaultSettingsDialog = true },
                                        modifier = Modifier.testTag("vault_security_settings_button")
                                    ) {
                                        Icon(Icons.Default.Settings, contentDescription = "Vault security settings", tint = Color.White)
                                    }
                                    IconButton(
                                        onClick = onLockVault,
                                        modifier = Modifier.testTag("vault_lock_exit_button")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = "Lock vault and exit", tint = VaultGlow)
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(90.dp)
                                    .shadow(18.dp, RoundedCornerShape(22.dp), ambientColor = VaultGlow, spotColor = VaultGlow)
                                    .clip(RoundedCornerShape(22.dp))
                                    .border(2.dp, Brush.linearGradient(listOf(VaultGlow, VaultPrimary)), RoundedCornerShape(22.dp))
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_private_vault),
                                    contentDescription = "Private Vault Logo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Secure Your Files",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "AES-256-GCM • Keystore Active • ${formatVaultBytes(breakdown.totalEncryptedBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultGlow
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onInteraction()
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VaultPrimary, contentColor = Color.White),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(1.dp, VaultGlow.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Media", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onInteraction()
                                        documentPickerLauncher.launch(arrayOf("*/*"))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("vault_import_documents_button")
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, tint = VaultGlow, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Documents", color = VaultGlow, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Encryption & Storage Breakdown Card
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        color = Color(0xFF041A46).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, VaultPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = VaultGlow, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Hardware-Backed Encryption", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Text(
                                        "Photos ${formatVaultBytes(breakdown.photoBytes)} • Videos ${formatVaultBytes(breakdown.videoBytes)} • Docs ${formatVaultBytes(breakdown.documentBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                            }
                            Text("${items.size} items", style = MaterialTheme.typography.labelMedium, color = VaultGlow)
                        }
                    }
                }

                // 2x2 Blue Neon Category Grid (Photos, Videos, Documents, All Files)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VaultCategoryCard(
                                icon = Icons.Default.PhotoLibrary,
                                title = "Photos",
                                countText = "${breakdown.photoCount}",
                                isSelected = mediaFilter == VaultMediaFilter.PHOTOS,
                                onClick = {
                                    onInteraction()
                                    mediaFilter = if (mediaFilter == VaultMediaFilter.PHOTOS) VaultMediaFilter.ALL else VaultMediaFilter.PHOTOS
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VaultCategoryCard(
                                icon = Icons.Default.VideoLibrary,
                                title = "Videos",
                                countText = "${breakdown.videoCount}",
                                isSelected = mediaFilter == VaultMediaFilter.VIDEOS,
                                onClick = {
                                    onInteraction()
                                    mediaFilter = if (mediaFilter == VaultMediaFilter.VIDEOS) VaultMediaFilter.ALL else VaultMediaFilter.VIDEOS
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VaultCategoryCard(
                                icon = Icons.Default.Description,
                                title = "Documents",
                                countText = "${breakdown.documentCount}",
                                isSelected = mediaFilter == VaultMediaFilter.DOCUMENTS,
                                onClick = {
                                    onInteraction()
                                    mediaFilter = if (mediaFilter == VaultMediaFilter.DOCUMENTS) VaultMediaFilter.ALL else VaultMediaFilter.DOCUMENTS
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VaultCategoryCard(
                                icon = Icons.Default.Folder,
                                title = "All Files",
                                countText = "${items.size}",
                                isSelected = mediaFilter == VaultMediaFilter.ALL && selectedAlbumId == null,
                                onClick = {
                                    onInteraction()
                                    mediaFilter = VaultMediaFilter.ALL
                                    selectedAlbumId = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Multi-select action bar OR Search bar + Album/Folder Chips
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedIds.isNotEmpty()) {
                            Surface(
                                color = VaultPrimary.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, VaultGlow, RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${selectedIds.size} selected", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Row {
                                        IconButton(
                                            onClick = {
                                                itemsToMove = items.filter { it.id in selectedIds }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Move to album", tint = VaultGlow)
                                        }
                                        IconButton(
                                            onClick = {
                                                val target = items.filter { it.id in selectedIds }
                                                scope.launch {
                                                    vaultManager.deleteItemsSecurely(target)
                                                    selectedIds = emptySet()
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = CrimsonAlert)
                                        }
                                        IconButton(onClick = { selectedIds = emptySet() }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { q ->
                                    searchQuery = q
                                    onInteraction()
                                    if (settings.vpnHiddenTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE &&
                                        q.trim() == settings.vpnHiddenCode.trim()
                                    ) {
                                        searchQuery = ""
                                        onHiddenNextLayerActivated()
                                    }
                                },
                                placeholder = { Text("Search private photos, videos, documents...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VaultGlow) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_search_input")
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedAlbumId == null,
                                    onClick = { selectedAlbumId = null },
                                    label = { Text("All Folders") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VaultPrimary.copy(alpha = 0.45f),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            items(albums, key = { it.id }) { album ->
                                FilterChip(
                                    selected = selectedAlbumId == album.id,
                                    onClick = { selectedAlbumId = album.id },
                                    label = { Text(album.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VaultPrimary.copy(alpha = 0.45f),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            item {
                                IconButton(onClick = { showNewAlbumDialog = true }) {
                                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New folder or album", tint = VaultGlow)
                                }
                            }
                        }

                        if (isImporting) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VaultGlow)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Encrypting with Android Keystore AES-256-GCM...", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Encrypted Files", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Text("${filteredItems.size} item(s)", style = MaterialTheme.typography.labelMedium, color = VaultGlow)
                        }
                    }
                }

                if (filteredItems.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF05183F).copy(alpha = 0.85f)),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, VaultPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = VaultGlow, modifier = Modifier.size(44.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No Encrypted Items Here", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "Import photos, videos, or private documents to lock them in local AES-256-GCM storage.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        var thumbBmp by remember(item.id) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(item.id) {
                            if (item.mediaType != "DOCUMENT") {
                                thumbBmp = vaultManager.decryptThumbnail(item)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF061B47))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) VaultGlow else VaultPrimary.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        onInteraction()
                                        if (selectedIds.isNotEmpty()) {
                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                        } else when (item.mediaType) {
                                            "VIDEO" -> previewVideoItem = item
                                            "DOCUMENT" -> previewDocumentItem = item
                                            else -> previewPhotoItem = item
                                        }
                                    },
                                    onLongClick = {
                                        onInteraction()
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    }
                                )
                        ) {
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp!!.asImageBitmap(),
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        when (item.mediaType) {
                                            "VIDEO" -> Icons.Default.VideoFile
                                            "DOCUMENT" -> Icons.Default.Description
                                            else -> Icons.Default.Lock
                                        },
                                        contentDescription = item.title,
                                        tint = VaultGlow,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            if (item.mediaType == "VIDEO") {
                                Icon(
                                    Icons.Default.PlayCircleFilled,
                                    contentDescription = "Play encrypted video",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(34.dp)
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = VaultGlow,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                )
                            }

                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Import Type Chooser Dialog (FAB)
    if (showImportChooserDialog) {
        AlertDialog(
            onDismissRequest = { showImportChooserDialog = false },
            title = { Text("Encrypt Into Private Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showImportChooserDialog = false
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultPrimary)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Photos & Videos")
                    }
                    OutlinedButton(
                        onClick = {
                            showImportChooserDialog = false
                            documentPickerLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = VaultGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Private Documents", color = VaultGlow)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportChooserDialog = false }) { Text("Close") }
            }
        )
    }

    // Confirm original deletion ONLY AFTER encrypted copy was verified
    if (pendingOriginalDeleteUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        AlertDialog(
            onDismissRequest = { pendingOriginalDeleteUris = emptyList() },
            title = { Text("Delete Original Files?") },
            text = {
                Text(
                    "Encrypted copies are verified inside your Private Vault. Would you like to remove the original unencrypted files from device gallery?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        runCatching {
                            val req = MediaStore.createDeleteRequest(
                                context.contentResolver,
                                pendingOriginalDeleteUris
                            )
                            deleteOriginalLauncher.launch(
                                IntentSenderRequest.Builder(req.intentSender).build()
                            )
                        }.onFailure {
                            pendingOriginalDeleteUris = emptyList()
                        }
                    }
                ) { Text("Remove Originals") }
            },
            dismissButton = {
                TextButton(onClick = { pendingOriginalDeleteUris = emptyList() }) {
                    Text("Keep Originals")
                }
            }
        )
    }

    // Decrypted In-Memory Photo Viewer
    if (previewPhotoItem != null) {
        val item = previewPhotoItem!!
        var photoBmp by remember(item.id) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(item.id) {
            val bytes = vaultManager.decryptPhotoBytes(item)
            if (bytes != null) {
                photoBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
        Dialog(
            onDismissRequest = { previewPhotoItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .padding(16.dp)
            ) {
                if (photoBmp != null) {
                    Image(
                        bitmap = photoBmp!!.asImageBitmap(),
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = VaultGlow)
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = { itemsToMove = listOf(item) }) {
                        Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Move folder", tint = VaultGlow)
                    }
                    IconButton(onClick = { itemToRename = item }) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", tint = Color.White)
                    }
                    IconButton(onClick = {
                        itemToExport = item
                        exportDocLauncher.launch(item.title)
                    }) {
                        Icon(Icons.Default.Download, contentDescription = "Export decrypted", tint = VaultSecondary)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            vaultManager.deleteItemsSecurely(listOf(item))
                            previewPhotoItem = null
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert)
                    }
                    IconButton(onClick = { previewPhotoItem = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
        }
    }

    // Encrypted Video Player Dialog
    if (previewVideoItem != null) {
        val item = previewVideoItem!!
        var tempFile by remember(item.id) { mutableStateOf<File?>(null) }
        LaunchedEffect(item.id) {
            tempFile = vaultManager.prepareTempVideoFile(item)
        }
        DisposableEffect(item.id) {
            onDispose {
                vaultManager.purgeTempDecryptedFiles()
            }
        }
        Dialog(
            onDismissRequest = {
                vaultManager.purgeTempDecryptedFiles()
                previewVideoItem = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
            ) {
                val f = tempFile
                if (f != null && f.exists()) {
                    val exoPlayer = remember(f.absolutePath) {
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(Uri.fromFile(f)))
                            prepare()
                            playWhenReady = true
                        }
                    }
                    DisposableEffect(exoPlayer) {
                        onDispose {
                            exoPlayer.release()
                            vaultManager.purgeTempDecryptedFiles()
                        }
                    }
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply { player = exoPlayer }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = VaultGlow)
                }

                IconButton(
                    onClick = {
                        vaultManager.purgeTempDecryptedFiles()
                        previewVideoItem = null
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 28.dp, end = 16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close video", tint = Color.White)
                }
            }
        }
    }

    // Decrypted In-Memory Document Viewer
    if (previewDocumentItem != null) {
        val item = previewDocumentItem!!
        var docPreview by remember(item.id) { mutableStateOf<VaultDocumentPreview?>(null) }
        LaunchedEffect(item.id) {
            docPreview = vaultManager.decryptDocumentPreview(item)
        }
        AlertDialog(
            onDismissRequest = { previewDocumentItem = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = VaultGlow)
                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            text = {
                val p = docPreview
                if (p == null) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = VaultGlow)
                    }
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("MIME: ${p.mimeType}", style = MaterialTheme.typography.labelMedium)
                        Text("Decrypted Size: ${formatVaultBytes(p.decryptedSizeBytes)}", style = MaterialTheme.typography.labelMedium)
                        Text("SHA-256 Digest: ${p.sha256Short}...", style = MaterialTheme.typography.labelSmall, color = VaultGlow)
                        if (p.isTextReadable && !p.textSnippet.isNullOrBlank()) {
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = p.textSnippet,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Text(
                                "Binary/PDF document decrypted in memory. Use Export below to save an unencrypted copy externally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { itemsToMove = listOf(item) }) { Text("Move") }
                    TextButton(onClick = { itemToRename = item }) { Text("Rename") }
                    Button(
                        onClick = {
                            itemToExport = item
                            exportDocLauncher.launch(item.title)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VaultPrimary)
                    ) { Text("Export") }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            vaultManager.deleteItemsSecurely(listOf(item))
                            previewDocumentItem = null
                        }
                    }) { Text("Delete", color = CrimsonAlert) }
                    TextButton(onClick = { previewDocumentItem = null }) { Text("Close") }
                }
            }
        )
    }

    if (itemsToMove.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { itemsToMove = emptyList() },
            title = { Text("Move ${itemsToMove.size} Item(s) to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    albums.forEach { album ->
                        OutlinedButton(
                            onClick = {
                                val moving = itemsToMove
                                scope.launch {
                                    vaultManager.moveItemsToAlbum(moving, album.id)
                                    selectedIds = emptySet()
                                }
                                itemsToMove = emptyList()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = VaultGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(album.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { itemsToMove = emptyList() }) { Text("Cancel") }
            }
        )
    }

    if (itemToRename != null) {
        var newName by remember(itemToRename) { mutableStateOf(itemToRename!!.title) }
        AlertDialog(
            onDismissRequest = { itemToRename = null },
            title = { Text("Rename Vault Item") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Title") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = itemToRename!!
                    scope.launch { vaultManager.renameItem(target, newName) }
                    itemToRename = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { itemToRename = null }) { Text("Cancel") }
            }
        )
    }

    if (showNewAlbumDialog) {
        var albumName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewAlbumDialog = false },
            title = { Text("Create Private Folder") },
            text = {
                OutlinedTextField(
                    value = albumName,
                    onValueChange = { albumName = it },
                    label = { Text("Folder Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (albumName.isNotBlank()) {
                        scope.launch { vaultManager.createAlbum(albumName) }
                        showNewAlbumDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewAlbumDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBackupDialog) {
        VaultBackupDialog(
            backupManager = backupManager,
            onDismiss = { showBackupDialog = false }
        )
    }

    if (showVaultSettingsDialog) {
        VaultSecuritySettingsDialog(
            settings = settings,
            settingsStore = settingsStore,
            onUpdatePin = onUpdatePin,
            onHiddenAuditActivated = {
                showVaultSettingsDialog = false
                onHiddenNextLayerActivated()
            },
            onDismiss = { showVaultSettingsDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultSecuritySettingsDialog(
    settings: SeptisSettings,
    settingsStore: SeptisSettingsStore,
    onUpdatePin: (String) -> Unit,
    onHiddenAuditActivated: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var showChangePin by remember { mutableStateOf(false) }
    var tapCounter by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var auditCodeDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = VaultGlow)
                Text("Vault Security Settings")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lock on Background", style = MaterialTheme.typography.titleSmall)
                        Text("Immediately relock vault when leaving app", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = settings.lockOnBackground,
                        onCheckedChange = {
                            scope.launch { settingsStore.setVaultSecurity(settings.vaultInactivityTimeoutSec, it, settings.flagSecureEnabled) }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Protect Recents Snapshot", style = MaterialTheme.typography.titleSmall)
                        Text("Block screenshots with Android FLAG_SECURE", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = settings.flagSecureEnabled,
                        onCheckedChange = {
                            scope.launch { settingsStore.setVaultSecurity(settings.vaultInactivityTimeoutSec, settings.lockOnBackground, it) }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Launch Face Lock", style = MaterialTheme.typography.titleSmall)
                        Text("Verify identity on app startup", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = settings.requireLaunchFaceAuth,
                        onCheckedChange = { scope.launch { settingsStore.setRequireLaunchFaceAuth(it) } }
                    )
                }

                Text("Inactivity Auto-Lock", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "30s", 120 to "2m", 300 to "5m").forEach { (sec, lbl) ->
                        FilterChip(
                            selected = settings.vaultInactivityTimeoutSec == sec,
                            onClick = {
                                scope.launch { settingsStore.setVaultSecurity(sec, settings.lockOnBackground, settings.flagSecureEnabled) }
                            },
                            label = { Text(lbl) }
                        )
                    }
                }

                OutlinedButton(onClick = { showChangePin = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Change Owner PIN / Password")
                }

                if (settings.vpnHiddenTriggerMode == SecretTriggerMode.SEARCH_SECRET_CODE) {
                    OutlinedTextField(
                        value = auditCodeDraft,
                        onValueChange = { code ->
                            auditCodeDraft = code
                            if (code.trim() == settings.vpnHiddenCode.trim()) {
                                auditCodeDraft = ""
                                onHiddenAuditActivated()
                            }
                        },
                        label = { Text("Integrity Audit Reference") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_hidden_code_input")
                    )
                }

                // Discreet concealed entry inside Vault Security Settings (zero VPN labels)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                if (settings.vpnHiddenTriggerMode == SecretTriggerMode.HEADER_TAP_SEQUENCE) {
                                    val now = System.currentTimeMillis()
                                    tapCounter = if (now - lastTapMs < 1500L) tapCounter + 1 else 1
                                    lastTapMs = now
                                    if (tapCounter >= settings.vpnHiddenTapCount) {
                                        tapCounter = 0
                                        onHiddenAuditActivated()
                                    }
                                }
                            },
                            onLongClick = {
                                if (settings.vpnHiddenTriggerMode == SecretTriggerMode.LONG_PRESS_CREST) {
                                    onHiddenAuditActivated()
                                }
                            }
                        )
                        .testTag("vault_hidden_audit_entry")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Storage Integrity Audit", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Keystore AES-256-GCM • Local Encrypted Index v1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )

    if (showChangePin) {
        var p1 by remember { mutableStateOf("") }
        var p2 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePin = false },
            title = { Text("Update Owner PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = p1, onValueChange = { p1 = it }, label = { Text("New PIN (min 4)") }, singleLine = true)
                    OutlinedTextField(value = p2, onValueChange = { p2 = it }, label = { Text("Confirm PIN") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = p1.length >= 4 && p1 == p2,
                    onClick = {
                        onUpdatePin(p1)
                        showChangePin = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePin = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VaultCategoryCard(
    icon: ImageVector,
    title: String,
    countText: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .border(
                width = if (isSelected) 1.8.dp else 1.dp,
                color = if (isSelected) VaultGlow else VaultPrimary.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF0A2A6A) else Color(0xFF051842).copy(alpha = 0.9f)
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = title, tint = VaultGlow, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(countText, style = MaterialTheme.typography.labelMedium, color = VaultSecondary)
        }
    }
}

@Composable
fun VaultBackupDialog(
    backupManager: BackupManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var includeVault by remember { mutableStateOf(true) }
    var includeKeys by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && passphrase.length >= 4) {
            scope.launch {
                runCatching {
                    backupManager.exportBackupToUri(uri, passphrase, includeKeys, includeVault)
                }.onSuccess {
                    Toast.makeText(context, "Encrypted backup exported", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }.onFailure {
                    Toast.makeText(context, "Backup failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && passphrase.isNotEmpty()) {
            scope.launch {
                runCatching {
                    backupManager.restoreBackupFromUri(uri, passphrase)
                }.onSuccess { sum ->
                    Toast.makeText(
                        context,
                        "Restored ${sum.serversRestored} servers, ${sum.vaultFilesRestored} vault files",
                        Toast.LENGTH_LONG
                    ).show()
                    onDismiss()
                }.onFailure {
                    Toast.makeText(context, "Restore failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Encrypted Backup & Restore") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Backups are AES-256-GCM encrypted with your chosen passphrase.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup Passphrase (min 4 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Vault Files", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeVault, onCheckedChange = { includeVault = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Private Keys", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeKeys, onCheckedChange = { includeKeys = it })
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = passphrase.length >= 4,
                    onClick = { restoreLauncher.launch(arrayOf("*/*")) }
                ) { Text("Restore") }
                Button(
                    enabled = passphrase.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = VaultPrimary, contentColor = Color.White),
                    onClick = { exportLauncher.launch("septis_backup_${System.currentTimeMillis()}.septisbackup") }
                ) { Text("Export") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun formatVaultBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
        else -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
