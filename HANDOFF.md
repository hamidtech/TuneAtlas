# Engineering Handoff Notes (`HANDOFF.md`)

This document explicitly records what is implemented and verified in TuneAtlas v1.0.0 versus technical limitations intended for subsequent development in **Codex**.

## Implemented & Verified in v1.0.0
- **Database & State Layer**: Complete Room schema (`TuneAtlasDatabase`), DAOs, `TuneAtlasRepository`, and `TuneAtlasViewModel`.
- **Storage Scanning**: `LibraryScanner` scans `MediaStore.Audio.Media` and persisted SAF `DocumentFile` trees, extracting metadata and embedded artwork via `MediaMetadataRetriever` and computing SHA-256 partial content hashes.
- **Security**: `KeystoreSecretManager` encrypts user API keys via `AndroidKeyStore` (`AES/GCM/NoPadding`), storing ciphertext in DataStore and exposing only non-reversible masked hints (`Encrypted ••••xxxx`).
- **Tag Editing & Rollback**: `AudioTagAndFileManager` creates backup copies and `HistorySnapshotEntity` records before every mutation. Native binary UTF-8 tag writing is implemented for **MP3 (`ID3v2.4`)** and **FLAC (`VorbisComment`)** when the underlying URI provides write access (e.g., SAF-granted files).
- **Network Integrations**: Retrofit/OkHttp clients for MusicBrainz, Cover Art Archive, LRCLIB, AcoustID, and OpenAI-compatible AI endpoints.
- **Media3 Player**: `TuneAtlasPlaybackService` (`MediaSessionService`) + `PlaybackController` + `NowPlayingOverlay` with live `.lrc` timestamp highlighting.
- **Localization & UI**: Bundled `Outfit`, `Plus Jakarta Sans`, `Vazirmatn`, and `JetBrains Mono` fonts, Persian/Arabic Unicode normalization, RTL-aware text rendering, Dark/Light themes, and adaptive `NavigationBar`/`NavigationRail`.

## Known Technical Limitations (Next Milestones for Codex)
1. **AcoustID Audio Waveform Fingerprinting**:
   - `AcoustIdApi` and encrypted AcoustID client-key storage are wired, and a lightweight metadata stub (`audioFingerprintStub`) is generated during scan.
   - **Limitation**: True acoustic fingerprint generation requires bundling a native **Chromaprint (`libchromaprint.so` / `fpcalc`)** JNI binary + PCM decoder (`MediaExtractor` + `MediaCodec`), which is not included in the pure-Kotlin v1.0.0 foundation. Calling AcoustID directly requires providing a Chromaprint string.
2. **Native Binary Tag Writing Beyond MP3 & FLAC**:
   - **MP3** (`ID3v2.4`) and **FLAC** (`VorbisComment`) write tags directly into writable file streams.
   - **Limitation**: `WAV`, `M4A`, `AAC`, `OGG`, `OPUS`, `WMA`, `ALAC`, and `AIFF` currently save tag edits into the TuneAtlas Room catalog + backup snapshots rather than rewriting container atoms/headers natively. Writing tags directly into MediaStore-only URIs on Android 11+ also requires SAF folder permission or `MediaStore.createWriteRequest`.
3. **Cross-Directory SAF Folder Moves**:
   - `AudioTagAndFileManager.applyOrganizePlan` safely renames filenames in-place on SAF documents and updates normalized paths in the catalog, with full backup & rollback. Moving physical files across newly created nested subdirectories (`Artist/Album/`) via `DocumentsContract.moveDocument` across arbitrary SAF providers is marked for v1.1.0.
4. **MusicBrainz Rate Limiting**:
   - Single-track lookups work immediately; batch auto-lookup across hundreds of tracks should enforce MusicBrainz's 1 request/second rate limit inside a dedicated `WorkManager` queue worker.
5. **Emulator / Network Verification**:
   - Automated verification in this environment covers Gradle compilation and local JVM/Robolectric tests (`ExampleRobolectricTest`). Live device audio playback and live remote API calls to MusicBrainz/LRCLIB/user AI endpoints should be tested on a physical Android device or connected emulator.
