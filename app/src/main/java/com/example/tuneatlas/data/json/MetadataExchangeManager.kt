package com.example.tuneatlas.data.json

import com.example.tuneatlas.data.local.db.ReviewSuggestionEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.domain.model.SuggestionSource
import com.example.tuneatlas.domain.model.SuggestionStatus
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class TuneAtlasExportBundle(
    val schema: String = "tuneatlas_export_v1",
    val exportedAt: Long = System.currentTimeMillis(),
    val instructions: String = "Return matching items in the same JSON structure with corrected title, artist, album, albumArtist, year, genre, trackNumber, and optional confidence (0.0-1.0) & rationale.",
    val tracks: List<ExportedTrackRecord>
)

@JsonClass(generateAdapter = true)
data class ExportedTrackRecord(
    val trackId: Long,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val trackNumber: Int? = null,
    val year: Int? = null,
    val genre: String = "",
    val durationMs: Long = 0L,
    val healthIssues: String = "",
    val confidence: Float? = null,
    val rationale: String? = null
)

class MetadataExchangeManager {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val bundleAdapter = moshi.adapter(TuneAtlasExportBundle::class.java).indent("  ")

    fun exportTracksToJson(tracks: List<TrackEntity>): String {
        val bundle = TuneAtlasExportBundle(
            tracks = tracks.map { t ->
                ExportedTrackRecord(
                    trackId = t.id,
                    fileName = t.fileName,
                    title = t.title,
                    artist = t.artist,
                    album = t.album,
                    albumArtist = t.albumArtist,
                    trackNumber = t.trackNumber,
                    year = t.year,
                    genre = t.genre,
                    durationMs = t.durationMs,
                    healthIssues = t.healthIssuesCsv
                )
            }
        )
        return bundleAdapter.toJson(bundle)
    }

    fun parseImportedPatches(
        rawJson: String,
        existingTracksById: Map<Long, TrackEntity>
    ): Result<List<ReviewSuggestionEntity>> = runCatching {
        val cleaned = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val bundle = bundleAdapter.fromJson(cleaned)
            ?: throw IllegalArgumentException("Invalid TuneAtlas JSON format.")

        bundle.tracks.mapNotNull { rec ->
            val current = existingTracksById[rec.trackId] ?: return@mapNotNull null
            ReviewSuggestionEntity(
                trackId = current.id,
                trackTitleSnapshot = current.title,
                trackArtistSnapshot = current.artist,
                sourceProvider = SuggestionSource.JSON_IMPORT.name,
                proposedTitle = rec.title.takeIf { it.isNotBlank() && it != current.title },
                proposedArtist = rec.artist.takeIf { it.isNotBlank() && it != current.artist },
                proposedAlbum = rec.album.takeIf { it.isNotBlank() && it != current.album },
                proposedAlbumArtist = rec.albumArtist.takeIf { it.isNotBlank() && it != current.albumArtist },
                proposedTrackNumber = rec.trackNumber?.takeIf { it != current.trackNumber },
                proposedYear = rec.year?.takeIf { it != current.year },
                proposedGenre = rec.genre.takeIf { it.isNotBlank() && it != current.genre },
                confidence = (rec.confidence ?: 0.88f).coerceIn(0f, 1f),
                rationale = rec.rationale ?: "Imported from structured TuneAtlas JSON patch",
                status = SuggestionStatus.PENDING.name,
                rawJson = cleaned.take(1000)
            )
        }
    }
}
