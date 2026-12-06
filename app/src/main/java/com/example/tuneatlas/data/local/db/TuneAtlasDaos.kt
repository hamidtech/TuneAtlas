package com.example.tuneatlas.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isQuarantined = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isQuarantined = 0")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id")
    fun observeTrackById(id: Long): Flow<TrackEntity?>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun getTrackById(id: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE sourceUri = :uri LIMIT 1")
    suspend fun getTrackByUri(uri: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE isFavorite = 1 AND isQuarantined = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavoriteTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE healthScore < 85 AND isQuarantined = 0 ORDER BY healthScore ASC")
    fun observeTracksWithIssues(): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks WHERE isQuarantined = 0")
    fun observeTrackCount(): Flow<Int>

    @Query("SELECT AVG(healthScore) FROM tracks WHERE isQuarantined = 0")
    fun observeAverageHealthScore(): Flow<Float?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: TrackEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Update
    suspend fun updateTrack(track: TrackEntity)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE tracks SET isQuarantined = :quarantined WHERE id = :id")
    suspend fun setQuarantined(id: Long, quarantined: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1 WHERE id = :id")
    suspend fun incrementPlayCount(id: Long)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteTrackById(id: Long)
}

@Dao
interface ArtistDao {
    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
    fun observeAllArtists(): Flow<List<ArtistEntity>>

    @Query("DELETE FROM artists")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(artists: List<ArtistEntity>)
}

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY title COLLATE NOCASE ASC")
    fun observeAllAlbums(): Flow<List<AlbumEntity>>

    @Query("DELETE FROM albums")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(albums: List<AlbumEntity>)
}

@Dao
interface DuplicateDao {
    @Query("SELECT * FROM duplicate_groups WHERE resolved = 0 ORDER BY reclaimableBytes DESC")
    fun observeActiveDuplicates(): Flow<List<DuplicateGroupEntity>>

    @Query("DELETE FROM duplicate_groups WHERE resolved = 0")
    suspend fun clearUnresolved()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(groups: List<DuplicateGroupEntity>)

    @Query("UPDATE duplicate_groups SET resolved = 1 WHERE id = :groupId")
    suspend fun markResolved(groupId: Long)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM review_suggestions ORDER BY CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END, createdAt DESC")
    fun observeAllSuggestions(): Flow<List<ReviewSuggestionEntity>>

    @Query("SELECT * FROM review_suggestions WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun observePendingSuggestions(): Flow<List<ReviewSuggestionEntity>>

    @Query("SELECT COUNT(*) FROM review_suggestions WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM review_suggestions WHERE id = :id")
    suspend fun getById(id: Long): ReviewSuggestionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuggestion(suggestion: ReviewSuggestionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuggestions(suggestions: List<ReviewSuggestionEntity>)

    @Query("UPDATE review_suggestions SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM review_suggestions WHERE status = 'REJECTED'")
    suspend fun clearRejected()
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_snapshots ORDER BY timestamp DESC")
    fun observeAllHistory(): Flow<List<HistorySnapshotEntity>>

    @Query("SELECT * FROM history_snapshots WHERE id = :id")
    suspend fun getById(id: Long): HistorySnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: HistorySnapshotEntity): Long

    @Query("UPDATE history_snapshots SET undone = 1, canUndo = 0 WHERE id = :id")
    suspend fun markUndone(id: Long)
}

@Dao
interface SafFolderDao {
    @Query("SELECT * FROM saf_folders ORDER BY lastScannedAt DESC")
    fun observeAllFolders(): Flow<List<SafFolderEntity>>

    @Query("SELECT * FROM saf_folders")
    suspend fun getAllFoldersOnce(): List<SafFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: SafFolderEntity)

    @Query("DELETE FROM saf_folders WHERE treeUri = :treeUri")
    suspend fun deleteByUri(treeUri: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

    @Query("SELECT t.* FROM tracks t INNER JOIN playlist_tracks pt ON t.id = pt.trackId WHERE pt.playlistId = :playlistId ORDER BY pt.position ASC")
    fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>
}
