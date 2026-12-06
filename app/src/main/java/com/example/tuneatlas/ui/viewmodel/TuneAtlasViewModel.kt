package com.example.tuneatlas.ui.viewmodel

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.tuneatlas.data.local.db.AlbumEntity
import com.example.tuneatlas.data.local.db.ArtistEntity
import com.example.tuneatlas.data.local.db.DuplicateGroupEntity
import com.example.tuneatlas.data.local.db.HistorySnapshotEntity
import com.example.tuneatlas.data.local.db.PlaylistEntity
import com.example.tuneatlas.data.local.db.ReviewSuggestionEntity
import com.example.tuneatlas.data.local.db.SafFolderEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.preferences.TuneAtlasSettings
import com.example.tuneatlas.data.repository.TuneAtlasRepository
import com.example.tuneatlas.data.scanner.ScanProgressState
import com.example.tuneatlas.data.tags.TagUpdateRequest
import com.example.tuneatlas.domain.model.AiProviderConfig
import com.example.tuneatlas.domain.model.AppLanguageMode
import com.example.tuneatlas.domain.model.AudioFormat
import com.example.tuneatlas.domain.model.OrganizePreviewItem
import com.example.tuneatlas.domain.model.ThemeMode
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import com.example.tuneatlas.player.PlaybackController
import com.example.tuneatlas.player.PlaybackUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySubTab(@StringRes val labelRes: Int) {
    TRACKS(R.string.tab_tracks),
    ALBUMS(R.string.tab_albums),
    ARTISTS(R.string.tab_artists),
    FOLDERS(R.string.tab_folders),
    PLAYLISTS(R.string.tab_playlists)
}

enum class TrackSortOrder(@StringRes val labelRes: Int) {
    TITLE(R.string.sort_title),
    ARTIST(R.string.sort_artist),
    RECENT(R.string.sort_recent),
    HEALTH_LOW(R.string.sort_health_low)
}

sealed interface UiMessage {
    data class Resource(@StringRes val resId: Int, val args: List<Any> = emptyList()) : UiMessage
    data class Text(val text: String) : UiMessage
}

class TuneAtlasViewModel(
    private val repository: TuneAtlasRepository,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFormatFilter = MutableStateFlow<AudioFormat?>(null)
    val selectedFormatFilter: StateFlow<AudioFormat?> = _selectedFormatFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(TrackSortOrder.TITLE)
    val sortOrder: StateFlow<TrackSortOrder> = _sortOrder.asStateFlow()

    private val _librarySubTab = MutableStateFlow(LibrarySubTab.TRACKS)
    val librarySubTab: StateFlow<LibrarySubTab> = _librarySubTab.asStateFlow()

    private val _favoritesOnly = MutableStateFlow(false)
    val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

    private val _exportedJsonText = MutableStateFlow<String?>(null)
    val exportedJsonText: StateFlow<String?> = _exportedJsonText.asStateFlow()

    private val _organizePreviews = MutableStateFlow<List<OrganizePreviewItem>>(emptyList())
    val organizePreviews: StateFlow<List<OrganizePreviewItem>> = _organizePreviews.asStateFlow()

    private val _busyTrackLookupId = MutableStateFlow<Long?>(null)
    val busyTrackLookupId: StateFlow<Long?> = _busyTrackLookupId.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<UiMessage> = _snackbarEvents.asSharedFlow()

    val allTracks: StateFlow<List<TrackEntity>> = repository.tracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTracks: StateFlow<List<TrackEntity>> = combine(
        repository.tracks,
        _searchQuery,
        _selectedFormatFilter,
        _sortOrder,
        _favoritesOnly
    ) { tracks, query, format, sort, favOnly ->
        val normQuery = TextAndHealthUtils.normalizePersianAndUnicode(query)
        tracks.asSequence()
            .filter { !favOnly || it.isFavorite }
            .filter { format == null || AudioFormat.fromExtension(it.extension) == format }
            .filter { track ->
                if (normQuery.isBlank()) true
                else {
                    val haystack = TextAndHealthUtils.normalizePersianAndUnicode(
                        "${track.title} ${track.artist} ${track.album} ${track.fileName} ${track.genre}"
                    )
                    haystack.contains(normQuery)
                }
            }
            .sortedWith(
                when (sort) {
                    TrackSortOrder.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                    TrackSortOrder.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
                    TrackSortOrder.RECENT -> compareByDescending { it.dateAdded }
                    TrackSortOrder.HEALTH_LOW -> compareBy { it.healthScore }
                }
            )
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumEntity>> = repository.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistEntity>> = repository.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tracksWithIssues: StateFlow<List<TrackEntity>> = repository.tracksWithIssues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateGroupEntity>> = repository.duplicateGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reviewSuggestions: StateFlow<List<ReviewSuggestionEntity>> = repository.reviewSuggestions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingReviewCount: StateFlow<Int> = repository.pendingReviewCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val historySnapshots: StateFlow<List<HistorySnapshotEntity>> = repository.historySnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val safFolders: StateFlow<List<SafFolderEntity>> = repository.safFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val averageHealthScore: StateFlow<Float?> = repository.averageHealthScore
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<TuneAtlasSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TuneAtlasSettings())

    val scanState: StateFlow<ScanProgressState> = repository.scanState
    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    val hasAcoustIdKey: StateFlow<Boolean> = repository.observeHasSecret("acoustid_client_key")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val acoustIdKeyHint: StateFlow<String?> = repository.observeMaskedHint("acoustid_client_key")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        playbackController.connect()
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSelectedFormat(fmt: AudioFormat?) { _selectedFormatFilter.value = fmt }
    fun setSortOrder(order: TrackSortOrder) { _sortOrder.value = order }
    fun setLibrarySubTab(tab: LibrarySubTab) { _librarySubTab.value = tab }
    fun toggleFavoritesFilter() { _favoritesOnly.value = !_favoritesOnly.value }

    fun scanLibrary(includeMediaStore: Boolean = true) {
        viewModelScope.launch {
            repository.scanLibrary(includeMediaStore)
                .onSuccess { count -> emitRes(R.string.msg_scan_finished, count) }
                .onFailure { emitRes(R.string.msg_scan_failed) }
        }
    }

    fun addSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            repository.addAndScanSafFolder(treeUri)
                .onSuccess { count -> emitRes(R.string.msg_folder_linked, count) }
                .onFailure { emitRes(R.string.msg_folder_open_failed) }
        }
    }

    fun removeSafFolder(treeUri: String) {
        viewModelScope.launch {
            repository.removeSafFolder(treeUri)
            emitRes(R.string.msg_folder_unlinked)
        }
    }

    fun playTrack(track: TrackEntity, contextList: List<TrackEntity> = filteredTracks.value) {
        val list = contextList.ifEmpty { listOf(track) }
        val index = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playQueue(list, index)
        viewModelScope.launch { repository.incrementPlayCount(track.id) }
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch { repository.toggleFavorite(track.id, track.isFavorite) }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name)
            emitRes(R.string.msg_playlist_created, name)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
            emitRes(R.string.msg_playlist_track_added)
        }
    }

    fun saveTrackTags(trackId: Long, request: TagUpdateRequest, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateTrackTags(trackId, request)
                .onSuccess { res ->
                    playbackController.updateCurrentTrackMetadata(res.updatedTrack)
                    emitRes(res.statusMessageRes)
                    onSaved()
                }
                .onFailure { emitRes(R.string.msg_tags_save_failed) }
        }
    }

    fun renameTrackFile(trackId: Long, newBaseName: String) {
        viewModelScope.launch {
            repository.renameTrackFile(trackId, newBaseName)
                .onSuccess { res -> emitRes(res.statusMessageRes, res.targetFileName) }
                .onFailure { emitRes(R.string.msg_rename_failed) }
        }
    }

    fun lookupTrackMetadata(trackId: Long, allowAiFallback: Boolean) {
        viewModelScope.launch {
            _busyTrackLookupId.value = trackId
            repository.lookupMetadataForTrack(trackId, allowAiFallback)
                .onSuccess { count ->
                    if (count > 0) {
                        emitRes(R.string.msg_lookup_added, count)
                    } else {
                        emitRes(R.string.msg_lookup_none)
                    }
                }
                .onFailure { err ->
                    if (!err.message.isNullOrBlank()) emitText(err.message!!)
                    else emitRes(R.string.msg_lookup_failed)
                }
            _busyTrackLookupId.value = null
        }
    }

    fun approveAndApplySuggestion(suggestionId: Long) {
        viewModelScope.launch {
            repository.approveAndApplySuggestion(suggestionId)
                .onSuccess { res ->
                    playbackController.updateCurrentTrackMetadata(res.updatedTrack)
                    emitRes(res.statusMessageRes)
                }
                .onFailure { emitRes(R.string.msg_suggestion_apply_failed) }
        }
    }

    fun rejectSuggestion(suggestionId: Long) {
        viewModelScope.launch {
            repository.rejectSuggestion(suggestionId)
            emitRes(R.string.msg_suggestion_rejected)
        }
    }

    fun clearRejectedSuggestions() {
        viewModelScope.launch { repository.clearRejectedSuggestions() }
    }

    fun quarantineDuplicate(groupId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.quarantineDuplicate(groupId, trackId)
                .onSuccess { emitRes(R.string.msg_duplicate_archived) }
                .onFailure { emitRes(R.string.msg_duplicate_failed) }
        }
    }

    fun previewOrganizePlan(template: String) {
        viewModelScope.launch {
            _organizePreviews.value = repository.buildOrganizePreview(template)
        }
    }

    fun executeOrganizePlan() {
        val current = _organizePreviews.value
        if (current.isEmpty()) return
        viewModelScope.launch {
            repository.applyOrganizePlan(current)
                .onSuccess { count ->
                    _organizePreviews.value = emptyList()
                    emitRes(R.string.msg_organize_applied, count)
                }
                .onFailure { emitRes(R.string.msg_organize_failed) }
        }
    }

    fun undoSnapshot(snapshotId: Long) {
        viewModelScope.launch {
            repository.undoHistorySnapshot(snapshotId)
                .onSuccess { summary -> emitRes(R.string.msg_rollback_success, summary) }
                .onFailure { emitRes(R.string.msg_rollback_failed) }
        }
    }

    fun getBackupStorageSizeLabel(): String =
        TextAndHealthUtils.formatFileSize(repository.getBackupStorageBytes())

    fun clearBackupFiles() {
        val deleted = repository.clearBackupFiles()
        emitRes(R.string.msg_backups_cleared, deleted)
    }

    fun exportJsonForLlm(onlyIssues: Boolean) {
        viewModelScope.launch {
            val json = repository.exportTracksJson(onlyIssues)
            _exportedJsonText.value = json
        }
    }

    fun dismissExportedJson() {
        _exportedJsonText.value = null
    }

    fun importJsonToReviewCenter(rawJson: String) {
        viewModelScope.launch {
            repository.importJsonPatchesToReviewCenter(rawJson)
                .onSuccess { count -> emitRes(R.string.msg_json_imported, count) }
                .onFailure { emitRes(R.string.msg_json_invalid) }
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setLanguageMode(mode: AppLanguageMode) = viewModelScope.launch { repository.setLanguageMode(mode) }
    fun setOrganizeTemplate(template: String) = viewModelScope.launch { repository.setOrganizeTemplate(template) }
    fun setPrioritizeMusicDbs(enabled: Boolean) =
        viewModelScope.launch { repository.setPrioritizeMusicDatabases(enabled) }
    fun setAutoFetchLyrics(enabled: Boolean) = viewModelScope.launch { repository.setAutoFetchLyrics(enabled) }
    fun setAutoFetchArtwork(enabled: Boolean) = viewModelScope.launch { repository.setAutoFetchArtwork(enabled) }
    fun setActiveAiProvider(id: String) = viewModelScope.launch { repository.setActiveAiProvider(id) }

    fun saveAiProvider(config: AiProviderConfig, newApiKey: String?) {
        viewModelScope.launch {
            repository.upsertAiProvider(config)
                .onSuccess {
                    if (!newApiKey.isNullOrBlank()) {
                        repository.saveProviderApiKey(config.id, newApiKey)
                            .onSuccess { emitRes(R.string.msg_provider_saved_with_key) }
                            .onFailure { emitRes(R.string.msg_provider_key_failed) }
                    } else {
                        emitRes(R.string.msg_provider_saved, config.name)
                    }
                }
                .onFailure { emitRes(R.string.msg_provider_invalid) }
        }
    }

    fun clearProviderKey(providerId: String) {
        viewModelScope.launch {
            repository.clearProviderApiKey(providerId)
            emitRes(R.string.msg_provider_key_cleared)
        }
    }

    fun deleteAiProvider(providerId: String) {
        viewModelScope.launch {
            repository.deleteAiProvider(providerId)
            emitRes(R.string.msg_provider_removed)
        }
    }

    fun saveAcoustIdKey(rawKey: String) {
        viewModelScope.launch {
            repository.saveAcoustIdKey(rawKey)
                .onSuccess { emitRes(R.string.msg_acoustid_saved) }
                .onFailure { emitRes(R.string.msg_acoustid_failed) }
        }
    }

    fun clearAcoustIdKey() {
        viewModelScope.launch {
            repository.clearAcoustIdKey()
            emitRes(R.string.msg_acoustid_cleared)
        }
    }

    private fun emitRes(@StringRes resId: Int, vararg args: Any) {
        _snackbarEvents.tryEmit(UiMessage.Resource(resId, args.toList()))
    }

    private fun emitText(msg: String) {
        _snackbarEvents.tryEmit(UiMessage.Text(msg))
    }

    class Factory(
        private val repository: TuneAtlasRepository,
        private val playbackController: PlaybackController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TuneAtlasViewModel(repository, playbackController) as T
        }
    }
}
