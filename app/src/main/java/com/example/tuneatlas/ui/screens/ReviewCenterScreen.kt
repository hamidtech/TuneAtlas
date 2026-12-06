package com.example.tuneatlas.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.tuneatlas.data.local.db.ReviewSuggestionEntity
import com.example.tuneatlas.domain.model.SuggestionSource
import com.example.tuneatlas.domain.model.SuggestionStatus
import com.example.tuneatlas.ui.components.RtlAwareText
import com.example.ui.theme.HealthGood
import com.example.ui.theme.HealthWarn
import kotlin.math.roundToInt

@Composable
fun ReviewCenterScreen(
    suggestions: List<ReviewSuggestionEntity>,
    onApproveAndApply: (Long) -> Unit,
    onReject: (Long) -> Unit,
    onClearRejected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pendingCount = suggestions.count { it.status == SuggestionStatus.PENDING.name }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column {
                Text(stringResource(R.string.review_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = stringResource(R.string.review_pending_subtitle, pendingCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (suggestions.any { it.status == SuggestionStatus.REJECTED.name }) {
                TextButton(onClick = onClearRejected) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.review_clear_rejected))
                }
            }
        }

        if (suggestions.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Text(
                    text = stringResource(R.string.review_empty),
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
                items(suggestions, key = { it.id }) { suggestion ->
                    val statusEnum = runCatching { SuggestionStatus.valueOf(suggestion.status) }
                        .getOrDefault(SuggestionStatus.PENDING)
                    val isPending = statusEnum == SuggestionStatus.PENDING

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val sourceLabel = runCatching { SuggestionSource.valueOf(suggestion.sourceProvider) }
                                    .map { stringResource(it.labelRes) }
                                    .getOrDefault(suggestion.sourceProvider)
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.review_source_confidence,
                                            sourceLabel,
                                            (suggestion.confidence * 100).roundToInt()
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(statusEnum.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (statusEnum == SuggestionStatus.APPLIED) HealthGood else HealthWarn
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            RtlAwareText(
                                text = stringResource(
                                    R.string.review_track_line,
                                    suggestion.trackTitleSnapshot,
                                    suggestion.trackArtistSnapshot.ifBlank { stringResource(R.string.unknown_artist) }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = suggestion.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            DiffRow(stringResource(R.string.review_diff_title), suggestion.proposedTitle)
                            DiffRow(stringResource(R.string.review_diff_artist), suggestion.proposedArtist)
                            DiffRow(stringResource(R.string.review_diff_album), suggestion.proposedAlbum)
                            DiffRow(stringResource(R.string.review_diff_album_artist), suggestion.proposedAlbumArtist)
                            DiffRow(stringResource(R.string.review_diff_year), suggestion.proposedYear?.toString())
                            DiffRow(stringResource(R.string.review_diff_genre), suggestion.proposedGenre)
                            DiffRow(
                                stringResource(R.string.review_diff_artwork),
                                suggestion.proposedArtworkUrl?.let { stringResource(R.string.review_artwork_ready) }
                            )
                            DiffRow(
                                stringResource(R.string.review_diff_lyrics),
                                suggestion.proposedLyrics?.let {
                                    stringResource(R.string.review_lyrics_lines, it.lines().size)
                                }
                            )

                            if (isPending) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onApproveAndApply(suggestion.id) },
                                        modifier = Modifier.testTag("approve_suggestion_${suggestion.id}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.review_approve_apply))
                                    }
                                    OutlinedButton(
                                        onClick = { onReject(suggestion.id) },
                                        modifier = Modifier.testTag("reject_suggestion_${suggestion.id}")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.review_reject))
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
private fun DiffRow(label: String, proposed: String?) {
    if (proposed.isNullOrBlank()) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp)
        )
        RtlAwareText(
            text = proposed,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
    }
}
