package com.example.tuneatlas.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.tuneatlas.data.local.db.AlbumEntity
import com.example.tuneatlas.data.local.db.ArtistEntity
import com.example.tuneatlas.data.local.db.PlaylistEntity
import com.example.tuneatlas.data.local.db.SafFolderEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.scanner.ScanProgressState
import com.example.tuneatlas.domain.model.AudioFormat
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import com.example.tuneatlas.ui.components.FormatTagBadge
import com.example.tuneatlas.ui.components.HealthScoreBadge
import com.example.tuneatlas.ui.components.RtlAwareText
import com.example.tuneatlas.ui.components.TrackArtwork
import com.example.tuneatlas.ui.viewmodel.LibrarySubTab
import com.example.tuneatlas.ui.viewmodel.TrackSortOrder
import kotlin.math.roundToInt

@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    albums: List<AlbumEntity>,
    artists: List<ArtistEntity>,
    safFolders: List<SafFolderEntity>,
    playlists: List<PlaylistEntity>,
    scanState: ScanProgressState,
    averageHealthScore: Float?,
    searchQuery: String,
    selectedFormat: AudioFormat?,
    sortOrder: TrackSortOrder,
    subTab: LibrarySubTab,
    favoritesOnly: Boolean,
    currentPlayingTrackId: Long?,
    onSearchChange: (String) -> Unit,
    onSelectFormat: (AudioFormat?) -> Unit,
    onSelectSortOrder: (TrackSortOrder) -> Unit,
    onSelectSubTab: (LibrarySubTab) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onScanDevice: () -> Unit,
    onPickSafFolder: () -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onOpenTrackEditor: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistTargetTrack by remember { mutableStateOf<TrackEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Hero Studio Header
        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(R.drawable.img_hero_studio),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE60B0F14),
                                    Color(0xB30B0F14),
                                    Color(0x770B0F14)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6DCE5)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            val scoreText = averageHealthScore?.roundToInt()?.let { score ->
                                stringResource(R.string.library_stats_health, tracks.size, score)
                            } ?: stringResource(R.string.library_stats_ready, tracks.size)
                            Text(
                                text = scoreText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onScanDevice,
                            enabled = !scanState.isScanning,
                            modifier = Modifier.testTag("scan_library_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (scanState.isScanning) stringResource(R.string.library_scanning)
                                else stringResource(R.string.library_scan_device)
                            )
                        }
                        OutlinedButton(
                            onClick = onPickSafFolder,
                            modifier = Modifier.testTag("add_saf_folder_button")
                        ) {
                            Icon(
                                Icons.Filled.CreateNewFolder,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.library_add_folder_sd), color = Color.White)
                        }
                    }

                    if (scanState.isScanning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        val phaseText = if (scanState.phaseArg != null) {
                            stringResource(scanState.phaseRes, scanState.phaseArg)
                        } else {
                            stringResource(scanState.phaseRes)
                        }
                        Text(
                            text = stringResource(R.string.library_scan_progress, phaseText, scanState.scannedCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD6DCE5),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // Search & Sort Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.library_clear_search))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_search_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box {
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.testTag("library_sort_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.library_sort_order))
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    TrackSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(order.labelRes),
                                    fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onSelectSortOrder(order)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Sub-Tabs
        ScrollableTabRow(
            selectedTabIndex = LibrarySubTab.entries.indexOf(subTab),
            edgePadding = 16.dp,
            containerColor = Color.Transparent,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            LibrarySubTab.entries.forEach { tab ->
                Tab(
                    selected = tab == subTab,
                    onClick = { onSelectSubTab(tab) },
                    text = { Text(stringResource(tab.labelRes)) },
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (subTab) {
            LibrarySubTab.TRACKS -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = onToggleFavoritesOnly,
                            label = { Text(stringResource(R.string.library_filter_favorites)) },
                            leadingIcon = {
                                Icon(
                                    if (favoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFormat == null,
                            onClick = { onSelectFormat(null) },
                            label = { Text(stringResource(R.string.library_filter_all_formats)) }
                        )
                    }
                    val formats = listOf(
                        AudioFormat.MP3, AudioFormat.FLAC, AudioFormat.WAV, AudioFormat.M4A,
                        AudioFormat.AAC, AudioFormat.OGG, AudioFormat.OPUS, AudioFormat.WMA,
                        AudioFormat.ALAC, AudioFormat.AIFF
                    )
                    items(formats) { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { onSelectFormat(if (selectedFormat == fmt) null else fmt) },
                            label = { Text(fmt.displayName) }
                        )
                    }
                }

                if (tracks.isEmpty()) {
                    EmptyLibraryState(onScanDevice = onScanDevice, onPickSafFolder = onPickSafFolder)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            TrackRowCard(
                                track = track,
                                isPlayingCurrent = track.id == currentPlayingTrackId,
                                onPlay = { onPlayTrack(track, tracks) },
                                onEdit = { onOpenTrackEditor(track.id) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { playlistTargetTrack = track }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(80.dp)) }
                    }
                }
            }

            LibrarySubTab.ALBUMS -> {
                if (albums.isEmpty()) {
                    EmptyLibraryState(onScanDevice = onScanDevice, onPickSafFolder = onPickSafFolder)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(156.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(albums, key = { it.id }) { album ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val albumTracks = tracks.filter {
                                            TextAndHealthUtils.normalizePersianAndUnicode(it.album) ==
                                                TextAndHealthUtils.normalizePersianAndUnicode(album.title)
                                        }
                                        albumTracks.firstOrNull()?.let { onPlayTrack(it, albumTracks) }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    TrackArtwork(
                                        artworkUri = album.localArtworkUri ?: album.coverArtUrl,
                                        contentDescription = album.title,
                                        size = 140.dp,
                                        cornerRadius = 14.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    RtlAwareText(
                                        text = album.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    RtlAwareText(
                                        text = stringResource(R.string.library_album_meta, album.artistName, album.trackCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibrarySubTab.ARTISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(artists, key = { it.id }) { artist ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSearchChange(artist.name)
                                    onSelectSubTab(LibrarySubTab.TRACKS)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    RtlAwareText(
                                        text = artist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.library_artist_meta, artist.albumCount, artist.trackCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibrarySubTab.FOLDERS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Button(
                            onClick = onPickSafFolder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.library_link_saf_folder))
                        }
                    }
                    if (safFolders.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.library_no_saf_folders),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(safFolders, key = { it.id }) { folder ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.displayName,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = stringResource(R.string.library_saf_folder_tracks, folder.trackCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onRemoveSafFolder(folder.treeUri) }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = stringResource(R.string.library_unlink_folder)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibrarySubTab.PLAYLISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Button(
                            onClick = { showCreatePlaylistDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_playlist_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.library_new_playlist))
                        }
                    }
                    items(playlists, key = { it.id }) { playlist ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Album,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    RtlAwareText(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = playlist.description.ifBlank { stringResource(R.string.library_playlist_subtitle) },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text(stringResource(R.string.library_create_playlist_title)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.library_playlist_name_label)) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreatePlaylist(name)
                    showCreatePlaylistDialog = false
                }) { Text(stringResource(R.string.library_create_button)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    playlistTargetTrack?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistTargetTrack = null },
            title = { Text(stringResource(R.string.library_add_to_playlist_title)) },
            text = {
                if (playlists.isEmpty()) {
                    Text(stringResource(R.string.library_no_playlists_hint))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { pl ->
                            OutlinedButton(
                                onClick = {
                                    onAddTrackToPlaylist(pl.id, target.id)
                                    playlistTargetTrack = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(pl.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { playlistTargetTrack = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

@Composable
private fun TrackRowCard(
    track: TrackEntity,
    isPlayingCurrent: Boolean,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isPlayingCurrent) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    size = 54.dp,
                    cornerRadius = 12.dp
                )
                if (isPlayingCurrent) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.track_currently_playing),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                RtlAwareText(
                    text = track.title.ifBlank { track.fileName },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val artistLabel = track.artist.ifBlank { stringResource(R.string.unknown_artist) }
                val albumLabel = track.album.ifBlank { stringResource(R.string.no_album) }
                RtlAwareText(
                    text = "$artistLabel • $albumLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FormatTagBadge(track.extension)
                    HealthScoreBadge(track.healthScore)
                    Text(
                        text = TextAndHealthUtils.formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(R.string.track_favorite_desc),
                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onAddToPlaylist) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = stringResource(R.string.track_add_playlist_desc)
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_track_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.track_edit_tags_desc)
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    onScanDevice: () -> Unit,
    onPickSafFolder: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.img_empty_library),
            contentDescription = stringResource(R.string.library_empty_art_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(170.dp)
                .clip(RoundedCornerShape(20.dp))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.library_empty_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.library_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onScanDevice) { Text(stringResource(R.string.library_empty_scan_btn)) }
            OutlinedButton(onClick = onPickSafFolder) { Text(stringResource(R.string.library_empty_pick_btn)) }
        }
    }
}
