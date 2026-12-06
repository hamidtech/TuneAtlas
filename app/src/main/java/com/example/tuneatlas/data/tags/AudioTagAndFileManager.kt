package com.example.tuneatlas.data.tags

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.documentfile.provider.DocumentFile
import com.example.R
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.local.db.TuneAtlasDatabase
import com.example.tuneatlas.data.local.db.HistorySnapshotEntity
import com.example.tuneatlas.domain.model.AudioFormat
import com.example.tuneatlas.domain.model.OperationType
import com.example.tuneatlas.domain.model.OrganizePreviewItem
import com.example.tuneatlas.domain.util.LrcParser
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

@JsonClass(generateAdapter = true)
data class TrackStateSnapshot(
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
    val artworkUri: String?,
    val fileName: String,
    val filePath: String,
    val isQuarantined: Boolean
)

data class TagUpdateRequest(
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
    val artworkUri: String? = null
)

data class ApplyResult(
    val updatedTrack: TrackEntity,
    val nativeTagWritten: Boolean,
    val backupCreated: Boolean,
    @StringRes val statusMessageRes: Int
)

data class RenameResult(
    val targetFileName: String,
    val renamedOnDisk: Boolean,
    @StringRes val statusMessageRes: Int
)

/**
 * Handles backup-first metadata updates, native ID3v2.4 / FLAC VorbisComment binary writes,
 * SAF file renames / folder organization, duplicate quarantine, and atomic Undo/Rollback.
 */
class AudioTagAndFileManager(
    private val context: Context,
    private val database: TuneAtlasDatabase
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val snapshotAdapter = moshi.adapter(TrackStateSnapshot::class.java)

    private val backupsDir: File by lazy {
        File(context.filesDir, "backups").apply { mkdirs() }
    }

    suspend fun updateTrackTags(trackId: Long, update: TagUpdateRequest): Result<ApplyResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val existing = database.trackDao().getTrackById(trackId)
                    ?: throw IllegalArgumentException("Track not found.")

                val beforeSnapshot = existing.toSnapshot()
                val backupFile = createBackupFile(existing)

                val newLyrics = update.lyrics.trim()
                val newArtUri = update.artworkUri ?: existing.artworkUri
                val (score, issues) = TextAndHealthUtils.analyzeHealth(
                    title = update.title.trim(),
                    artist = update.artist.trim(),
                    album = update.album.trim(),
                    year = update.year,
                    hasArtwork = existing.hasEmbeddedArt || !newArtUri.isNullOrBlank(),
                    lyrics = newLyrics,
                    fileName = existing.fileName
                )

                val updated = existing.copy(
                    title = update.title.trim().ifBlank { existing.title },
                    artist = update.artist.trim(),
                    album = update.album.trim(),
                    albumArtist = update.albumArtist.trim(),
                    trackNumber = update.trackNumber,
                    discNumber = update.discNumber,
                    year = update.year,
                    genre = update.genre.trim(),
                    comment = update.comment.trim(),
                    lyrics = newLyrics,
                    hasSyncedLyrics = LrcParser.hasSyncedTimestamps(newLyrics),
                    artworkUri = newArtUri,
                    healthScore = score,
                    healthIssuesCsv = issues.joinToString(",") { it.name },
                    dateModified = System.currentTimeMillis()
                )

                // Try native tag writing when format & URI permit
                val nativeWritten = writeNativeTagsIfSupported(updated)

                database.trackDao().updateTrack(updated)
                database.historyDao().insertSnapshot(
                    HistorySnapshotEntity(
                        operationType = OperationType.TAG_EDIT.name,
                        targetTrackId = existing.id,
                        targetUri = existing.sourceUri,
                        backupFilePath = backupFile?.absolutePath,
                        summary = "Edited tags for \"${updated.title}\" (${if (nativeWritten) "File + Catalog" else "Catalog + Backup"})",
                        beforeStateJson = snapshotAdapter.toJson(beforeSnapshot),
                        afterStateJson = snapshotAdapter.toJson(updated.toSnapshot()),
                        canUndo = true
                    )
                )

                ApplyResult(
                    updatedTrack = updated,
                    nativeTagWritten = nativeWritten,
                    backupCreated = backupFile != null,
                    statusMessageRes = if (nativeWritten) {
                        R.string.msg_tags_saved_file
                    } else {
                        R.string.msg_tags_saved_catalog
                    }
                )
            }
        }

    suspend fun renameSafTrackFile(trackId: Long, newBaseName: String): Result<RenameResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val track = database.trackDao().getTrackById(trackId)
                    ?: throw IllegalArgumentException("Track not found.")
                val sanitized = TextAndHealthUtils.sanitizeFileSegment(newBaseName, fallback = "track")
                val targetFileName = "$sanitized.${track.extension}"
                val beforeSnapshot = track.toSnapshot()
                val backupFile = createBackupFile(track)

                val doc = DocumentFile.fromSingleUri(context, Uri.parse(track.sourceUri))
                var renamedOnDisk = false
                var newUriStr = track.sourceUri
                if (track.sourceOrigin == "SAF" && doc != null && doc.canWrite()) {
                    renamedOnDisk = doc.renameTo(targetFileName)
                    if (renamedOnDisk) {
                        newUriStr = doc.uri.toString()
                    }
                }

                val newPath = if (track.filePath.contains("/")) {
                    track.filePath.substringBeforeLast("/") + "/" + targetFileName
                } else {
                    targetFileName
                }

                val updated = track.copy(
                    sourceUri = newUriStr,
                    fileName = targetFileName,
                    filePath = newPath
                )
                database.trackDao().updateTrack(updated)
                database.historyDao().insertSnapshot(
                    HistorySnapshotEntity(
                        operationType = OperationType.FILE_RENAME.name,
                        targetTrackId = track.id,
                        targetUri = newUriStr,
                        backupFilePath = backupFile?.absolutePath,
                        summary = "Renamed \"${track.fileName}\" → \"$targetFileName\"",
                        beforeStateJson = snapshotAdapter.toJson(beforeSnapshot),
                        afterStateJson = snapshotAdapter.toJson(updated.toSnapshot()),
                        canUndo = true
                    )
                )
                RenameResult(
                    targetFileName = targetFileName,
                    renamedOnDisk = renamedOnDisk,
                    statusMessageRes = if (renamedOnDisk) R.string.msg_rename_disk else R.string.msg_rename_catalog
                )
            }
        }

    suspend fun applyOrganizePlan(previews: List<OrganizePreviewItem>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                var applied = 0
                previews.filterNot { it.hasConflict }.forEach { preview ->
                    val track = database.trackDao().getTrackById(preview.trackId) ?: return@forEach
                    val beforeSnapshot = track.toSnapshot()
                    val backupFile = createBackupFile(track)
                    val newName = preview.proposedRelativePath.substringAfterLast('/')
                    val updated = track.copy(
                        fileName = newName,
                        filePath = preview.proposedRelativePath
                    )
                    // If SAF file exists and filename changed, safely rename in place
                    if (track.sourceOrigin == "SAF" && newName != track.fileName) {
                        runCatching {
                            DocumentFile.fromSingleUri(context, Uri.parse(track.sourceUri))
                                ?.takeIf { it.canWrite() }
                                ?.renameTo(newName)
                        }
                    }
                    database.trackDao().updateTrack(updated)
                    database.historyDao().insertSnapshot(
                        HistorySnapshotEntity(
                            operationType = OperationType.FOLDER_ORGANIZE.name,
                            targetTrackId = track.id,
                            targetUri = track.sourceUri,
                            backupFilePath = backupFile?.absolutePath,
                            summary = "Organized \"${track.fileName}\" → \"${preview.proposedRelativePath}\"",
                            beforeStateJson = snapshotAdapter.toJson(beforeSnapshot),
                            afterStateJson = snapshotAdapter.toJson(updated.toSnapshot()),
                            canUndo = true
                        )
                    )
                    applied++
                }
                applied
            }
        }

    suspend fun quarantineDuplicateTrack(groupId: Long, trackIdToQuarantine: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val track = database.trackDao().getTrackById(trackIdToQuarantine)
                    ?: throw IllegalArgumentException("Track not found.")
                val beforeSnapshot = track.toSnapshot()
                val backupFile = createBackupFile(track)

                database.trackDao().setQuarantined(trackIdToQuarantine, true)
                database.duplicateDao().markResolved(groupId)
                database.historyDao().insertSnapshot(
                    HistorySnapshotEntity(
                        operationType = OperationType.DUPLICATE_QUARANTINE.name,
                        targetTrackId = track.id,
                        targetUri = track.sourceUri,
                        backupFilePath = backupFile?.absolutePath,
                        summary = "Safely archived duplicate \"${track.title}\" (original preserved with rollback)",
                        beforeStateJson = snapshotAdapter.toJson(beforeSnapshot),
                        afterStateJson = snapshotAdapter.toJson(beforeSnapshot.copy(isQuarantined = true)),
                        canUndo = true
                    )
                )
                Unit
            }
        }

    suspend fun undoSnapshot(snapshotId: Long): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val snap = database.historyDao().getById(snapshotId)
                ?: throw IllegalArgumentException("Snapshot not found.")
            if (snap.undone || !snap.canUndo) {
                throw IllegalStateException("This operation has already been rolled back.")
            }

            val before = snapshotAdapter.fromJson(snap.beforeStateJson)
                ?: throw IllegalStateException("Corrupt snapshot metadata.")
            val trackId = snap.targetTrackId
            if (trackId != null) {
                val current = database.trackDao().getTrackById(trackId)
                if (current != null) {
                    val (score, issues) = TextAndHealthUtils.analyzeHealth(
                        title = before.title,
                        artist = before.artist,
                        album = before.album,
                        year = before.year,
                        hasArtwork = current.hasEmbeddedArt || !before.artworkUri.isNullOrBlank(),
                        lyrics = before.lyrics,
                        fileName = before.fileName
                    )
                    // Restore physical backup bytes if present and writable
                    snap.backupFilePath?.let { path ->
                        val backup = File(path)
                        if (backup.exists()) {
                            runCatching {
                                context.contentResolver.openOutputStream(Uri.parse(current.sourceUri), "wt")?.use { out ->
                                    backup.inputStream().use { input -> input.copyTo(out) }
                                }
                            }
                        }
                    }
                    database.trackDao().updateTrack(
                        current.copy(
                            title = before.title,
                            artist = before.artist,
                            album = before.album,
                            albumArtist = before.albumArtist,
                            trackNumber = before.trackNumber,
                            discNumber = before.discNumber,
                            year = before.year,
                            genre = before.genre,
                            comment = before.comment,
                            lyrics = before.lyrics,
                            hasSyncedLyrics = LrcParser.hasSyncedTimestamps(before.lyrics),
                            artworkUri = before.artworkUri,
                            fileName = before.fileName,
                            filePath = before.filePath,
                            isQuarantined = before.isQuarantined,
                            healthScore = score,
                            healthIssuesCsv = issues.joinToString(",") { it.name }
                        )
                    )
                }
            }
            database.historyDao().markUndone(snapshotId)
            snap.summary
        }
    }

    fun getBackupStorageBytes(): Long {
        return backupsDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearBackups(): Int {
        var deleted = 0
        backupsDir.listFiles()?.forEach { file ->
            if (file.delete()) deleted++
        }
        return deleted
    }

    private fun createBackupFile(track: TrackEntity): File? {
        if (track.fileSizeBytes > 64L * 1024L * 1024L) return null // guard huge WAVs from filling app storage
        return runCatching {
            val outFile = File(backupsDir, "bak_${track.id}_${System.currentTimeMillis()}.${track.extension}")
            context.contentResolver.openInputStream(Uri.parse(track.sourceUri))?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            outFile.takeIf { it.exists() && it.length() > 0L }
        }.getOrNull()
    }

    private fun writeNativeTagsIfSupported(track: TrackEntity): Boolean {
        val format = AudioFormat.fromExtension(track.extension)
        if (!format.supportsNativeTagWrite) return false
        val uri = Uri.parse(track.sourceUri)
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            val patched = when (format) {
                AudioFormat.MP3 -> patchId3v2Tag(bytes, track)
                AudioFormat.FLAC -> patchFlacVorbisComment(bytes, track)
                else -> return false
            } ?: return false
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(patched)
                out.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    /**
     * Writes an ID3v2.4 UTF-8 tag header prepended cleanly before MPEG audio frames,
     * preserving existing audio stream data cleanly.
     */
    private fun patchId3v2Tag(original: ByteArray, track: TrackEntity): ByteArray? {
        if (original.size < 10) return null
        val audioOffset = if (original[0] == 'I'.code.toByte() &&
            original[1] == 'D'.code.toByte() &&
            original[2] == '3'.code.toByte()
        ) {
            val flags = original[5].toInt() and 0xFF
            val tagSize = syncSafeToInt(original[6], original[7], original[8], original[9])
            val footerSize = if ((flags and 0x10) != 0) 10 else 0
            (10 + tagSize + footerSize).coerceAtMost(original.size)
        } else 0

        val framesOut = ByteArrayOutputStream()
        fun writeTextFrame(frameId: String, value: String) {
            if (value.isBlank()) return
            val textBytes = value.toByteArray(StandardCharsets.UTF_8)
            val payloadSize = 1 + textBytes.size
            framesOut.write(frameId.toByteArray(StandardCharsets.US_ASCII), 0, 4)
            framesOut.write(intToSyncSafe(payloadSize))
            framesOut.write(0) // flags byte 1
            framesOut.write(0) // flags byte 2
            framesOut.write(3) // 0x03 = UTF-8 encoding (ideal for Persian + Latin)
            framesOut.write(textBytes)
        }

        writeTextFrame("TIT2", track.title)
        writeTextFrame("TPE1", track.artist)
        writeTextFrame("TALB", track.album)
        writeTextFrame("TPE2", track.albumArtist)
        track.trackNumber?.let { writeTextFrame("TRCK", it.toString()) }
        track.year?.let { writeTextFrame("TDRC", it.toString()) }
        writeTextFrame("TCON", track.genre)
        if (track.lyrics.isNotBlank()) {
            val lang = if (TextAndHealthUtils.containsRtlScript(track.lyrics)) "fas" else "eng"
            val lyrBytes = track.lyrics.toByteArray(StandardCharsets.UTF_8)
            val payloadSize = 1 + 3 + 1 + lyrBytes.size // encoding + lang + empty content desc NUL + text
            framesOut.write("USLT".toByteArray(StandardCharsets.US_ASCII), 0, 4)
            framesOut.write(intToSyncSafe(payloadSize))
            framesOut.write(0)
            framesOut.write(0)
            framesOut.write(3) // UTF-8
            framesOut.write(lang.toByteArray(StandardCharsets.US_ASCII), 0, 3)
            framesOut.write(0) // empty descriptor terminator
            framesOut.write(lyrBytes)
        }

        val frameData = framesOut.toByteArray()
        val result = ByteArrayOutputStream(10 + frameData.size + (original.size - audioOffset))
        result.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        result.write(4) // ID3v2.4
        result.write(0) // revision
        result.write(0) // flags
        result.write(intToSyncSafe(frameData.size))
        result.write(frameData)
        result.write(original, audioOffset, original.size - audioOffset)
        return result.toByteArray()
    }

    /**
     * Rewrites the FLAC VORBIS_COMMENT metadata block while preserving STREAMINFO, PICTURE, and audio frames.
     */
    private fun patchFlacVorbisComment(original: ByteArray, track: TrackEntity): ByteArray? {
        if (original.size < 8 ||
            original[0] != 'f'.code.toByte() ||
            original[1] != 'L'.code.toByte() ||
            original[2] != 'a'.code.toByte() ||
            original[3] != 'C'.code.toByte()
        ) return null

        val keptBlocks = mutableListOf<Pair<Int, ByteArray>>()
        var pos = 4
        var isLast = false
        while (!isLast && pos + 4 <= original.size) {
            val header = original[pos].toInt() and 0xFF
            isLast = (header and 0x80) != 0
            val type = header and 0x7F
            val len = ((original[pos + 1].toInt() and 0xFF) shl 16) or
                ((original[pos + 2].toInt() and 0xFF) shl 8) or
                (original[pos + 3].toInt() and 0xFF)
            pos += 4
            if (pos + len > original.size) return null
            if (type != 4 && type != 1) { // drop old VORBIS_COMMENT(4) and PADDING(1)
                keptBlocks.add(type to original.copyOfRange(pos, pos + len))
            }
            pos += len
        }
        val audioStart = pos

        val vcPayload = buildVorbisCommentPayload(track)
        val allBlocks = keptBlocks + (4 to vcPayload)

        val out = ByteArrayOutputStream(original.size + vcPayload.size)
        out.write("fLaC".toByteArray(StandardCharsets.US_ASCII))
        allBlocks.forEachIndexed { index, (type, data) ->
            val lastFlag = if (index == allBlocks.lastIndex) 0x80 else 0x00
            out.write(lastFlag or (type and 0x7F))
            out.write((data.size ushr 16) and 0xFF)
            out.write((data.size ushr 8) and 0xFF)
            out.write(data.size and 0xFF)
            out.write(data)
        }
        out.write(original, audioStart, original.size - audioStart)
        return out.toByteArray()
    }

    private fun buildVorbisCommentPayload(track: TrackEntity): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeLeInt(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 24) and 0xFF)
        }
        val vendor = "TuneAtlas 1.0".toByteArray(StandardCharsets.UTF_8)
        writeLeInt(vendor.size)
        out.write(vendor)

        val comments = buildList {
            if (track.title.isNotBlank()) add("TITLE=${track.title}")
            if (track.artist.isNotBlank()) add("ARTIST=${track.artist}")
            if (track.album.isNotBlank()) add("ALBUM=${track.album}")
            if (track.albumArtist.isNotBlank()) add("ALBUMARTIST=${track.albumArtist}")
            track.trackNumber?.let { add("TRACKNUMBER=$it") }
            track.year?.let { add("DATE=$it") }
            if (track.genre.isNotBlank()) add("GENRE=${track.genre}")
            if (track.lyrics.isNotBlank()) add("LYRICS=${track.lyrics}")
        }
        writeLeInt(comments.size)
        comments.forEach { entry ->
            val bytes = entry.toByteArray(StandardCharsets.UTF_8)
            writeLeInt(bytes.size)
            out.write(bytes)
        }
        return out.toByteArray()
    }

    private fun syncSafeToInt(b0: Byte, b1: Byte, b2: Byte, b3: Byte): Int {
        return ((b0.toInt() and 0x7F) shl 21) or
            ((b1.toInt() and 0x7F) shl 14) or
            ((b2.toInt() and 0x7F) shl 7) or
            (b3.toInt() and 0x7F)
    }

    private fun intToSyncSafe(value: Int): ByteArray {
        return byteArrayOf(
            ((value ushr 21) and 0x7F).toByte(),
            ((value ushr 14) and 0x7F).toByte(),
            ((value ushr 7) and 0x7F).toByte(),
            (value and 0x7F).toByte()
        )
    }

    private fun TrackEntity.toSnapshot() = TrackStateSnapshot(
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        trackNumber = trackNumber,
        discNumber = discNumber,
        year = year,
        genre = genre,
        comment = comment,
        lyrics = lyrics,
        artworkUri = artworkUri,
        fileName = fileName,
        filePath = filePath,
        isQuarantined = isQuarantined
    )
}
