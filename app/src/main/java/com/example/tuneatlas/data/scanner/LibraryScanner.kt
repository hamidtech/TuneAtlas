package com.example.tuneatlas.data.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.tuneatlas.data.local.db.AlbumEntity
import com.example.tuneatlas.data.local.db.ArtistEntity
import com.example.tuneatlas.data.local.db.DuplicateGroupEntity
import com.example.tuneatlas.data.local.db.SafFolderEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.local.db.TuneAtlasDatabase
import com.example.tuneatlas.domain.model.AudioFormat
import com.example.tuneatlas.domain.model.DuplicateMatchType
import com.example.tuneatlas.domain.util.LrcParser
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import androidx.annotation.StringRes
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ScanProgressState(
    val isScanning: Boolean = false,
    @StringRes val phaseRes: Int = R.string.scan_phase_idle,
    val phaseArg: String? = null,
    val scannedCount: Int = 0,
    val totalDiscovered: Int = 0,
    val lastError: String? = null
)

class LibraryScanner(
    private val context: Context,
    private val database: TuneAtlasDatabase
) {
    private val _scanState = MutableStateFlow(ScanProgressState())
    val scanState: StateFlow<ScanProgressState> = _scanState.asStateFlow()

    private val artworkCacheDir: File by lazy {
        File(context.filesDir, "artwork_cache").apply { mkdirs() }
    }

    suspend fun scanAll(includeMediaStore: Boolean = true): Result<Int> = withContext(Dispatchers.IO) {
        if (_scanState.value.isScanning) {
            return@withContext Result.success(0)
        }
        _scanState.value = ScanProgressState(isScanning = true, phaseRes = R.string.scan_phase_discovering)
        return@withContext runCatching {
            val discoveredTracks = mutableListOf<TrackEntity>()
            val existingByUri = database.trackDao().getAllTracksOnce().associateBy { it.sourceUri }
            val now = System.currentTimeMillis()

            if (includeMediaStore) {
                _scanState.value = _scanState.value.copy(phaseRes = R.string.scan_phase_mediastore, phaseArg = null)
                val mediaStoreTracks = scanMediaStore(existingByUri, now)
                discoveredTracks.addAll(mediaStoreTracks)
            }

            val safFolders = database.safFolderDao().getAllFoldersOnce()
            safFolders.forEach { folder ->
                _scanState.value = _scanState.value.copy(
                    phaseRes = R.string.scan_phase_folder,
                    phaseArg = folder.displayName
                )
                val safTracks = scanSafFolder(folder, existingByUri, now)
                // Deduplicate by filename+size if MediaStore already found same file, prefer SAF when editable
                val existingNames = discoveredTracks.map { "${it.fileName}_${it.fileSizeBytes}" }.toMutableSet()
                var folderCount = 0
                safTracks.forEach { safTrack ->
                    folderCount++
                    val key = "${safTrack.fileName}_${safTrack.fileSizeBytes}"
                    if (key !in existingNames) {
                        discoveredTracks.add(safTrack)
                        existingNames.add(key)
                    } else {
                        // Replace MediaStore entry with SAF-backed entry so user has tree write access
                        val idx = discoveredTracks.indexOfFirst { "${it.fileName}_${it.fileSizeBytes}" == key }
                        if (idx >= 0) {
                            discoveredTracks[idx] = safTrack.copy(id = discoveredTracks[idx].id)
                        }
                    }
                }
                database.safFolderDao().upsertFolder(
                    folder.copy(trackCount = folderCount, lastScannedAt = now)
                )
            }

            if (discoveredTracks.isNotEmpty()) {
                database.trackDao().upsertTracks(discoveredTracks)
            }

            _scanState.value = _scanState.value.copy(
                phaseRes = R.string.scan_phase_duplicates,
                phaseArg = null
            )
            rebuildDerivedCatalogAndDuplicates()

            _scanState.value = ScanProgressState(
                isScanning = false,
                phaseRes = R.string.scan_phase_completed,
                scannedCount = discoveredTracks.size,
                totalDiscovered = discoveredTracks.size
            )
            discoveredTracks.size
        }.onFailure { err ->
            _scanState.value = ScanProgressState(
                isScanning = false,
                phaseRes = R.string.scan_phase_error,
                lastError = err.message
            )
        }
    }

    suspend fun addAndScanSafFolder(treeUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val docTree = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalArgumentException("Selected folder is not accessible.")
            val displayName = docTree.name ?: treeUri.lastPathSegment ?: "Music Folder"
            val folder = SafFolderEntity(
                treeUri = treeUri.toString(),
                displayName = displayName,
                trackCount = 0,
                lastScannedAt = System.currentTimeMillis()
            )
            database.safFolderDao().upsertFolder(folder)
        }.mapCatching {
            scanAll(includeMediaStore = true).getOrThrow()
        }
    }

    suspend fun rebuildDerivedCatalogAndDuplicates() = withContext(Dispatchers.IO) {
        val allTracks = database.trackDao().getAllTracksOnce()
        val now = System.currentTimeMillis()

        // 1. Exact hash duplicates + Metadata/Duration duplicates
        val duplicateGroups = mutableListOf<DuplicateGroupEntity>()
        val duplicateTrackIds = mutableSetOf<Long>()

        val byHash = allTracks.filter { it.contentHash.isNotBlank() }.groupBy { it.contentHash }
        byHash.forEach { (hash, group) ->
            if (group.size > 1) {
                val sorted = group.sortedByDescending { it.bitrateKbps * 1000L + it.fileSizeBytes }
                val primary = sorted.first()
                val reclaimable = sorted.drop(1).sumOf { it.fileSizeBytes }
                sorted.forEach { duplicateTrackIds.add(it.id) }
                duplicateGroups.add(
                    DuplicateGroupEntity(
                        groupKey = "hash:$hash",
                        matchType = DuplicateMatchType.EXACT_HASH.name,
                        confidence = 1.0f,
                        primaryTrackId = primary.id,
                        memberTrackIdsCsv = sorted.joinToString(",") { it.id.toString() },
                        memberCount = sorted.size,
                        reclaimableBytes = reclaimable,
                        createdAt = now
                    )
                )
            }
        }

        val byMetaDuration = allTracks
            .filter { it.id !in duplicateTrackIds && it.title.isNotBlank() && it.durationMs > 0 }
            .groupBy {
                val t = TextAndHealthUtils.normalizePersianAndUnicode(it.title)
                val a = TextAndHealthUtils.normalizePersianAndUnicode(it.artist)
                val bucketSec = it.durationMs / 2000L
                "$t|$a|$bucketSec"
            }

        byMetaDuration.forEach { (key, group) ->
            if (group.size > 1) {
                val sorted = group.sortedByDescending { it.bitrateKbps * 1000L + it.fileSizeBytes }
                val primary = sorted.first()
                val reclaimable = sorted.drop(1).sumOf { it.fileSizeBytes }
                sorted.forEach { duplicateTrackIds.add(it.id) }
                duplicateGroups.add(
                    DuplicateGroupEntity(
                        groupKey = "meta:$key",
                        matchType = DuplicateMatchType.METADATA_DURATION.name,
                        confidence = 0.86f,
                        primaryTrackId = primary.id,
                        memberTrackIdsCsv = sorted.joinToString(",") { it.id.toString() },
                        memberCount = sorted.size,
                        reclaimableBytes = reclaimable,
                        createdAt = now
                    )
                )
            }
        }

        database.duplicateDao().clearUnresolved()
        if (duplicateGroups.isNotEmpty()) {
            database.duplicateDao().insertAll(duplicateGroups)
        }

        // Refresh duplicate flags on health score if needed
        allTracks.forEach { track ->
            val isDup = track.id in duplicateTrackIds
            val (score, issues) = TextAndHealthUtils.analyzeHealth(
                title = track.title,
                artist = track.artist,
                album = track.album,
                year = track.year,
                hasArtwork = track.hasEmbeddedArt || !track.artworkUri.isNullOrBlank(),
                lyrics = track.lyrics,
                fileName = track.fileName,
                isDuplicate = isDup
            )
            val csv = issues.joinToString(",") { it.name }
            if (score != track.healthScore || csv != track.healthIssuesCsv) {
                database.trackDao().updateTrack(track.copy(healthScore = score, healthIssuesCsv = csv))
            }
        }

        // 2. Canonical Artists & Albums
        val artistsMap = allTracks.groupBy {
            TextAndHealthUtils.normalizePersianAndUnicode(it.artist.ifBlank { "Unknown Artist" })
        }
        val artists = artistsMap.map { (norm, tracks) ->
            val display = tracks.first().artist.ifBlank { "Unknown Artist" }
            val albumCount = tracks.map { TextAndHealthUtils.normalizePersianAndUnicode(it.album.ifBlank { "Unknown Album" }) }.distinct().size
            ArtistEntity(
                name = display,
                normalizedName = norm.ifBlank { "unknown artist" },
                sortName = display,
                mbid = tracks.firstNotNullOfOrNull { it.mbArtistId },
                artworkUrl = tracks.firstNotNullOfOrNull { it.artworkUri },
                trackCount = tracks.size,
                albumCount = albumCount
            )
        }
        database.artistDao().clearAll()
        if (artists.isNotEmpty()) database.artistDao().insertAll(artists)

        val albumsMap = allTracks.groupBy {
            val albumNorm = TextAndHealthUtils.normalizePersianAndUnicode(it.album.ifBlank { "Unknown Album" })
            val artistNorm = TextAndHealthUtils.normalizePersianAndUnicode(it.albumArtist.ifBlank { it.artist }.ifBlank { "Unknown Artist" })
            "$albumNorm||$artistNorm"
        }
        val albums = albumsMap.map { (key, tracks) ->
            val sample = tracks.first()
            AlbumEntity(
                title = sample.album.ifBlank { "Unknown Album" },
                artistName = sample.albumArtist.ifBlank { sample.artist }.ifBlank { "Unknown Artist" },
                normalizedKey = key,
                year = tracks.firstNotNullOfOrNull { it.year },
                mbReleaseId = tracks.firstNotNullOfOrNull { it.mbReleaseId },
                localArtworkUri = tracks.firstNotNullOfOrNull { it.artworkUri },
                trackCount = tracks.size
            )
        }
        database.albumDao().clearAll()
        if (albums.isNotEmpty()) database.albumDao().insertAll(albums)
    }

    private fun scanMediaStore(existingByUri: Map<String, TrackEntity>, now: Long): List<TrackEntity> {
        val tracks = mutableListOf<TrackEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.ALBUM_ID
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val cursor = runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.SIZE} > 50000",
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )
        }.getOrNull() ?: return emptyList()

        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val durCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val mimeCol = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val addedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val modCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
            val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                c.getColumnIndex(MediaStore.Audio.Media.DATA)
            }

            val total = c.count
            var idx = 0
            while (c.moveToNext()) {
                idx++
                val mediaId = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, mediaId)
                val fileName = (if (nameCol >= 0) c.getString(nameCol) else null) ?: "track_$mediaId.mp3"
                val ext = fileName.substringAfterLast('.', "").lowercase()
                if (ext !in AudioFormat.ALL_SUPPORTED_EXTENSIONS) continue

                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                val existing = existingByUri[uri.toString()]
                val dateMod = if (modCol >= 0) c.getLong(modCol) * 1000L else 0L

                if (existing != null && existing.fileSizeBytes == size && existing.dateModified == dateMod) {
                    tracks.add(existing.copy(lastScannedAt = now))
                    _scanState.value = _scanState.value.copy(scannedCount = idx, totalDiscovered = total)
                    continue
                }

                val relPath = if (relPathCol >= 0) c.getString(relPathCol) ?: "" else ""
                val fallbackTitle = if (titleCol >= 0) c.getString(titleCol) ?: "" else ""
                val fallbackArtist = if (artistCol >= 0) c.getString(artistCol) ?: "" else ""
                val fallbackAlbum = if (albumCol >= 0) c.getString(albumCol) ?: "" else ""
                val duration = if (durCol >= 0) c.getLong(durCol) else 0L
                val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "audio/*" else "audio/*"
                val trackNumRaw = if (trackCol >= 0) c.getInt(trackCol) else 0
                val trackNum = (trackNumRaw % 1000).takeIf { it > 0 }
                val year = if (yearCol >= 0) c.getInt(yearCol).takeIf { it > 1900 } else null
                val dateAdded = if (addedCol >= 0) c.getLong(addedCol) * 1000L else now
                val albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else -1L
                val mediaStoreArtUri = if (albumId > 0) {
                    ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId).toString()
                } else null

                val extracted = extractMetadataAndArtwork(
                    uri = uri,
                    fileName = fileName,
                    fileSize = size,
                    fallbackTitle = fallbackTitle,
                    fallbackArtist = fallbackArtist,
                    fallbackAlbum = fallbackAlbum,
                    fallbackDuration = duration,
                    fallbackTrackNumber = trackNum,
                    fallbackYear = year,
                    fallbackArtUri = mediaStoreArtUri
                )

                val (score, issues) = TextAndHealthUtils.analyzeHealth(
                    title = extracted.title,
                    artist = extracted.artist,
                    album = extracted.album,
                    year = extracted.year,
                    hasArtwork = extracted.hasEmbeddedArt || !extracted.artworkUri.isNullOrBlank(),
                    lyrics = existing?.lyrics ?: "",
                    fileName = fileName
                )

                tracks.add(
                    TrackEntity(
                        id = existing?.id ?: 0L,
                        sourceUri = uri.toString(),
                        filePath = if (relPath.endsWith(fileName)) relPath else "$relPath$fileName",
                        fileName = fileName,
                        extension = ext,
                        mimeType = mime,
                        fileSizeBytes = size,
                        durationMs = extracted.durationMs,
                        bitrateKbps = extracted.bitrateKbps,
                        sampleRateHz = extracted.sampleRateHz,
                        channels = extracted.channels,
                        title = extracted.title,
                        artist = extracted.artist,
                        album = extracted.album,
                        albumArtist = extracted.albumArtist,
                        trackNumber = extracted.trackNumber,
                        discNumber = extracted.discNumber,
                        year = extracted.year,
                        genre = extracted.genre,
                        comment = existing?.comment ?: "",
                        lyrics = existing?.lyrics ?: "",
                        hasSyncedLyrics = LrcParser.hasSyncedTimestamps(existing?.lyrics ?: ""),
                        hasEmbeddedArt = extracted.hasEmbeddedArt,
                        artworkUri = extracted.artworkUri,
                        contentHash = extracted.contentHash,
                        audioFingerprintStub = "dur:${extracted.durationMs / 1000}_sr:${extracted.sampleRateHz}_sz:$size",
                        healthScore = score,
                        healthIssuesCsv = issues.joinToString(",") { it.name },
                        mbRecordingId = existing?.mbRecordingId,
                        mbReleaseId = existing?.mbReleaseId,
                        mbArtistId = existing?.mbArtistId,
                        acoustId = existing?.acoustId,
                        lrcLibId = existing?.lrcLibId,
                        sourceOrigin = "MEDIASTORE",
                        safTreeUri = null,
                        dateAdded = dateAdded,
                        dateModified = dateMod,
                        lastScannedAt = now,
                        isFavorite = existing?.isFavorite ?: false,
                        playCount = existing?.playCount ?: 0
                    )
                )
                _scanState.value = _scanState.value.copy(scannedCount = idx, totalDiscovered = total)
            }
        }
        return tracks
    }

    private fun scanSafFolder(
        folder: SafFolderEntity,
        existingByUri: Map<String, TrackEntity>,
        now: Long
    ): List<TrackEntity> {
        val treeUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull() ?: return emptyList()
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        val results = mutableListOf<TrackEntity>()

        fun traverse(dir: DocumentFile, relativePrefix: String) {
            dir.listFiles().forEach { child ->
                if (child.isDirectory) {
                    traverse(child, "$relativePrefix${child.name ?: "folder"}/")
                } else if (child.isFile) {
                    val fileName = child.name ?: return@forEach
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (ext !in AudioFormat.ALL_SUPPORTED_EXTENSIONS) return@forEach

                    val uriStr = child.uri.toString()
                    val size = child.length()
                    val existing = existingByUri[uriStr]
                    val mod = child.lastModified()
                    if (existing != null && existing.fileSizeBytes == size && existing.dateModified == mod) {
                        results.add(existing.copy(lastScannedAt = now))
                        return@forEach
                    }

                    val extracted = extractMetadataAndArtwork(
                        uri = child.uri,
                        fileName = fileName,
                        fileSize = size,
                        fallbackTitle = fileName.substringBeforeLast('.'),
                        fallbackArtist = "",
                        fallbackAlbum = "",
                        fallbackDuration = 0L,
                        fallbackTrackNumber = null,
                        fallbackYear = null,
                        fallbackArtUri = null
                    )

                    val (score, issues) = TextAndHealthUtils.analyzeHealth(
                        title = extracted.title,
                        artist = extracted.artist,
                        album = extracted.album,
                        year = extracted.year,
                        hasArtwork = extracted.hasEmbeddedArt || !extracted.artworkUri.isNullOrBlank(),
                        lyrics = existing?.lyrics ?: "",
                        fileName = fileName
                    )

                    results.add(
                        TrackEntity(
                            id = existing?.id ?: 0L,
                            sourceUri = uriStr,
                            filePath = "$relativePrefix$fileName",
                            fileName = fileName,
                            extension = ext,
                            mimeType = child.type ?: "audio/*",
                            fileSizeBytes = size,
                            durationMs = extracted.durationMs,
                            bitrateKbps = extracted.bitrateKbps,
                            sampleRateHz = extracted.sampleRateHz,
                            channels = extracted.channels,
                            title = extracted.title,
                            artist = extracted.artist,
                            album = extracted.album,
                            albumArtist = extracted.albumArtist,
                            trackNumber = extracted.trackNumber,
                            discNumber = extracted.discNumber,
                            year = extracted.year,
                            genre = extracted.genre,
                            comment = existing?.comment ?: "",
                            lyrics = existing?.lyrics ?: "",
                            hasSyncedLyrics = LrcParser.hasSyncedTimestamps(existing?.lyrics ?: ""),
                            hasEmbeddedArt = extracted.hasEmbeddedArt,
                            artworkUri = extracted.artworkUri,
                            contentHash = extracted.contentHash,
                            audioFingerprintStub = "dur:${extracted.durationMs / 1000}_sr:${extracted.sampleRateHz}_sz:$size",
                            healthScore = score,
                            healthIssuesCsv = issues.joinToString(",") { it.name },
                            mbRecordingId = existing?.mbRecordingId,
                            mbReleaseId = existing?.mbReleaseId,
                            mbArtistId = existing?.mbArtistId,
                            acoustId = existing?.acoustId,
                            lrcLibId = existing?.lrcLibId,
                            sourceOrigin = "SAF",
                            safTreeUri = folder.treeUri,
                            dateAdded = now,
                            dateModified = mod,
                            lastScannedAt = now,
                            isFavorite = existing?.isFavorite ?: false,
                            playCount = existing?.playCount ?: 0
                        )
                    )
                    _scanState.value = _scanState.value.copy(scannedCount = results.size)
                }
            }
        }

        traverse(root, "${folder.displayName}/")
        return results
    }

    private data class ExtractedMeta(
        val title: String,
        val artist: String,
        val album: String,
        val albumArtist: String,
        val trackNumber: Int?,
        val discNumber: Int?,
        val year: Int?,
        val genre: String,
        val durationMs: Long,
        val bitrateKbps: Int,
        val sampleRateHz: Int,
        val channels: Int,
        val hasEmbeddedArt: Boolean,
        val artworkUri: String?,
        val contentHash: String
    )

    private fun extractMetadataAndArtwork(
        uri: Uri,
        fileName: String,
        fileSize: Long,
        fallbackTitle: String,
        fallbackArtist: String,
        fallbackAlbum: String,
        fallbackDuration: Long,
        fallbackTrackNumber: Int?,
        fallbackYear: Int?,
        fallbackArtUri: String?
    ): ExtractedMeta {
        val retriever = MediaMetadataRetriever()
        var title = fallbackTitle
        var artist = fallbackArtist
        var album = fallbackAlbum
        var albumArtist = ""
        var trackNumber = fallbackTrackNumber
        var discNumber: Int? = null
        var year = fallbackYear
        var genre = ""
        var duration = fallbackDuration
        var bitrateKbps = 0
        var sampleRateHz = 44100
        var channels = 2
        var hasEmbedded = false
        var artUri = fallbackArtUri

        runCatching {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fallbackTitle
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: fallbackArtist
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: fallbackAlbum
            albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?.takeIf { it.isNotBlank() } ?: artist
            genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE) ?: ""
            val trkStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            trackNumber = trkStr?.substringBefore("/")?.trim()?.toIntOrNull() ?: fallbackTrackNumber
            val discStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
            discNumber = discStr?.substringBefore("/")?.trim()?.toIntOrNull()
            val yrStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
            year = yrStr?.take(4)?.toIntOrNull()?.takeIf { it > 1900 } ?: fallbackYear
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: fallbackDuration
            bitrateKbps = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0) / 1000
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 44100
            }
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                hasEmbedded = true
                val artHash = sha256Short(embedded)
                val cacheFile = File(artworkCacheDir, "art_$artHash.jpg")
                if (!cacheFile.exists()) {
                    FileOutputStream(cacheFile).use { it.write(embedded) }
                }
                artUri = Uri.fromFile(cacheFile).toString()
            }
        }
        runCatching { retriever.release() }

        val contentHash = computeFastContentHash(uri, fileSize)
        return ExtractedMeta(
            title = title.ifBlank { fileName.substringBeforeLast('.') },
            artist = if (artist.equals("<unknown>", ignoreCase = true)) "" else artist,
            album = album,
            albumArtist = albumArtist,
            trackNumber = trackNumber,
            discNumber = discNumber,
            year = year,
            genre = genre,
            durationMs = duration,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            channels = channels,
            hasEmbeddedArt = hasEmbedded,
            artworkUri = artUri,
            contentHash = contentHash
        )
    }

    private fun computeFastContentHash(uri: Uri, fileSize: Long): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(fileSize.toString().toByteArray())
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(65536)
                val read = input.read(buffer)
                if (read > 0) md.update(buffer, 0, read)
            }
            md.digest().joinToString("") { "%02x".format(it) }.take(24)
        }.getOrDefault("")
    }

    private fun sha256Short(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(bytes).joinToString("") { "%02x".format(it) }.take(16)
    }
}
