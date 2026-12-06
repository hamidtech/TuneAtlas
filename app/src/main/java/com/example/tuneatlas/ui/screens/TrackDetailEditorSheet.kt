package com.example.tuneatlas.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.tags.TagUpdateRequest
import com.example.tuneatlas.domain.model.AudioFormat
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import com.example.tuneatlas.ui.components.FormatTagBadge
import com.example.tuneatlas.ui.components.HealthScoreBadge
import com.example.tuneatlas.ui.components.TrackArtwork

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackDetailEditorScreen(
    track: TrackEntity,
    isLookupBusy: Boolean,
    onBack: () -> Unit,
    onSaveTags: (Long, TagUpdateRequest) -> Unit,
    onRenameFile: (Long, String) -> Unit,
    onLookupMetadata: (Long, Boolean) -> Unit
) {
    var title by remember(track.id, track.title) { mutableStateOf(track.title) }
    var artist by remember(track.id, track.artist) { mutableStateOf(track.artist) }
    var album by remember(track.id, track.album) { mutableStateOf(track.album) }
    var albumArtist by remember(track.id, track.albumArtist) { mutableStateOf(track.albumArtist) }
    var trackNumber by remember(track.id, track.trackNumber) { mutableStateOf(track.trackNumber?.toString() ?: "") }
    var discNumber by remember(track.id, track.discNumber) { mutableStateOf(track.discNumber?.toString() ?: "") }
    var year by remember(track.id, track.year) { mutableStateOf(track.year?.toString() ?: "") }
    var genre by remember(track.id, track.genre) { mutableStateOf(track.genre) }
    var comment by remember(track.id, track.comment) { mutableStateOf(track.comment) }
    var lyrics by remember(track.id, track.lyrics) { mutableStateOf(track.lyrics) }
    var customArtUri by remember(track.id, track.artworkUri) { mutableStateOf(track.artworkUri) }
    var renameDraft by remember(track.id, track.fileName) {
        mutableStateOf(track.fileName.substringBeforeLast('.'))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            customArtUri = uri.toString()
        }
    }

    val format = remember(track.extension) { AudioFormat.fromExtension(track.extension) }
    val issues = remember(track.healthIssuesCsv) { TextAndHealthUtils.parseIssuesCsv(track.healthIssuesCsv) }
    val issueLabels = issues.map { stringResource(it.labelRes) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.editor_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            onSaveTags(
                                track.id,
                                TagUpdateRequest(
                                    title = title,
                                    artist = artist,
                                    album = album,
                                    albumArtist = albumArtist,
                                    trackNumber = trackNumber.toIntOrNull(),
                                    discNumber = discNumber.toIntOrNull(),
                                    year = year.toIntOrNull(),
                                    genre = genre,
                                    comment = comment,
                                    lyrics = lyrics,
                                    artworkUri = customArtUri
                                )
                            )
                        },
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("save_tags_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    TrackArtwork(
                        artworkUri = customArtUri,
                        contentDescription = stringResource(R.string.editor_cover_art_desc),
                        size = 86.dp,
                        cornerRadius = 14.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormatTagBadge(track.extension)
                            HealthScoreBadge(track.healthScore)
                        }
                        Text(
                            text = stringResource(
                                R.string.editor_tech_summary,
                                track.bitrateKbps,
                                track.sampleRateHz,
                                TextAndHealthUtils.formatFileSize(track.fileSizeBytes)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_cover_art_button")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.editor_choose_cover_art))
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onLookupMetadata(track.id, false) },
                    enabled = !isLookupBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lookup_musicbrainz_button")
                ) {
                    if (isLookupBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.FindInPage, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.health_lookup_free_dbs))
                }
                OutlinedButton(
                    onClick = { onLookupMetadata(track.id, true) },
                    enabled = !isLookupBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lookup_ai_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.editor_ai_normalize))
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.editor_field_title)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text(stringResource(R.string.editor_field_artist)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text(stringResource(R.string.editor_field_album)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = albumArtist,
                onValueChange = { albumArtist = it },
                label = { Text(stringResource(R.string.editor_field_album_artist)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = trackNumber,
                    onValueChange = { trackNumber = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.editor_field_track_num)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = discNumber,
                    onValueChange = { discNumber = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.editor_field_disc_num)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.editor_field_year)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = genre,
                onValueChange = { genre = it },
                label = { Text(stringResource(R.string.editor_field_genre)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text(stringResource(R.string.editor_field_comment)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = lyrics,
                onValueChange = { lyrics = it },
                label = { Text(stringResource(R.string.editor_field_lyrics)) },
                minLines = 4,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.editor_file_info_title), style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.editor_file_info_meta,
                            format.tagStandard,
                            track.sourceOrigin,
                            track.filePath
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (issueLabels.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.editor_health_checks, issueLabels.joinToString(", ")),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = renameDraft,
                            onValueChange = { renameDraft = it },
                            label = { Text(stringResource(R.string.editor_filename_label, track.extension)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { onRenameFile(track.id, renameDraft) }) {
                            Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_rename))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
