package com.example.tuneatlas.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["sourceUri"], unique = true),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["contentHash"])
    ]
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceUri: String,
    val filePath: String,
    val fileName: String,
    val extension: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val channels: Int,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val trackNumber: Int?,
    val discNumber: Int?,
    val year: Int?,
    val genre: String,
    val comment: String,
    val lyrics: String,
    val hasSyncedLyrics: Boolean,
    val hasEmbeddedArt: Boolean,
    val artworkUri: String?,
    val contentHash: String,
    val audioFingerprintStub: String?,
    val healthScore: Int,
    val healthIssuesCsv: String,
    val mbRecordingId: String?,
    val mbReleaseId: String?,
    val mbArtistId: String?,
    val acoustId: String?,
    val lrcLibId: Long?,
    val sourceOrigin: String, // MEDIASTORE or SAF
    val safTreeUri: String?,
    val dateAdded: Long,
    val dateModified: Long,
    val lastScannedAt: Long,
    val isFavorite: Boolean = false,
    val isQuarantined: Boolean = false,
    val playCount: Int = 0
)

@Entity(
    tableName = "artists",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val sortName: String,
    val mbid: String? = null,
    val country: String? = null,
    val disambiguation: String? = null,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
    val albumCount: Int = 0
)

@Entity(
    tableName = "albums",
    indices = [Index(value = ["normalizedKey"], unique = true)]
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val artistName: String,
    val normalizedKey: String,
    val year: Int? = null,
    val mbReleaseId: String? = null,
    val coverArtUrl: String? = null,
    val localArtworkUri: String? = null,
    val trackCount: Int = 0
)

@Entity(tableName = "duplicate_groups")
data class DuplicateGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupKey: String,
    val matchType: String,
    val confidence: Float,
    val primaryTrackId: Long,
    val memberTrackIdsCsv: String,
    val memberCount: Int,
    val reclaimableBytes: Long,
    val resolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "review_suggestions",
    indices = [Index(value = ["trackId"]), Index(value = ["status"])]
)
data class ReviewSuggestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val trackTitleSnapshot: String,
    val trackArtistSnapshot: String,
    val sourceProvider: String,
    val proposedTitle: String? = null,
    val proposedArtist: String? = null,
    val proposedAlbum: String? = null,
    val proposedAlbumArtist: String? = null,
    val proposedTrackNumber: Int? = null,
    val proposedYear: Int? = null,
    val proposedGenre: String? = null,
    val proposedLyrics: String? = null,
    val proposedArtworkUrl: String? = null,
    val proposedMbRecordingId: String? = null,
    val proposedMbReleaseId: String? = null,
    val confidence: Float,
    val rationale: String,
    val status: String = "PENDING",
    val rawJson: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history_snapshots")
data class HistorySnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationType: String,
    val targetTrackId: Long?,
    val targetUri: String,
    val backupFilePath: String?,
    val summary: String,
    val beforeStateJson: String,
    val afterStateJson: String,
    val canUndo: Boolean = true,
    val undone: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saf_folders",
    indices = [Index(value = ["treeUri"], unique = true)]
)
data class SafFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val treeUri: String,
    val displayName: String,
    val trackCount: Int = 0,
    val lastScannedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int
)
