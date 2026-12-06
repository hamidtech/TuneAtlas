package com.example.tuneatlas.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.tuneatlas.data.local.db.DuplicateGroupEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.domain.model.DuplicateMatchType
import com.example.tuneatlas.domain.model.OrganizePreviewItem
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import com.example.tuneatlas.ui.components.HealthScoreBadge
import com.example.tuneatlas.ui.components.RtlAwareText
import com.example.ui.theme.HealthAlert
import com.example.ui.theme.HealthGood
import com.example.ui.theme.HealthWarn
import kotlin.math.roundToInt

@Composable
fun HealthAndToolsScreen(
    allTracks: List<TrackEntity>,
    tracksWithIssues: List<TrackEntity>,
    duplicateGroups: List<DuplicateGroupEntity>,
    averageHealthScore: Float?,
    organizeTemplate: String,
    organizePreviews: List<OrganizePreviewItem>,
    busyTrackLookupId: Long?,
    exportedJsonText: String?,
    onLookupTrack: (Long, Boolean) -> Unit,
    onOpenEditor: (Long) -> Unit,
    onQuarantineDuplicate: (Long, Long) -> Unit,
    onUpdateOrganizeTemplate: (String) -> Unit,
    onPreviewOrganize: (String) -> Unit,
    onExecuteOrganize: () -> Unit,
    onExportJson: (Boolean) -> Unit,
    onDismissExportedJson: () -> Unit,
    onImportJsonPatches: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedToolTab by remember { mutableIntStateOf(0) }
    var templateDraft by remember(organizeTemplate) { mutableStateOf(organizeTemplate) }
    var importJsonDraft by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedToolTab,
            edgePadding = 16.dp,
            containerColor = Color.Transparent
        ) {
            Tab(
                selected = selectedToolTab == 0,
                onClick = { selectedToolTab = 0 },
                text = { Text(stringResource(R.string.tools_tab_health)) },
                icon = { Icon(Icons.Filled.HealthAndSafety, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tools_tab_health")
            )
            Tab(
                selected = selectedToolTab == 1,
                onClick = { selectedToolTab = 1 },
                text = { Text(stringResource(R.string.tools_tab_duplicates, duplicateGroups.size)) },
                icon = { Icon(Icons.Filled.FolderCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tools_tab_duplicates")
            )
            Tab(
                selected = selectedToolTab == 2,
                onClick = { selectedToolTab = 2 },
                text = { Text(stringResource(R.string.tools_tab_organizer)) },
                icon = { Icon(Icons.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tools_tab_organizer")
            )
            Tab(
                selected = selectedToolTab == 3,
                onClick = { selectedToolTab = 3 },
                text = { Text(stringResource(R.string.tools_tab_json)) },
                icon = { Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tools_tab_json")
            )
        }

        when (selectedToolTab) {
            0 -> HealthDashboardTab(
                allTracks = allTracks,
                tracksWithIssues = tracksWithIssues,
                averageHealthScore = averageHealthScore,
                busyTrackLookupId = busyTrackLookupId,
                onLookupTrack = onLookupTrack,
                onOpenEditor = onOpenEditor
            )

            1 -> DuplicatesTab(
                allTracks = allTracks,
                duplicateGroups = duplicateGroups,
                onQuarantineDuplicate = onQuarantineDuplicate
            )

            2 -> OrganizerTab(
                templateDraft = templateDraft,
                onTemplateChange = { templateDraft = it },
                previews = organizePreviews,
                onPreview = {
                    onUpdateOrganizeTemplate(templateDraft)
                    onPreviewOrganize(templateDraft)
                },
                onExecute = onExecuteOrganize
            )

            3 -> JsonExchangeTab(
                importJsonDraft = importJsonDraft,
                onImportDraftChange = { importJsonDraft = it },
                onExportLowHealth = { onExportJson(true) },
                onExportAll = { onExportJson(false) },
                onImportPatches = {
                    onImportJsonPatches(importJsonDraft)
                    importJsonDraft = ""
                }
            )
        }
    }

    exportedJsonText?.let { json ->
        AlertDialog(
            onDismissRequest = onDismissExportedJson,
            title = { Text(stringResource(R.string.json_exported_dialog_title)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.json_exported_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = json,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 10,
                        textStyle = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(json))
                    onDismissExportedJson()
                }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.json_copy_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExportedJson) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

@Composable
private fun HealthDashboardTab(
    allTracks: List<TrackEntity>,
    tracksWithIssues: List<TrackEntity>,
    averageHealthScore: Float?,
    busyTrackLookupId: Long?,
    onLookupTrack: (Long, Boolean) -> Unit,
    onOpenEditor: (Long) -> Unit
) {
    val score = (averageHealthScore ?: 100f).roundToInt().coerceIn(0, 100)
    val missingArt = allTracks.count { !it.hasEmbeddedArt && it.artworkUri.isNullOrBlank() }
    val missingLyrics = allTracks.count { it.lyrics.isBlank() }
    val missingArtistOrAlbum = allTracks.count { it.artist.isBlank() || it.album.isBlank() }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(18.dp)
                ) {
                    val ringColor = when {
                        score >= 85 -> HealthGood
                        score >= 60 -> HealthWarn
                        else -> HealthAlert
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(88.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = ringColor.copy(alpha = 0.2f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = (score / 100f) * 360f,
                                useCenter = false,
                                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = stringResource(R.string.health_badge_percent, score),
                            style = MaterialTheme.typography.titleLarge,
                            color = ringColor
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.health_score_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.health_score_summary, allTracks.size, tracksWithIssues.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.health_breakdown, missingArt, missingLyrics, missingArtistOrAlbum),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        items(tracksWithIssues, key = { it.id }) { track ->
            val issues = TextAndHealthUtils.parseIssuesCsv(track.healthIssuesCsv)
            val issueLabels = issues.map { stringResource(it.labelRes) }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            RtlAwareText(
                                text = track.title.ifBlank { track.fileName },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = issueLabels.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HealthScoreBadge(track.healthScore)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onLookupTrack(track.id, false) },
                            enabled = busyTrackLookupId != track.id
                        ) {
                            if (busyTrackLookupId == track.id) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.FindInPage, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.health_lookup_free_dbs))
                        }
                        OutlinedButton(onClick = { onLookupTrack(track.id, true) }) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.health_lookup_ai_assist))
                        }
                        TextButton(onClick = { onOpenEditor(track.id) }) {
                            Text(stringResource(R.string.action_edit))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicatesTab(
    allTracks: List<TrackEntity>,
    duplicateGroups: List<DuplicateGroupEntity>,
    onQuarantineDuplicate: (Long, Long) -> Unit
) {
    val byId = remember(allTracks) { allTracks.associateBy { it.id } }

    if (duplicateGroups.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Text(
                text = stringResource(R.string.duplicates_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(duplicateGroups, key = { it.id }) { group ->
                val memberIds = group.memberTrackIdsCsv.split(",").mapNotNull { it.toLongOrNull() }
                val members = memberIds.mapNotNull { byId[it] }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val matchLabel = runCatching { DuplicateMatchType.valueOf(group.matchType) }
                                .map { stringResource(it.labelRes) }
                                .getOrDefault(group.matchType)
                            Text(
                                text = stringResource(
                                    R.string.duplicates_group_header,
                                    matchLabel,
                                    (group.confidence * 100).roundToInt()
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(
                                    R.string.duplicates_reclaimable,
                                    TextAndHealthUtils.formatFileSize(group.reclaimableBytes)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = HealthWarn
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        members.forEach { member ->
                            val isBest = member.id == group.primaryTrackId
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        RtlAwareText(
                                            text = member.fileName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.duplicates_member_meta,
                                                member.bitrateKbps,
                                                TextAndHealthUtils.formatFileSize(member.fileSizeBytes)
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isBest) {
                                        Text(
                                            text = stringResource(R.string.duplicates_keep_best),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HealthGood
                                        )
                                    } else {
                                        OutlinedButton(onClick = { onQuarantineDuplicate(group.id, member.id) }) {
                                            Text(stringResource(R.string.duplicates_archive))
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

@Composable
private fun OrganizerTab(
    templateDraft: String,
    onTemplateChange: (String) -> Unit,
    previews: List<OrganizePreviewItem>,
    onPreview: () -> Unit,
    onExecute: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.organizer_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.organizer_tokens_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = templateDraft,
                        onValueChange = onTemplateChange,
                        label = { Text(stringResource(R.string.organizer_template_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onPreview,
                            modifier = Modifier.testTag("preview_organize_button")
                        ) {
                            Text(stringResource(R.string.organizer_preview_btn))
                        }
                        if (previews.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onExecute,
                                modifier = Modifier.testTag("apply_organize_button")
                            ) {
                                Text(stringResource(R.string.organizer_apply_count, previews.count { !it.hasConflict }))
                            }
                        }
                    }
                }
            }
        }

        items(previews, key = { it.trackId }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.organizer_current_prefix, item.currentDisplayPath),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RtlAwareText(
                        text = "→ ${item.proposedRelativePath}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.hasConflict) HealthAlert else MaterialTheme.colorScheme.primary
                    )
                    if (item.hasConflict && item.conflictIndex > 0) {
                        Text(
                            text = stringResource(R.string.organizer_conflict_reason, item.conflictIndex),
                            style = MaterialTheme.typography.labelSmall,
                            color = HealthAlert
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JsonExchangeTab(
    importJsonDraft: String,
    onImportDraftChange: (String) -> Unit,
    onExportLowHealth: () -> Unit,
    onExportAll: () -> Unit,
    onImportPatches: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.json_studio_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.json_studio_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onExportLowHealth,
                            modifier = Modifier.testTag("export_issues_json_button")
                        ) {
                            Text(stringResource(R.string.json_export_low_health))
                        }
                        OutlinedButton(onClick = onExportAll) {
                            Text(stringResource(R.string.json_export_all))
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.json_import_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = importJsonDraft,
                        onValueChange = onImportDraftChange,
                        label = { Text(stringResource(R.string.json_import_label)) },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_json_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onImportPatches,
                        enabled = importJsonDraft.isNotBlank(),
                        modifier = Modifier.testTag("import_json_submit_button")
                    ) {
                        Text(stringResource(R.string.json_import_submit))
                    }
                }
            }
        }
    }
}
