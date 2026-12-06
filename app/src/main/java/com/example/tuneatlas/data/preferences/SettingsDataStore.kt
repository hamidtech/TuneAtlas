package com.example.tuneatlas.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.tuneatlas.domain.model.AiProviderConfig
import com.example.tuneatlas.domain.model.AiProviderType
import com.example.tuneatlas.domain.model.AppLanguageMode
import com.example.tuneatlas.domain.model.ThemeMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.net.URI

private val Context.settingsDataStore by preferencesDataStore(name = "tuneatlas_settings")

data class TuneAtlasSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    val organizeTemplate: String = "{AlbumArtist}/{Album}/{TrackNumber} - {Title}.{ext}",
    val prioritizeMusicDatabases: Boolean = true,
    val autoFetchLyricsOnLookup: Boolean = true,
    val autoFetchArtworkOnLookup: Boolean = true,
    val scanMediaStoreByDefault: Boolean = true,
    val activeAiProviderId: String = "default_openai",
    val aiProviders: List<AiProviderConfig> = defaultProviders()
) {
    companion object {
        fun defaultProviders(): List<AiProviderConfig> = listOf(
            AiProviderConfig(
                id = "default_openai",
                name = "OpenAI",
                providerType = AiProviderType.OPENAI_COMPATIBLE,
                baseUrl = AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl,
                modelName = AiProviderType.OPENAI_COMPATIBLE.defaultModel,
                enabled = true
            ),
            AiProviderConfig(
                id = "default_openrouter",
                name = "OpenRouter",
                providerType = AiProviderType.OPENROUTER,
                baseUrl = AiProviderType.OPENROUTER.defaultBaseUrl,
                modelName = AiProviderType.OPENROUTER.defaultModel,
                enabled = false
            ),
            AiProviderConfig(
                id = "default_ollama",
                name = "Local Ollama",
                providerType = AiProviderType.OLLAMA_LOCAL,
                baseUrl = AiProviderType.OLLAMA_LOCAL.defaultBaseUrl,
                modelName = AiProviderType.OLLAMA_LOCAL.defaultModel,
                enabled = false
            )
        )
    }
}

class SettingsDataStore(private val context: Context) {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val providerListType = Types.newParameterizedType(List::class.java, AiProviderConfig::class.java)
    private val providerListAdapter = moshi.adapter<List<AiProviderConfig>>(providerListType)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val ORGANIZE_TEMPLATE = stringPreferencesKey("organize_template")
        val PRIORITIZE_MUSIC_DBS = booleanPreferencesKey("prioritize_music_dbs")
        val AUTO_FETCH_LYRICS = booleanPreferencesKey("auto_fetch_lyrics")
        val AUTO_FETCH_ARTWORK = booleanPreferencesKey("auto_fetch_artwork")
        val SCAN_MEDIASTORE = booleanPreferencesKey("scan_mediastore")
        val ACTIVE_AI_PROVIDER_ID = stringPreferencesKey("active_ai_provider_id")
        val AI_PROVIDERS_JSON = stringPreferencesKey("ai_providers_json")
    }

    val settingsFlow: Flow<TuneAtlasSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val lang = prefs[Keys.LANGUAGE_MODE]?.let { runCatching { AppLanguageMode.valueOf(it) }.getOrNull() }
            ?: AppLanguageMode.AUTO
        val providersJson = prefs[Keys.AI_PROVIDERS_JSON]
        val providers = if (!providersJson.isNullOrBlank()) {
            runCatching { providerListAdapter.fromJson(providersJson) }.getOrNull()
                ?.takeIf { it.isNotEmpty() } ?: TuneAtlasSettings.defaultProviders()
        } else {
            TuneAtlasSettings.defaultProviders()
        }
        TuneAtlasSettings(
            themeMode = theme,
            languageMode = lang,
            organizeTemplate = prefs[Keys.ORGANIZE_TEMPLATE]
                ?: "{AlbumArtist}/{Album}/{TrackNumber} - {Title}.{ext}",
            prioritizeMusicDatabases = prefs[Keys.PRIORITIZE_MUSIC_DBS] ?: true,
            autoFetchLyricsOnLookup = prefs[Keys.AUTO_FETCH_LYRICS] ?: true,
            autoFetchArtworkOnLookup = prefs[Keys.AUTO_FETCH_ARTWORK] ?: true,
            scanMediaStoreByDefault = prefs[Keys.SCAN_MEDIASTORE] ?: true,
            activeAiProviderId = prefs[Keys.ACTIVE_AI_PROVIDER_ID] ?: providers.first().id,
            aiProviders = providers
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguageMode(mode: AppLanguageMode) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setOrganizeTemplate(template: String) {
        val cleaned = template.trim().ifEmpty { "{AlbumArtist}/{Album}/{TrackNumber} - {Title}.{ext}" }
        context.settingsDataStore.edit { it[Keys.ORGANIZE_TEMPLATE] = cleaned }
    }

    suspend fun setPrioritizeMusicDatabases(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PRIORITIZE_MUSIC_DBS] = enabled }
    }

    suspend fun setAutoFetchLyrics(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_FETCH_LYRICS] = enabled }
    }

    suspend fun setAutoFetchArtwork(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_FETCH_ARTWORK] = enabled }
    }

    suspend fun setActiveAiProvider(id: String) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_AI_PROVIDER_ID] = id }
    }

    suspend fun upsertAiProvider(config: AiProviderConfig): Result<Unit> {
        val urlValidation = validateEndpointUrl(config.baseUrl)
        if (urlValidation.isFailure) return Result.failure(urlValidation.exceptionOrNull()!!)
        val normalizedConfig = config.copy(
            baseUrl = config.baseUrl.trim().trimEnd('/'),
            modelName = config.modelName.trim(),
            name = config.name.trim().ifEmpty { config.providerType.displayName }
        )
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.AI_PROVIDERS_JSON]?.let {
                runCatching { providerListAdapter.fromJson(it) }.getOrNull()
            } ?: TuneAtlasSettings.defaultProviders()
            val updated = current.toMutableList()
            val idx = updated.indexOfFirst { it.id == normalizedConfig.id }
            if (idx >= 0) updated[idx] = normalizedConfig else updated.add(normalizedConfig)
            prefs[Keys.AI_PROVIDERS_JSON] = providerListAdapter.toJson(updated)
            prefs[Keys.ACTIVE_AI_PROVIDER_ID] = normalizedConfig.id
        }
        return Result.success(Unit)
    }

    suspend fun deleteAiProvider(id: String) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.AI_PROVIDERS_JSON]?.let {
                runCatching { providerListAdapter.fromJson(it) }.getOrNull()
            } ?: TuneAtlasSettings.defaultProviders()
            val filtered = current.filterNot { it.id == id }.ifEmpty {
                TuneAtlasSettings.defaultProviders()
            }
            prefs[Keys.AI_PROVIDERS_JSON] = providerListAdapter.toJson(filtered)
            if (prefs[Keys.ACTIVE_AI_PROVIDER_ID] == id) {
                prefs[Keys.ACTIVE_AI_PROVIDER_ID] = filtered.first().id
            }
        }
    }

    companion object {
        fun validateEndpointUrl(rawUrl: String): Result<String> {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Base URL is required."))
            return runCatching {
                val uri = URI(trimmed)
                val scheme = uri.scheme?.lowercase()
                val host = uri.host?.lowercase() ?: throw IllegalArgumentException("Invalid URL host.")
                val isLocalHost = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" ||
                    host.startsWith("192.168.") || host.startsWith("10.")
                if (scheme != "https" && !(scheme == "http" && isLocalHost)) {
                    throw IllegalArgumentException(
                        "Use HTTPS for remote endpoints (HTTP is permitted only for local LAN/Ollama hosts)."
                    )
                }
                trimmed.trimEnd('/')
            }
        }
    }
}
