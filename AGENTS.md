# TuneAtlas — Agent & Contributor Instructions (`AGENTS.md`)

This repository contains **TuneAtlas** (*Your music. In perfect order.*), an open-source, local-first Android music library manager and player developed by **Hamid Jamali** under the Apache 2.0 License.

## Core Engineering Rules
1. **Local-First & Non-Destructive**:
   - Never silently modify, rename, move, or delete user audio files.
   - Always create a backup file/snapshot (`HistorySnapshotEntity` + `AudioTagAndFileManager`) before mutating tags, filenames, or duplicate status.
   - Route uncertain metadata, lyrics, artwork, AI suggestions, and JSON imports through `ReviewCenterScreen` (`review_suggestions` table) for explicit user approval.
2. **Free Music Databases First**:
   - Query **MusicBrainz**, **Cover Art Archive**, **LRCLIB**, and **AcoustID** before calling any paid or user-configured AI endpoint.
3. **Credential Security**:
   - User-entered API keys (AI providers, AcoustID) MUST be encrypted using `KeystoreSecretManager` (`AndroidKeyStore`, AES-256-GCM).
   - Saved keys MUST NEVER be displayed or exported in plaintext after saving.
   - Never commit `.env`, `*.jks`, `*.keystore`, or `google-services.json`.
4. **Internationalization, Unicode, Persian & RTL**:
   - All user-facing text, placeholders, empty states, status/snackbar messages, and enum labels live in `res/values/strings.xml` and `res/values-<lang>/strings.xml` (e.g., `res/values-fa/strings.xml`).
   - Each language directory MUST define `<bool name="is_rtl">true|false</bool>`. `LocaleHelper.resolveEnvironment` reads `is_rtl` to drive `LocalLayoutDirection`, localized `Context`, and `Configuration` across the entire app without restarting playback.
   - To add a new language, add `res/values-<lang>/strings.xml` (including `is_rtl`) and register an entry in `AppLanguageMode` in `AudioModels.kt`; all features remain intact.
   - Preserve UTF-8 across ID3v2.4, VorbisComment, Room, and JSON exchange, and use `TextAndHealthUtils.normalizePersianAndUnicode` + `RtlAwareText` for mixed-script track titles and lyrics.
5. **Architecture & UI**:
   - Kotlin + Jetpack Compose + Material 3 + MVVM (`TuneAtlasViewModel`) + Repository (`TuneAtlasRepository`) + Room + DataStore + WorkManager + Media3.
   - Keep files modular (< 500 lines) and avoid breaking `com.hamidtech.tuneatlas` applicationId or `com.example` namespace.

## Build & Verification Commands
- Unit & Robolectric tests: `gradle :app:testDebugUnitTest`
- Lint check: `gradle :app:lintDebug`
- Debug APK: `gradle :app:assembleDebug`
- Release APK / Bundle: `gradle :app:assembleRelease :app:bundleRelease`
