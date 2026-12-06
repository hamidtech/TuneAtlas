# TuneAtlas Architecture

## Architectural Overview

TuneAtlas uses **MVVM + Repository Pattern** with **Jetpack Compose** and unidirectional data flow (`StateFlow`).

```
UI (Compose Screens & Media3 Controls)
        │
        ▼
TuneAtlasViewModel (StateFlow + Coroutines)
        │
        ▼
TuneAtlasRepository
   ├── Room Database (TuneAtlasDatabase)
   ├── DataStore + Android Keystore (SettingsDataStore, KeystoreSecretManager)
   ├── MediaStore + SAF Scanner (LibraryScanner, LibraryScanWorker)
   ├── Backup-First Tag & File Engine (AudioTagAndFileManager)
   ├── Network Clients (MusicBrainz, Cover Art Archive, AcoustID, LRCLIB, OpenAI-Compat)
   └── JSON Exchange (MetadataExchangeManager)
```

## Database Schema (Room)
- `tracks`: Indexed audio files, technical audio properties, tags, lyrics, health score, MusicBrainz/AcoustID/LRCLIB identifiers, content hash, and quarantine flag.
- `artists` & `albums`: Normalized canonical artist and album aggregates supporting Persian/Unicode matching.
- `duplicate_groups`: Hash and metadata/duration duplicate clusters with reclaimable byte estimates.
- `review_suggestions`: Pending/Approved/Rejected/Applied metadata, lyrics, and cover art proposals.
- `history_snapshots`: Before/after JSON snapshots and physical backup paths for 1-tap rollback.
- `saf_folders`: Persisted SAF `OpenDocumentTree` URIs.
- `playlists` & `playlist_tracks`: User-created playlists.

## Security Model
- `KeystoreSecretManager` generates a 256-bit `AES/GCM/NoPadding` key inside `AndroidKeyStore`.
- Secrets are encrypted with a fresh random 12-byte IV per save and stored in `tuneatlas_keystore_secrets` DataStore.
- Plaintext keys are only decrypted transiently in memory inside `MusicMetadataNetworkClient` during outbound HTTP calls and are never exposed to ViewModels, UI state, logs, or JSON exports.
- Remote AI endpoints enforce `https://`, permitting `http://` strictly for local LAN/Ollama development hosts (`localhost`, `127.0.0.1`, `10.0.2.2`, `192.168.*`, `10.*`).
