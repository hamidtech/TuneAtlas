package com.example.tuneatlas.domain.util

import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.domain.model.LrcLine
import com.example.tuneatlas.domain.model.OrganizePreviewItem
import com.example.tuneatlas.domain.model.TrackHealthIssue
import java.util.Locale

object TextAndHealthUtils {

    private val DIACRITICS_REGEX = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED]")
    private val RTL_REGEX = Regex("[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF\uFB50-\uFDFF\uFE70-\uFEFF]")
    private val MESSY_FILENAME_REGEX = Regex(
        "^(track\\s*\\d+|audio[-_\\s]*\\d+|aud[-_\\s]*\\d+|ptt[-_\\s]*\\d+|recording[-_\\s]*\\d+|voice[-_\\s]*\\d+|untitled.*|unknown.*|\\d{1,3})$",
        RegexOption.IGNORE_CASE
    )
    private val MOJIBAKE_HINT_REGEX = Regex("(Ø[\u00A0-\u00BF]|Ù[\u0080-\u00BF]|Ã[\u0080-\u00BF]|\uFFFD)")

    /**
     * Normalizes Persian/Arabic characters (ي->ی, ك->ک, strips tashkeel/diacritics)
     * and collapses whitespace so searches match across keyboard variants.
     */
    fun normalizePersianAndUnicode(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace('\u064A', '\u06CC') // Arabic Yeh -> Persian Yeh
            .replace('\u0649', '\u06CC') // Alef Maksura -> Persian Yeh
            .replace('\u0643', '\u06A9') // Arabic Kaf -> Persian Kaf
            .replace('\u06C0', '\u06D5')
            .replace(DIACRITICS_REGEX, "")
            .replace('\u200C', ' ') // ZWNJ normalized for search matching
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase(Locale.ROOT)
    }

    fun containsRtlScript(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        return RTL_REGEX.containsMatchIn(text)
    }

    fun sanitizeFileSegment(segment: String, fallback: String = "Unknown"): String {
        val cleaned = segment
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        return cleaned.ifBlank { fallback }
    }

    fun analyzeHealth(
        title: String,
        artist: String,
        album: String,
        year: Int?,
        hasArtwork: Boolean,
        lyrics: String,
        fileName: String,
        isDuplicate: Boolean = false
    ): Pair<Int, List<TrackHealthIssue>> {
        val issues = mutableListOf<TrackHealthIssue>()
        val baseName = fileName.substringBeforeLast('.')

        if (title.isBlank() || title.equals("Unknown", ignoreCase = true) ||
            MESSY_FILENAME_REGEX.matches(title.trim())
        ) {
            issues.add(TrackHealthIssue.MISSING_TITLE)
        }
        if (artist.isBlank() || artist.equals("Unknown Artist", ignoreCase = true) ||
            artist.equals("<unknown>", ignoreCase = true)
        ) {
            issues.add(TrackHealthIssue.MISSING_ARTIST)
        }
        if (album.isBlank() || album.equals("Unknown Album", ignoreCase = true)) {
            issues.add(TrackHealthIssue.MISSING_ALBUM)
        }
        if (year == null || year < 1900) {
            issues.add(TrackHealthIssue.MISSING_YEAR)
        }
        if (!hasArtwork) {
            issues.add(TrackHealthIssue.MISSING_ARTWORK)
        }
        if (lyrics.isBlank()) {
            issues.add(TrackHealthIssue.MISSING_LYRICS)
        }
        if (MESSY_FILENAME_REGEX.matches(baseName.trim())) {
            issues.add(TrackHealthIssue.MESSY_FILENAME)
        }
        if (MOJIBAKE_HINT_REGEX.containsMatchIn(title) ||
            MOJIBAKE_HINT_REGEX.containsMatchIn(artist) ||
            MOJIBAKE_HINT_REGEX.containsMatchIn(album)
        ) {
            issues.add(TrackHealthIssue.ENCODING_WARNING)
        }
        if (isDuplicate) {
            issues.add(TrackHealthIssue.DUPLICATE_CANDIDATE)
        }

        val totalPenalty = issues.sumOf { it.penalty }
        val score = (100 - totalPenalty).coerceIn(0, 100)
        return score to issues
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun parseIssuesCsv(csv: String): List<TrackHealthIssue> {
        if (csv.isBlank()) return emptyList()
        return csv.split(",").mapNotNull { token ->
            runCatching { TrackHealthIssue.valueOf(token.trim()) }.getOrNull()
        }
    }
}

object LrcParser {
    private val LINE_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?](.*)")

    fun hasSyncedTimestamps(lyrics: String): Boolean {
        if (lyrics.isBlank()) return false
        return LINE_REGEX.containsMatchIn(lyrics)
    }

    fun parse(lyrics: String): List<LrcLine> {
        if (lyrics.isBlank()) return emptyList()
        val result = mutableListOf<LrcLine>()
        lyrics.lines().forEach { rawLine ->
            val matches = LINE_REGEX.findAll(rawLine).toList()
            if (matches.isNotEmpty()) {
                val lyricText = rawLine.replace(Regex("\\[\\d{1,2}:\\d{2}(?:\\.\\d{1,3})?]"), "").trim()
                matches.forEach { match ->
                    val min = match.groupValues[1].toLongOrNull() ?: 0L
                    val sec = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues[3]
                    val ms = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    result.add(LrcLine(timestampMs = min * 60_000L + sec * 1_000L + ms, text = lyricText))
                }
            }
        }
        return result.sortedBy { it.timestampMs }
    }

    fun findActiveLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timestampMs <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}

object OrganizePathFormatter {
    fun buildRelativePath(track: TrackEntity, template: String): String {
        val albumArtist = TextAndHealthUtils.sanitizeFileSegment(
            track.albumArtist.ifBlank { track.artist },
            fallback = "Unknown Artist"
        )
        val artist = TextAndHealthUtils.sanitizeFileSegment(track.artist, fallback = "Unknown Artist")
        val album = TextAndHealthUtils.sanitizeFileSegment(track.album, fallback = "Unknown Album")
        val title = TextAndHealthUtils.sanitizeFileSegment(
            track.title.ifBlank { track.fileName.substringBeforeLast('.') },
            fallback = "Untitled"
        )
        val trackNum = track.trackNumber?.let { String.format(Locale.US, "%02d", it) } ?: "00"
        val year = track.year?.toString() ?: "Unknown Year"
        val genre = TextAndHealthUtils.sanitizeFileSegment(track.genre, fallback = "Music")
        val ext = track.extension.lowercase(Locale.ROOT).ifBlank { "mp3" }

        return template
            .replace("{AlbumArtist}", albumArtist)
            .replace("{Artist}", artist)
            .replace("{Album}", album)
            .replace("{Title}", title)
            .replace("{TrackNumber}", trackNum)
            .replace("{Year}", year)
            .replace("{Genre}", genre)
            .replace("{ext}", ext)
            .replace(Regex("/+"), "/")
            .trimStart('/')
    }

    fun buildOrganizePreview(tracks: List<TrackEntity>, template: String): List<OrganizePreviewItem> {
        val seenPaths = mutableMapOf<String, Int>()
        return tracks.map { track ->
            val proposed = buildRelativePath(track, template)
            val count = (seenPaths[proposed.lowercase(Locale.ROOT)] ?: 0) + 1
            seenPaths[proposed.lowercase(Locale.ROOT)] = count
            val hasConflict = count > 1
            OrganizePreviewItem(
                trackId = track.id,
                currentDisplayPath = track.filePath.ifBlank { track.fileName },
                proposedRelativePath = proposed,
                hasConflict = hasConflict,
                conflictIndex = if (hasConflict) count else 0
            )
        }
    }
}
