# TuneAtlas

**Your music. In perfect order.**  
*Open-source, local-first Android music library manager, metadata archivist, duplicate finder, lyrics & artwork curator, and Media3 player.*

Developed by **Hamid Jamali** • Licensed under **Apache 2.0**

---

## Features

- **Unified Storage Scanning**: Scans internal audio storage (`MediaStore`) and user-selected internal/SD card directories (`Storage Access Framework` with persistent tree URIs) via `LibraryScanner` and `WorkManager`.
- **Broad Format Support**: Indexes `MP3`, `FLAC`, `WAV`, `M4A`, `AAC`, `OGG`, `OPUS`, `WMA`, `ALAC`, and `AIFF`.
- **Metadata Editor & Backup-First Tag Writing**: Full tag editing (`Title`, `Artist`, `Album`, `Album Artist`, `Track #`, `Disc #`, `Year`, `Genre`, `Comment`, `Lyrics`), native UTF-8 `ID3v2.4` (MP3) & `VorbisComment` (FLAC) writes, zero-permission Photo Picker cover art selection, and SAF file renaming.
- **Database-First Identification Pipeline**: Prioritizes **MusicBrainz**, **Cover Art Archive**, **LRCLIB** (synced `.lrc` & plain lyrics), and **AcoustID** before falling back to AI.
- **Multi-Provider AI Manager (BYOK)**: Supports OpenAI-compatible, OpenRouter, Groq, Local Ollama, and custom endpoints. API keys are encrypted via **Android Keystore** (`AES-256-GCM`) and are write-only (never revealed after saving).
- **JSON Export / Import Studio**: Export low-health or full library metadata in `tuneatlas_export_v1` JSON for external LLMs/scripts and import corrected patches straight into the **Review Center**.
- **Library Health Dashboard & Duplicate Finder**: Circular health score gauge, issue diagnostics, exact content hash + metadata/duration duplicate detection, and reversible duplicate archiving.
- **Folder Organizer**: Dry-run path preview with customizable templates (e.g. `{AlbumArtist}/{Album}/{TrackNumber} - {Title}.{ext}`) and conflict detection.
- **Review Center & History Vault**: Side-by-side proposal diffs and 1-tap **Undo / Rollback** backed by snapshots and physical file backups.
- **Media3 Music Player**: Background `MediaSessionService` with `ExoPlayer`, lockscreen controls, live synchronized `.lrc` lyrics viewer (tap-to-seek), queue, shuffle, repeat, and speed control.
- **International & RTL Localization**: All UI copy, placeholders, previews, tabs, dialogs, and status messages are isolated in `res/values*/strings.xml` (`values/` English, `values-fa/` Persian) with a per-language `<bool name="is_rtl">` flag. Bundled `Vazirmatn`, `Outfit`, `Plus Jakarta Sans`, and `JetBrains Mono` fonts, Persian/Arabic normalization (`ي`→`ی`, `ك`→`ک`), per-line `RtlAwareText`, and Dark Studio / Light Archival themes work seamlessly across languages.

## Adding a New Language

1. Copy `app/src/main/res/values/strings.xml` to `app/src/main/res/values-<bcp47>/strings.xml` (for example `values-ar`, `values-de`, `values-fr`).
2. Set `<bool name="is_rtl">true</bool>` for RTL languages or `false` for LTR languages.
3. Add a matching entry to `AppLanguageMode` in `app/.../domain/model/AudioModels.kt`. All screens, placeholders, and RTL/LTR layout directions update automatically without touching feature code.

## Build & Test

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

See [ARCHITECTURE.md](ARCHITECTURE.md), [ROADMAP.md](ROADMAP.md), and [HANDOFF.md](HANDOFF.md) for full technical documentation.

---
*Made with ❤️ Hamid*
