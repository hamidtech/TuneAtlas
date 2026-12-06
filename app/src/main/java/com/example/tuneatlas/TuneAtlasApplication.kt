package com.example.tuneatlas

import android.app.Application
import com.example.tuneatlas.data.json.MetadataExchangeManager
import com.example.tuneatlas.data.local.db.TuneAtlasDatabase
import com.example.tuneatlas.data.network.MusicMetadataNetworkClient
import com.example.tuneatlas.data.preferences.SettingsDataStore
import com.example.tuneatlas.data.repository.TuneAtlasRepository
import com.example.tuneatlas.data.scanner.LibraryScanner
import com.example.tuneatlas.data.tags.AudioTagAndFileManager
import com.example.tuneatlas.player.PlaybackController
import com.example.tuneatlas.security.KeystoreSecretManager

class AppContainer(application: Application) {
    val database: TuneAtlasDatabase by lazy { TuneAtlasDatabase.getInstance(application) }
    val secretManager: KeystoreSecretManager by lazy { KeystoreSecretManager(application) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(application) }
    val libraryScanner: LibraryScanner by lazy { LibraryScanner(application, database) }
    val tagAndFileManager: AudioTagAndFileManager by lazy { AudioTagAndFileManager(application, database) }
    val networkClient: MusicMetadataNetworkClient by lazy { MusicMetadataNetworkClient(secretManager) }
    val jsonExchange: MetadataExchangeManager by lazy { MetadataExchangeManager() }

    val repository: TuneAtlasRepository by lazy {
        TuneAtlasRepository(
            database = database,
            scanner = libraryScanner,
            tagAndFileManager = tagAndFileManager,
            networkClient = networkClient,
            jsonExchange = jsonExchange,
            settingsDataStore = settingsDataStore,
            secretManager = secretManager
        )
    }

    val playbackController: PlaybackController by lazy { PlaybackController(application) }
}

class TuneAtlasApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
