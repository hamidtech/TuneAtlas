package com.example.tuneatlas.domain.model

import androidx.annotation.StringRes
import com.example.R
import com.squareup.moshi.JsonClass

enum class AudioFormat(
    val displayName: String,
    val extensions: Set<String>,
    val supportsNativeTagWrite: Boolean,
    val tagStandard: String
) {
    MP3("MP3", setOf("mp3"), true, "ID3v2.4"),
    FLAC("FLAC", setOf("flac"), true, "VorbisComment"),
    WAV("WAV", setOf("wav", "wave"), false, "RIFF INFO / Sidecar"),
    M4A("M4A", setOf("m4a"), false, "MP4 atoms / Sidecar"),
    AAC("AAC", setOf("aac", "adts"), false, "ADTS / Sidecar"),
    OGG("OGG", setOf("ogg", "oga"), false, "Vorbis / Sidecar"),
    OPUS("OPUS", setOf("opus"), false, "OpusTags / Sidecar"),
    WMA("WMA", setOf("wma"), false, "ASF / Sidecar"),
    ALAC("ALAC", setOf("alac", "m4a"), false, "MP4 ALAC / Sidecar"),
    AIFF("AIFF", setOf("aiff", "aif", "aifc"), false, "IFF / Sidecar"),
    OTHER("Audio", emptySet(), false, "Metadata DB");

    companion object {
        val ALL_SUPPORTED_EXTENSIONS: Set<String> =
            entries.flatMap { it.extensions }.toSet()

        fun fromExtension(ext: String?): AudioFormat {
            val normalized = ext?.trim()?.lowercase()?.removePrefix(".") ?: return OTHER
            return when (normalized) {
                "mp3" -> MP3
                "flac" -> FLAC
                "wav", "wave" -> WAV
                "m4a" -> M4A
                "aac", "adts" -> AAC
                "ogg", "oga" -> OGG
                "opus" -> OPUS
                "wma" -> WMA
                "alac" -> ALAC
                "aiff", "aif", "aifc" -> AIFF
                else -> OTHER
            }
        }
    }
}

enum class ThemeMode(@StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark)
}

/**
 * Supported languages registry.
 * To add a new language:
 * 1. Create `res/values-<lang>/strings.xml` with `<bool name="is_rtl">true|false</bool>`.
 * 2. Add a corresponding entry here with its BCP-47 [languageTag].
 * All features, navigation, placeholders, and RTL/LTR direction adapt automatically.
 */
enum class AppLanguageMode(
    val languageTag: String?,
    @StringRes val labelRes: Int
) {
    AUTO(null, R.string.lang_auto),
    ENGLISH("en", R.string.lang_english),
    PERSIAN("fa", R.string.lang_persian)
}

enum class SuggestionSource(
    @StringRes val labelRes: Int,
    val displayName: String,
    val isFreeDatabase: Boolean
) {
    MUSICBRAINZ(R.string.source_musicbrainz, "MusicBrainz", true),
    ACOUSTID(R.string.source_acoustid, "AcoustID", true),
    COVER_ART_ARCHIVE(R.string.source_cover_art_archive, "Cover Art Archive", true),
    LRCLIB(R.string.source_lrclib, "LRCLIB", true),
    AI_PROVIDER(R.string.source_ai_provider, "AI Assistant", false),
    JSON_IMPORT(R.string.source_json_import, "JSON Import", true)
}

enum class SuggestionStatus(@StringRes val labelRes: Int) {
    PENDING(R.string.status_pending),
    APPROVED(R.string.status_approved),
    REJECTED(R.string.status_rejected),
    APPLIED(R.string.status_applied)
}

enum class OperationType(@StringRes val labelRes: Int) {
    TAG_EDIT(R.string.op_tag_edit),
    FILE_RENAME(R.string.op_file_rename),
    FOLDER_ORGANIZE(R.string.op_folder_organize),
    DUPLICATE_QUARANTINE(R.string.op_duplicate_quarantine),
    BATCH_APPLY(R.string.op_batch_apply),
    RESTORE(R.string.op_restore)
}

enum class DuplicateMatchType(@StringRes val labelRes: Int) {
    EXACT_HASH(R.string.dup_match_exact_hash),
    METADATA_DURATION(R.string.dup_match_metadata_duration),
    FUZZY_SIMILAR(R.string.dup_match_fuzzy_similar)
}

enum class TrackHealthIssue(@StringRes val labelRes: Int, val penalty: Int) {
    MISSING_TITLE(R.string.issue_missing_title, 20),
    MISSING_ARTIST(R.string.issue_missing_artist, 20),
    MISSING_ALBUM(R.string.issue_missing_album, 12),
    MISSING_YEAR(R.string.issue_missing_year, 8),
    MISSING_ARTWORK(R.string.issue_missing_artwork, 15),
    MISSING_LYRICS(R.string.issue_missing_lyrics, 10),
    MESSY_FILENAME(R.string.issue_messy_filename, 10),
    DUPLICATE_CANDIDATE(R.string.issue_duplicate_candidate, 15),
    ENCODING_WARNING(R.string.issue_encoding_warning, 15)
}

enum class AiProviderType(
    @StringRes val labelRes: Int,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean
) {
    OPENAI_COMPATIBLE(
        labelRes = R.string.ai_preset_openai,
        displayName = "OpenAI / Compatible",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        requiresApiKey = true
    ),
    OPENROUTER(
        labelRes = R.string.ai_preset_openrouter,
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.5-flash",
        requiresApiKey = true
    ),
    GROQ(
        labelRes = R.string.ai_preset_groq,
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        requiresApiKey = true
    ),
    OLLAMA_LOCAL(
        labelRes = R.string.ai_preset_ollama,
        displayName = "Ollama (Local)",
        defaultBaseUrl = "http://10.0.2.2:11434/v1",
        defaultModel = "qwen2.5:7b",
        requiresApiKey = false
    ),
    CUSTOM(
        labelRes = R.string.ai_preset_custom,
        displayName = "Custom OpenAI Endpoint",
        defaultBaseUrl = "https://api.example.com/v1",
        defaultModel = "model-id",
        requiresApiKey = true
    )
}

@JsonClass(generateAdapter = true)
data class AiProviderConfig(
    val id: String,
    val name: String,
    val providerType: AiProviderType,
    val baseUrl: String,
    val modelName: String,
    val enabled: Boolean = true,
    val hasStoredKey: Boolean = false,
    val maskedKeyHint: String? = null
)

data class LrcLine(
    val timestampMs: Long,
    val text: String
)

data class OrganizePreviewItem(
    val trackId: Long,
    val currentDisplayPath: String,
    val proposedRelativePath: String,
    val hasConflict: Boolean,
    val conflictIndex: Int = 0
)
