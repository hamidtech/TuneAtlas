# TuneAtlas Roadmap

## v1.0.0 — Foundation (Implemented)
- [x] Adaptive Material 3 UI (`Dark Studio` & `Light Archival`) with `NavigationBar` / `NavigationRail`
- [x] `Vazirmatn`, `Outfit`, `Plus Jakarta Sans`, and `JetBrains Mono` bundled fonts + Persian/RTL support
- [x] `MediaStore` + `SAF` (`OpenDocumentTree`) scanner supporting 11 audio formats
- [x] Room persistence for tracks, canonical artists/albums, duplicates, review queue, history snapshots, SAF folders, and playlists
- [x] Android Keystore (`AES-256-GCM`) write-only API key storage & Multi-Provider AI Manager
- [x] Free-DB-first lookup pipeline (MusicBrainz, Cover Art Archive, LRCLIB) + OpenAI-compatible AI fallback
- [x] Backup-first tag editor (`ID3v2.4` MP3 + `VorbisComment` FLAC + catalog sidecar) and 1-tap Undo/Rollback
- [x] Duplicate finder, dry-run Folder Organizer, and `tuneatlas_export_v1` JSON Export/Import
- [x] Media3 `MediaSessionService` + `ExoPlayer` with synchronized `.lrc` karaoke lyrics viewer
- [x] GitHub Actions CI & Secrets-based Release workflows

## v1.1.0 — Deep Format Tagging & Audio Fingerprinting (Planned for Codex)
- [ ] Bundle native Chromaprint (`fpcalc` JNI) library for true acoustic waveform fingerprinting + automated AcoustID queries
- [ ] Extend native binary tag writing to M4A/ALAC (`MP4 atoms`), OGG/OPUS (`VorbisComment`), and WAV/AIFF (`RIFF INFO` / `ID3` chunks)
- [ ] Cross-folder SAF document tree move/copy helper with automatic empty-folder cleanup
- [ ] Batch multi-select MusicBrainz/LRCLIB queue worker with rate-limiting (1 req/sec for MusicBrainz)

## v1.2.0 — Audiophile Player Enhancements
- [ ] Built-in 10-band Equalizer (`DynamicsProcessing` / `Equalizer` AudioEffect)
- [ ] ReplayGain tag parsing & volume normalization
- [ ] Android Auto `MediaLibraryService` browse tree support
