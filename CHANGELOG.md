# Changelog

## [1.0.0] - 2026-12-06
### Added
- Initial open-source release of **TuneAtlas** (*Your music. In perfect order.*) by Hamid Jamali.
- Implemented Room database (`tracks`, `artists`, `albums`, `duplicate_groups`, `review_suggestions`, `history_snapshots`, `saf_folders`, `playlists`).
- Implemented MediaStore + SAF audio scanner for MP3, FLAC, WAV, M4A, AAC, OGG, OPUS, WMA, ALAC, and AIFF.
- Implemented Android Keystore AES-256-GCM write-only credential storage for Multi-Provider AI Manager and AcoustID.
- Implemented MusicBrainz, Cover Art Archive, LRCLIB, AcoustID, and OpenAI-compatible network integrations.
- Implemented Media3 `MediaSessionService` player with live `.lrc` lyrics highlighting and queue controls.
- Implemented Library Health Dashboard, Duplicate Finder, Folder Organizer preview/apply, JSON Export/Import Studio, Review Center, and History Undo/Rollback Vault.
- Added Apache 2.0 `LICENSE`, `AGENTS.md`, `ARCHITECTURE.md`, `ROADMAP.md`, `HANDOFF.md`, and `.github/workflows/` CI & Release pipelines.

## [1.0.1] - 2026-12-06
### Added
- Separated all UI copy, placeholders, tabs, dialogs, health labels, scan phases, and snackbar messages into `res/values/strings.xml` (English) and `res/values-fa/strings.xml` (Persian).
- Added a per-language `<bool name="is_rtl">` flag and `LocaleHelper` so switching languages dynamically adapts `LocalLayoutDirection`, typography, placeholders, previews, and screens without interrupting playback, and new languages can be added cleanly.
