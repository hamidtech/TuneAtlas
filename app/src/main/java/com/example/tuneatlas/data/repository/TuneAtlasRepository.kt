package com.example.tuneatlas.data.repository

import android.net.Uri
import com.example.tuneatlas.data.json.MetadataExchangeManager
import com.example.tuneatlas.data.local.db.AlbumEntity
import com.example.tuneatlas.data.local.db.ArtistEntity
import com.example.tuneatlas.data.local.db.DuplicateGroupEntity
import com.example.tuneatlas.data.local.db.HistorySnapshotEntity
import com.example.tuneatlas.data.local.db.PlaylistEntity
import com.example.tuneatlas.data.local.db.PlaylistTrackCrossRef
import com.example.tuneatlas.data.local.db.ReviewSuggestionEntity
import com.example.tuneatlas.data.local.db.SafFolderEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.local.db.TuneAtlasDatabase
import com.example.tuneatlas.data.network.MusicMetadataNetworkClient
import com.example.tuneatlas.data.preferences.SettingsDataStore
import com.example.tuneatlas.data.preferences.TuneAtlasSettings
import com.example.tuneatlas.data.scanner.LibraryScanner
import com.example.tuneatlas.data.scanner.ScanProgressState
import com.example.tuneatlas.data.tags.ApplyResult
import com.example.tuneatlas.data.tags.AudioTagAndFileManager
import com.example.tuneatlas.data.tags.RenameResult
import com.example.tuneatlas.data.tags.TagUpdateRequest
import com.example.tuneatlas.domain.model.AiProviderConfig
import com.example.tuneatlas.domain.model.AppLanguageMode
import com.example.tuneatlas.domain.model.OrganizePreviewItem
import com.example.tuneatlas.domain.model.SuggestionStatus
import com.example.tuneatlas.domain.model.ThemeMode
import com.example.tuneatlas.domain.util.OrganizePathFormatter
import com.example.tuneatlas.security.KeystoreSecretManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

class TuneAtlasRepository(
    private val database: TuneAtlasDatabase,
    private val scanner: LibraryScanner,
    private val tagAndFileManager: AudioTagAndFileManager,
    private val networkClient: MusicMetadataNetworkClient,
    private val jsonExchange: MetadataExchangeManager,
    private val settingsDataStore: SettingsDataStore,
    private val secretManager: KeystoreSecretManager
) {
    val tracks: Flow<List<TrackEntity>> = database.trackDao().observeAllTracks()
    val artists: Flow<List<ArtistEntity>> = database.artistDao().observeAllArtists()
    val albums: Flow<List<AlbumEntity>> = database.albumDao().observeAllAlbums()
    val favoriteTracks: Flow<List<TrackEntity>> = database.trackDao().observeFavoriteTracks()
    val tracksWithIssues: Flow<List<TrackEntity>> = database.trackDao().observeTracksWithIssues()
    val duplicateGroups: Flow<List<DuplicateGroupEntity>> = database.duplicateDao().observeActiveDuplicates()
    val reviewSuggestions: Flow<List<ReviewSuggestionEntity>> = database.reviewDao().observeAllSuggestions()
    val pendingReviewCount: Flow<Int> = database.reviewDao().observePendingCount()
    val historySnapshots: Flow<List<HistorySnapshotEntity>> = database.historyDao().observeAllHistory()
    val safFolders: Flow<List<SafFolderEntity>> = database.safFolderDao().observeAllFolders()
    val playlists: Flow<List<PlaylistEntity>> = database.playlistDao().observePlaylists()
    val averageHealthScore: Flow<Float?> = database.trackDao().observeAverageHealthScore()
    val settings: Flow<TuneAtlasSettings> = settingsDataStore.settingsFlow
    val scanState: StateFlow<ScanProgressState> = scanner.scanState

    fun observeTrack(trackId: Long): Flow<TrackEntity?> = database.trackDao().observeTrackById(trackId)
    fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>> =
        database.playlistDao().observePlaylistTracks(playlistId)

    fun observeHasSecret(secretId: String): Flow<Boolean> = secretManager.observeHasSecret(secretId)
    fun observeMaskedHint(secretId: String): Flow<String?> = secretManager.observeMaskedHint(secretId)

    suspend fun scanLibrary(includeMediaStore: Boolean = true): Result<Int> =
        scanner.scanAll(includeMediaStore = includeMediaStore)

    suspend fun addAndScanSafFolder(treeUri: Uri): Result<Int> =
        scanner.addAndScanSafFolder(treeUri)

    suspend fun removeSafFolder(treeUri: String) {
        database.safFolderDao().deleteByUri(treeUri)
    }

    suspend fun toggleFavorite(trackId: Long, current: Boolean) {
        database.trackDao().setFavorite(trackId, !current)
    }

    suspend fun incrementPlayCount(trackId: Long) {
        database.trackDao().incrementPlayCount(trackId)
    }

    suspend fun createPlaylist(name: String): Long {
        return database.playlistDao().createPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        database.playlistDao().addTrackToPlaylist(
            PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = 0)
        )
    }

    suspend fun updateTrackTags(trackId: Long, request: TagUpdateRequest): Result<ApplyResult> {
        val result = tagAndFileManager.updateTrackTags(trackId, request)
        if (result.isSuccess) {
            scanner.rebuildDerivedCatalogAndDuplicates()
        }
        return result
    }

    suspend fun renameTrackFile(trackId: Long, newBaseName: String): Result<RenameResult> {
        return tagAndFileManager.renameSafTrackFile(trackId, newBaseName)
    }

    suspend fun lookupMetadataForTrack(trackId: Long, allowAiFallback: Boolean): Result<Int> {
        val track = database.trackDao().getTrackById(trackId)
            ?: return Result.failure(IllegalArgumentException("Track not found."))
        val currentSettings = settingsDataStore.settingsFlow.first()
        val found = mutableListOf<ReviewSuggestionEntity>()

        // Step 1: Specialized free music databases FIRST (MusicBrainz, Cover Art Archive, LRCLIB)
        val dbSuggestions = networkClient.lookupFreeDatabasesFirst(
            track = track,
            fetchLyrics = currentSettings.autoFetchLyricsOnLookup,
            fetchArtwork = currentSettings.autoFetchArtworkOnLookup
        )
        found.addAll(dbSuggestions)

        // Step 2: Only use AI Provider if allowed AND (free DBs yielded low confidence/no metadata OR user requested AI)
        val hasMetadataHit = dbSuggestions.any {
            it.proposedTitle != null || it.proposedArtist != null || it.proposedAlbum != null
        }
        if (allowAiFallback && (!currentSettings.prioritizeMusicDatabases || !hasMetadataHit)) {
            val activeProvider = currentSettings.aiProviders.firstOrNull {
                it.id == currentSettings.activeAiProviderId && it.enabled
            } ?: currentSettings.aiProviders.firstOrNull { it.enabled }

            if (activeProvider != null) {
                networkClient.requestAiNormalizationSuggestion(track, activeProvider)
                    .onSuccess { found.add(it) }
                    .onFailure { if (found.isEmpty()) return Result.failure(it) }
            }
        }

        if (found.isNotEmpty()) {
            database.reviewDao().insertSuggestions(found)
        }
        return Result.success(found.size)
    }

    suspend fun approveAndApplySuggestion(suggestionId: Long): Result<ApplyResult> {
        val suggestion = database.reviewDao().getById(suggestionId)
            ?: return Result.failure(IllegalArgumentException("Suggestion not found."))
        val track = database.trackDao().getTrackById(suggestion.trackId)
            ?: return Result.failure(IllegalArgumentException("Original track no longer in library."))

        val update = TagUpdateRequest(
            title = suggestion.proposedTitle ?: track.title,
            artist = suggestion.proposedArtist ?: track.artist,
            album = suggestion.proposedAlbum ?: track.album,
            albumArtist = suggestion.proposedAlbumArtist ?: track.albumArtist,
            trackNumber = suggestion.proposedTrackNumber ?: track.trackNumber,
            discNumber = track.discNumber,
            year = suggestion.proposedYear ?: track.year,
            genre = suggestion.proposedGenre ?: track.genre,
            comment = track.comment,
            lyrics = suggestion.proposedLyrics ?: track.lyrics,
            artworkUri = suggestion.proposedArtworkUrl ?: track.artworkUri
        )

        val result = tagAndFileManager.updateTrackTags(track.id, update)
        if (result.isSuccess) {
            // Also persist MusicBrainz IDs if present
            val latest = result.getOrNull()!!.updatedTrack
            database.trackDao().updateTrack(
                latest.copy(
                    mbRecordingId = suggestion.proposedMbRecordingId ?: latest.mbRecordingId,
                    mbReleaseId = suggestion.proposedMbReleaseId ?: latest.mbReleaseId
                )
            )
            database.reviewDao().updateStatus(suggestionId, SuggestionStatus.APPLIED.name)
            scanner.rebuildDerivedCatalogAndDuplicates()
        }
        return result
    }

    suspend fun rejectSuggestion(suggestionId: Long) {
        database.reviewDao().updateStatus(suggestionId, SuggestionStatus.REJECTED.name)
    }

    suspend fun clearRejectedSuggestions() {
        database.reviewDao().clearRejected()
    }

    suspend fun quarantineDuplicate(groupId: Long, trackId: Long): Result<Unit> {
        val res = tagAndFileManager.quarantineDuplicateTrack(groupId, trackId)
        if (res.isSuccess) scanner.rebuildDerivedCatalogAndDuplicates()
        return res
    }

    suspend fun buildOrganizePreview(template: String): List<OrganizePreviewItem> {
        val all = database.trackDao().getAllTracksOnce()
        return OrganizePathFormatter.buildOrganizePreview(all, template)
    }

    suspend fun applyOrganizePlan(previews: List<OrganizePreviewItem>): Result<Int> {
        val res = tagAndFileManager.applyOrganizePlan(previews)
        if (res.isSuccess) scanner.rebuildDerivedCatalogAndDuplicates()
        return res
    }

    suspend fun undoHistorySnapshot(snapshotId: Long): Result<String> {
        val res = tagAndFileManager.undoSnapshot(snapshotId)
        if (res.isSuccess) scanner.rebuildDerivedCatalogAndDuplicates()
        return res
    }

    fun getBackupStorageBytes(): Long = tagAndFileManager.getBackupStorageBytes()
    fun clearBackupFiles(): Int = tagAndFileManager.clearBackups()

    suspend fun exportTracksJson(onlyIssues: Boolean): String {
        val tracks = database.trackDao().getAllTracksOnce()
        val subset = if (onlyIssues) tracks.filter { it.healthScore < 85 } else tracks
        return jsonExchange.exportTracksToJson(subset.take(250))
    }

    suspend fun importJsonPatchesToReviewCenter(rawJson: String): Result<Int> {
        val byId = database.trackDao().getAllTracksOnce().associateBy { it.id }
        val parsed = jsonExchange.parseImportedPatches(rawJson, byId)
        return parsed.map { suggestions ->
            if (suggestions.isNotEmpty()) {
                database.reviewDao().insertSuggestions(suggestions)
            }
            suggestions.size
        }
    }

    // Settings & Secrets
    suspend fun setThemeMode(mode: ThemeMode) = settingsDataStore.setThemeMode(mode)
    suspend fun setLanguageMode(mode: AppLanguageMode) = settingsDataStore.setLanguageMode(mode)
    suspend fun setOrganizeTemplate(template: String) = settingsDataStore.setOrganizeTemplate(template)
    suspend fun setPrioritizeMusicDatabases(enabled: Boolean) =
        settingsDataStore.setPrioritizeMusicDatabases(enabled)
    suspend fun setAutoFetchLyrics(enabled: Boolean) = settingsDataStore.setAutoFetchLyrics(enabled)
    suspend fun setAutoFetchArtwork(enabled: Boolean) = settingsDataStore.setAutoFetchArtwork(enabled)
    suspend fun setActiveAiProvider(id: String) = settingsDataStore.setActiveAiProvider(id)
    suspend fun upsertAiProvider(config: AiProviderConfig) = settingsDataStore.upsertAiProvider(config)
    suspend fun deleteAiProvider(id: String) {
        secretManager.clearSecret("ai_$id")
        settingsDataStore.deleteAiProvider(id)
    }

    suspend fun saveProviderApiKey(providerId: String, rawKey: String): Result<String> {
        val result = secretManager.saveSecret("ai_$providerId", rawKey)
        result.onSuccess { hint ->
            val current = settingsDataStore.settingsFlow.first()
            val existing = current.aiProviders.firstOrNull { it.id == providerId }
            if (existing != null) {
                settingsDataStore.upsertAiProvider(
                    existing.copy(hasStoredKey = true, maskedKeyHint = hint)
                )
            }
        }
        return result
    }

    suspend fun clearProviderApiKey(providerId: String) {
        secretManager.clearSecret("ai_$providerId")
        val current = settingsDataStore.settingsFlow.first()
        val existing = current.aiProviders.firstOrNull { it.id == providerId }
        if (existing != null) {
            settingsDataStore.upsertAiProvider(
                existing.copy(hasStoredKey = false, maskedKeyHint = null)
            )
        }
    }

    suspend fun saveAcoustIdKey(rawKey: String): Result<String> =
        secretManager.saveSecret("acoustid_client_key", rawKey)

    suspend fun clearAcoustIdKey() = secretManager.clearSecret("acoustid_client_key")
}
