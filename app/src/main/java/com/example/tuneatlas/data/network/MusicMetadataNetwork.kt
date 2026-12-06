package com.example.tuneatlas.data.network

import com.example.tuneatlas.data.local.db.ReviewSuggestionEntity
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.domain.model.AiProviderConfig
import com.example.tuneatlas.domain.model.SuggestionSource
import com.example.tuneatlas.domain.model.SuggestionStatus
import com.example.tuneatlas.security.KeystoreSecretManager
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// ---- MusicBrainz API ----
@JsonClass(generateAdapter = true)
data class MbSearchResponse(
    val recordings: List<MbRecording> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MbRecording(
    val id: String,
    val title: String,
    val score: Int? = null,
    @Json(name = "artist-credit") val artistCredit: List<MbArtistCredit> = emptyList(),
    val releases: List<MbRelease> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MbArtistCredit(
    val name: String? = null,
    val artist: MbArtist? = null
)

@JsonClass(generateAdapter = true)
data class MbArtist(
    val id: String? = null,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class MbRelease(
    val id: String,
    val title: String? = null,
    val date: String? = null
)

interface MusicBrainzApi {
    @GET("ws/2/recording/")
    suspend fun searchRecordings(
        @Query("query") query: String,
        @Query("fmt") fmt: String = "json",
        @Query("limit") limit: Int = 5,
        @Header("User-Agent") userAgent: String = USER_AGENT
    ): MbSearchResponse

    companion object {
        const val USER_AGENT = "TuneAtlas/1.0 (https://github.com/hamidjamali/tuneatlas)"
    }
}

// ---- Cover Art Archive API ----
@JsonClass(generateAdapter = true)
data class CoverArtResponse(
    val images: List<CoverArtImage> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CoverArtImage(
    val front: Boolean = false,
    val image: String? = null
)

interface CoverArtArchiveApi {
    @GET("release/{mbid}")
    suspend fun getReleaseArtwork(@Path("mbid") mbid: String): CoverArtResponse
}

// ---- AcoustID API ----
@JsonClass(generateAdapter = true)
data class AcoustIdResponse(
    val status: String? = null,
    val results: List<AcoustIdResult> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AcoustIdResult(
    val id: String,
    val score: Float = 0f,
    val recordings: List<AcoustIdRecording> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AcoustIdRecording(
    val id: String,
    val title: String? = null,
    val artists: List<AcoustIdArtist> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AcoustIdArtist(
    val id: String? = null,
    val name: String? = null
)

interface AcoustIdApi {
    @GET("v2/lookup")
    suspend fun lookupFingerprint(
        @Query("client") clientKey: String,
        @Query("duration") durationSeconds: Int,
        @Query("fingerprint") fingerprint: String,
        @Query("meta") meta: String = "recordings+releases+compress"
    ): AcoustIdResponse
}

// ---- LRCLIB API ----
@JsonClass(generateAdapter = true)
data class LrcLibEntry(
    val id: Long,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

interface LrcLibApi {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String,
        @Query("album_name") albumName: String? = null,
        @Query("duration") durationSeconds: Int? = null,
        @Header("User-Agent") userAgent: String = MusicBrainzApi.USER_AGENT
    ): LrcLibEntry

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String,
        @Header("User-Agent") userAgent: String = MusicBrainzApi.USER_AGENT
    ): List<LrcLibEntry>
}

// ---- OpenAI-Compatible Multi-Provider AI Client ----
@JsonClass(generateAdapter = true)
data class AiChatRequest(
    val model: String,
    val messages: List<AiChatMessage>,
    val temperature: Double = 0.2
)

@JsonClass(generateAdapter = true)
data class AiChatMessage(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class AiChatResponse(
    val choices: List<AiChoice> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AiChoice(
    val message: AiChatMessage? = null
)

@JsonClass(generateAdapter = true)
data class AiMetadataSuggestionJson(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val confidence: Float? = null,
    val rationale: String? = null
)

class MusicMetadataNetworkClient(
    private val secretManager: KeystoreSecretManager
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val musicBrainz: MusicBrainzApi = Retrofit.Builder()
        .baseUrl("https://musicbrainz.org/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(MusicBrainzApi::class.java)

    val coverArtArchive: CoverArtArchiveApi = Retrofit.Builder()
        .baseUrl("https://coverartarchive.org/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(CoverArtArchiveApi::class.java)

    val acoustId: AcoustIdApi = Retrofit.Builder()
        .baseUrl("https://api.acoustid.org/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(AcoustIdApi::class.java)

    val lrcLib: LrcLibApi = Retrofit.Builder()
        .baseUrl("https://lrclib.net/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(LrcLibApi::class.java)

    suspend fun lookupFreeDatabasesFirst(
        track: TrackEntity,
        fetchLyrics: Boolean,
        fetchArtwork: Boolean
    ): List<ReviewSuggestionEntity> = withContext(Dispatchers.IO) {
        val suggestions = mutableListOf<ReviewSuggestionEntity>()

        val cleanTitle = track.title.ifBlank { track.fileName.substringBeforeLast('.') }
        val cleanArtist = track.artist

        // 1. MusicBrainz recording lookup
        val mbQuery = buildString {
            append("recording:\"").append(cleanTitle.replace("\"", "")).append("\"")
            if (cleanArtist.isNotBlank()) {
                append(" AND artist:\"").append(cleanArtist.replace("\"", "")).append("\"")
            }
        }

        var foundReleaseId: String? = track.mbReleaseId
        runCatching {
            val mb = musicBrainz.searchRecordings(query = mbQuery)
            val top = mb.recordings.firstOrNull()
            if (top != null) {
                val mbArtist = top.artistCredit.firstOrNull()?.let { it.name ?: it.artist?.name }
                val mbRelease = top.releases.firstOrNull()
                foundReleaseId = mbRelease?.id ?: foundReleaseId
                val mbYear = mbRelease?.date?.take(4)?.toIntOrNull()
                val conf = ((top.score ?: 70) / 100f).coerceIn(0.4f, 0.99f)

                var artUrl: String? = null
                if (fetchArtwork && !foundReleaseId.isNullOrBlank()) {
                    artUrl = runCatching {
                        val caa = coverArtArchive.getReleaseArtwork(foundReleaseId!!)
                        caa.images.firstOrNull { it.front }?.image ?: caa.images.firstOrNull()?.image
                    }.getOrNull()
                }

                suggestions.add(
                    ReviewSuggestionEntity(
                        trackId = track.id,
                        trackTitleSnapshot = track.title,
                        trackArtistSnapshot = track.artist,
                        sourceProvider = SuggestionSource.MUSICBRAINZ.name,
                        proposedTitle = top.title.takeIf { it != track.title },
                        proposedArtist = mbArtist?.takeIf { it != track.artist },
                        proposedAlbum = mbRelease?.title?.takeIf { it != track.album },
                        proposedYear = mbYear?.takeIf { it != track.year },
                        proposedArtworkUrl = artUrl,
                        proposedMbRecordingId = top.id,
                        proposedMbReleaseId = foundReleaseId,
                        confidence = conf,
                        rationale = "Matched in MusicBrainz (${top.score ?: 75}%)${if (artUrl != null) " + Cover Art Archive" else ""}",
                        status = SuggestionStatus.PENDING.name
                    )
                )
            }
        }

        // 2. LRCLIB synced or plain lyrics lookup
        if (fetchLyrics) {
            runCatching {
                val lrc = if (cleanArtist.isNotBlank()) {
                    runCatching {
                        lrcLib.getLyrics(
                            trackName = cleanTitle,
                            artistName = cleanArtist,
                            albumName = track.album.takeIf { it.isNotBlank() },
                            durationSeconds = (track.durationMs / 1000).toInt().takeIf { it > 0 }
                        )
                    }.getOrNull() ?: lrcLib.searchLyrics("$cleanArtist $cleanTitle").firstOrNull()
                } else {
                    lrcLib.searchLyrics(cleanTitle).firstOrNull()
                }

                val bestLyrics = lrc?.syncedLyrics?.takeIf { it.isNotBlank() }
                    ?: lrc?.plainLyrics?.takeIf { it.isNotBlank() }
                if (!bestLyrics.isNullOrBlank()) {
                    suggestions.add(
                        ReviewSuggestionEntity(
                            trackId = track.id,
                            trackTitleSnapshot = track.title,
                            trackArtistSnapshot = track.artist,
                            sourceProvider = SuggestionSource.LRCLIB.name,
                            proposedLyrics = bestLyrics,
                            confidence = if (!lrc?.syncedLyrics.isNullOrBlank()) 0.94f else 0.80f,
                            rationale = if (!lrc?.syncedLyrics.isNullOrBlank()) {
                                "Synchronized LRC lyrics found on LRCLIB"
                            } else {
                                "Plain lyrics found on LRCLIB"
                            },
                            status = SuggestionStatus.PENDING.name
                        )
                    )
                }
            }
        }

        suggestions
    }

    suspend fun requestAiNormalizationSuggestion(
        track: TrackEntity,
        provider: AiProviderConfig
    ): Result<ReviewSuggestionEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = if (provider.providerType.requiresApiKey) {
                secretManager.decryptSecretForInternalRequest("ai_${provider.id}")
                    ?: throw IllegalStateException("No API key saved for ${provider.name}. Add one in Settings → AI Manager.")
            } else {
                secretManager.decryptSecretForInternalRequest("ai_${provider.id}") ?: ""
            }

            val prompt = """
                Normalize and clean this music track metadata. Support both Persian (UTF-8, proper Persian ی/ک and ZWNJ) and English/international tracks.
                Return ONLY valid JSON with keys: title, artist, album, albumArtist, year (int or null), genre, confidence (0.0-1.0), rationale.
                Input:
                fileName: ${track.fileName}
                title: ${track.title}
                artist: ${track.artist}
                album: ${track.album}
                year: ${track.year}
                genre: ${track.genre}
                durationMs: ${track.durationMs}
            """.trimIndent()

            val chatReq = AiChatRequest(
                model = provider.modelName,
                messages = listOf(
                    AiChatMessage(
                        role = "system",
                        content = "You are a precise music metadata archivist. Output raw JSON only, no markdown fences."
                    ),
                    AiChatMessage(role = "user", content = prompt)
                )
            )
            val reqAdapter = moshi.adapter(AiChatRequest::class.java)
            val respAdapter = moshi.adapter(AiChatResponse::class.java)
            val metaAdapter = moshi.adapter(AiMetadataSuggestionJson::class.java)

            val endpoint = "${provider.baseUrl.trimEnd('/')}/chat/completions"
            val builder = Request.Builder()
                .url(endpoint)
                .post(reqAdapter.toJson(chatReq).toRequestBody("application/json".toMediaType()))
                .header("Content-Type", "application/json")
            if (apiKey.isNotBlank()) {
                builder.header("Authorization", "Bearer $apiKey")
            }

            val response = okHttp.newCall(builder.build()).execute()
            if (!response.isSuccessful) {
                throw IllegalStateException("AI endpoint HTTP ${response.code}: ${response.message}")
            }
            val bodyStr = response.body?.string() ?: throw IllegalStateException("Empty AI response.")
            val chatResp = respAdapter.fromJson(bodyStr)
            val rawContent = chatResp?.choices?.firstOrNull()?.message?.content
                ?.trim()
                ?.removePrefix("```json")
                ?.removePrefix("```")
                ?.removeSuffix("```")
                ?.trim()
                ?: throw IllegalStateException("No assistant message returned.")

            val parsed = metaAdapter.fromJson(rawContent)
                ?: throw IllegalStateException("Could not parse structured AI JSON.")

            ReviewSuggestionEntity(
                trackId = track.id,
                trackTitleSnapshot = track.title,
                trackArtistSnapshot = track.artist,
                sourceProvider = SuggestionSource.AI_PROVIDER.name,
                proposedTitle = parsed.title?.takeIf { it.isNotBlank() && it != track.title },
                proposedArtist = parsed.artist?.takeIf { it.isNotBlank() && it != track.artist },
                proposedAlbum = parsed.album?.takeIf { it.isNotBlank() && it != track.album },
                proposedAlbumArtist = parsed.albumArtist?.takeIf { it.isNotBlank() && it != track.albumArtist },
                proposedYear = parsed.year?.takeIf { it != track.year },
                proposedGenre = parsed.genre?.takeIf { it.isNotBlank() && it != track.genre },
                confidence = (parsed.confidence ?: 0.78f).coerceIn(0f, 1f),
                rationale = parsed.rationale ?: "Suggested by ${provider.name} (${provider.modelName})",
                status = SuggestionStatus.PENDING.name,
                rawJson = rawContent
            )
        }
    }
}
