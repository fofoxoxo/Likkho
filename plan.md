# Likkho v4.0 Overhaul — Master Plan

> **Architecture Goal:** Transform Likkho into a streamlined, privacy-first **Dual-Space Habit & Secret Vault** native Android app (100% pure Kotlin + Jetpack Compose):
> - **Main Space (`VaultMode.PRIMARY`):** Clean **2-Tab** everyday workspace (**Tab 1: Habit Hub** = Habits + To-Dos + Alarms; **Tab 2: Vault** = Documents + Passwords) with hidden **Quick Notes** unlocked by long-pressing `"Likkho"` in the top header for **5 seconds**, separate **Quick Note** and **To-Do** launcher shortcuts & Quick Settings tiles, strict **To-Do / Alarm-only notifications** (zero notifications for Quick Notes), configurable **To-Do auto-retention cleanup**, and **Hybrid Envelope Backup** (`store_01.lkdb` excluding transient To-Dos).
> - **Second Space (`VaultMode.DECOY` — Secret PIN only, zero biometrics):** Distraction-free **Secret Writing / Long Notes** + **Encrypted Text Files** (`AES-256-GCM`) + hidden `.nomedia` **Multimedia Vault** (Photos, Videos, Audio stored in app-private sandbox for 0 ms playback without runtime media decryption, while keeping phone gallery originals untouched) + **Hybrid Envelope Backup** (`store_02.lkdb`).

---

## Multi-AI Collaborator Rules
1. Always read `plan.md` completely at the start of every session/task and execute **ONLY the next unchecked `[ ]` step** unless explicitly directed otherwise.
2. Preserve strict contracts: `applicationId = "com.likkho.diary"`, release signing setup, `VaultMode.PRIMARY` vs `VaultMode.DECOY` isolation, `LKSTRM01`/`LKSTRM02`/`WIKILOG_VAULT_V1` + legacy SAF path backward compatibility, and byte-for-byte crypto constants (`streamKdfContextPrefix`, `legacyEnvelopeContextSalt`, `kdfIterations`).
3. Maintain `minSdk = 24` / `compileSdk = 35` Kotlin compatibility (avoid API 26+/29+ only calls like `java.time.*` or `MediaMetadataRetriever.use{}` without guards) and keep `npm run build` + `npm run lint` passing after every step.
4. Deliver Debug-ready code during intermediate steps (**Steps 1–6**). Do **NOT** bump version to `4.0.0` until **Step 7** or explicit user order.
5. After finishing any step, mark `[x]` in the checklist below, append a concise entry to the **Progress Log**, and end with a clear **Handoff Summary**.

---

## Implementation Steps

- [x] **Step 1 — Core Foundation: Stealth Naming, v4.0 Models & Encrypted Repo Extensions**
  - Update `VaultConfig.kt` with stealth SAF storage (`.lk_store` shared folder, `store_01.lkdb` Main Space, `store_02.lkdb` Second Space) while keeping cryptographic KDF salts/prefixes (`real_vault.db` / `decoy_vault.db`) and legacy folder/file fallback lookup (`legacySafFolderName`, `legacyDbFilenames`) intact.
  - Update `StreamCryptoEngine.kt` (`resolveSafBackupFileUri`) to search stealth `.lk_store` first and gracefully fall back to legacy `.likkho_backups` / `.likkho_decoy_backups` and legacy filenames.
  - Extend `VaultModels.kt` with `HabitMode` (`BUILD`, `QUIT`, `HISAAB`), `HabitScheduleType` (`DAILY`, `WEEKDAYS`, `WEEKLY_TARGET`), habit tracking fields on `RecurringTracker` (preserving v3 Hisaab inference), `linkedTrackerId` on `StandaloneReminder`, `TodoItem` / `TodoChecklistEntry`, `SecretMediaType` (`PHOTO`, `VIDEO`, `AUDIO`, `TEXT`), `SecretVaultMediaItem`, `VaultBackupBundle.secretMediaItems`, and `EncryptedVaultMetadata` (`usesCustomKey`, `formatVersion`).
  - Extend `NativeVaultRepository.kt` with `todos.enc` CRUD, To-Do Auto-Retention settings (`getTodoRetentionDays` / `setTodoRetentionDays` / `pruneExpiredTodos`), Second Space `.nomedia` multimedia sandbox (`vault_media` & `vault_media_thumbs`) with non-destructive `importSecretMediaFromUri` + bounded thumbnails, `secret_media.enc` CRUD, and metadata fields.

- [x] **Step 2 — Hybrid Envelope Encryption Engine (`LKSTRM03`) & Backup/Restore UX Upgrade**
  - Upgrade `StreamCryptoEngine.kt` to support **`LKSTRM03` Hybrid Envelope Encryption**:
    - Always encrypt backup payload with a random 256-bit File Master Key (FMK).
    - Slot 1 (App-Managed Envelope): FMK wrapped by an app-hardened vault master key so user gets 1-tap encrypted backups without typing a key (unreadable binary garbage outside Likkho).
    - Slot 2 (Optional User Personal Key): FMK wrapped by PBKDF2-derived user passphrase when set, enabling instant post-backup **"Set / Change Personal Encryption Key"** by re-wrapping the tiny header/envelope slots instead of re-encrypting gigabytes of media!
    - Selective Backup Scope: Main Space backup includes `Quick Notes`, `Documents` (`likkho_docs/`), `Passwords`, and `Habit Trackers` (+ habit-linked reminders), excluding transient `To-Dos`. Second Space backup includes Secret Logs, Encrypted Text Files, and Second Space Multimedia Sandbox files.
    - Keep `LKSTRM02`, `LKSTRM01`, and `WIKILOG_VAULT_V1` restore paths 100% intact.
  - Overhaul `BackupRestoreScreen.kt` with clear educational comparison (App-Managed Protection vs Custom Encryption Key benefits), 1-tap instant backup, post-backup **"Add Personal Encryption Key"** flow, and auto-detect restore (instant decrypt if app-managed, passphrase prompt if locked with custom key).

- [x] **Step 3 — Main Space 2-Tab Navigation Shell, 5-Second Long-Press Quick Notes, Shortcuts, Tiles & Strict Notification Routing**
  - Refactor `EverydayShellScreen.kt` from 5 bottom tabs to a clean **2-Tab** navigation bar (**`Habits`** | **`Vault`**) with zero visual mention of Quick Notes or Secret Space.
  - Implement **5-second continuous long-press gesture on the `"Likkho"` word** in the Main Space header (subtle minimal progress/hold detection only once pressed) to open the hidden **Saved Quick Notes Vault** sheet/screen.
  - Wire **separate App Shortcuts & Quick Settings Tiles** in `NativeMainActivity.kt`, `AndroidManifest.xml`, and Quick Settings Tile Services (`LikkhoQuickNoteTileService` vs `LikkhoTodoTileService`):
    - Quick Note Shortcut/Tile -> opens `QuickNoteModal` directly to capture a silent Quick Note.
    - To-Do Shortcut/Tile -> opens `TodoModal` / To-Do composer directly.
  - Enforce **Strict Notification Policy**: strip all notification-pinning & posting logic from `QuickNoteModal.kt` and Quick Note saves (Quick Notes never trigger notifications), while building dedicated persistent/due notifications strictly for **To-Dos** and scheduled **Reminders/Alarms**.

- [x] **Step 4 — Tab 1: Unified Habit Hub (`Today`, `Habits`, `To-Dos`, `Alarms`)**
  - Build unified `HabitHubTabScreen.kt` (consolidating `TrackersTabScreen.kt` and `RemindersTabScreen.kt`) with 4 focused sub-views:
    - **Today** (default): Today's scheduled Habits check-in, Active To-Dos, and Upcoming Alarms.
    - **Habits**: `Build`, `Quit`, and `Hisaab` modes, Streak counter, 30-day Consistency %, interactive Monthly Calendar dot-matrix/quantity log, and optional daily habit reminder time synced to `AlarmManager`.
    - **To-Dos**: Fast task & checklist capture, pin/priority, completion archive, plus respect for Main Space To-Do auto-retention cleanup on load.
    - **Alarms**: Full scheduled one-shot & repeating reminders list with `AlarmManager` exact-alarm handling.

- [x] **Step 5 — Tab 2: Unified Everyday Vault (`Documents | Passwords`) & Settings Overhaul**
  - Build `EverydayVaultTabScreen.kt` merging `DocumentsTabScreen.kt` and `PasswordsTabScreen.kt` under a clean `[ Documents | Passwords ]` top segmented switcher.
  - Update `SettingsScreen.kt` for Main Space **To-Do Auto-Retention** setting (`1 day`, `3 days`, `7 days`, `14 days`, `30 days`, `Never`) with immediate prune summary, clear backup scope indicator (`Quick Notes + Habits + Documents + Passwords`), and neutral copy.

- [x] **Step 6 — Second Space (`VaultMode.DECOY`): Encrypted Long Notes/Text + Hidden `.nomedia` Multimedia Vault**
  - Upgrade `SecretWritingScreen.kt` and create `SecretMediaVaultScreen.kt` for Second Space:
    - Clean segmented sections inside Second Space: **Writing & Text** (existing Secret `DiaryLog` entries + dedicated encrypted text notes/files, AES-256-GCM) and **Media Vault** (**Photos**, **Videos**, **Audio** stored inside private `.nomedia` `vault_media/`).
    - Non-destructive multi-select media import from gallery/files (originals remain untouched on device).
    - Fast low-RAM media browser using cached `<=360px` thumbnails + in-app native full-screen photo viewer, smooth native video player (`VideoView`/ExoPlayer-style Android native playback with controls), and inline audio player with 0 ms startup.
  - Update `BackedUpDiariesScreen.kt` cleanly where needed to reflect stealth `.lk_store` & Second Space backup inspection.

- [x] **Step 7 — Final Polish, Version Bump (`4.0.0`), Verification & Release Prep**
  - Verify `NativeMainActivity.kt` lifecycle, retention pruning trigger, shortcut intents, Dual-Vault isolation, and `.kt` cleanliness across all files (`minSdk = 24` / `compileSdk = 35`).
  - Bump version to `4.0.0` (`versionCode = 26`) across `package.json`, `app/build.gradle.kts`, `src/utils/appUpdateChecker.ts`, `SettingsScreen.kt`, and `.github/workflows/android-debug-apk.yml`.
  - Run `npm run build` and `npm run lint` (`compile_applet` + `lint_applet`) for clean final verification.

---

## Progress Log
- **Initialized:** Deleted legacy `NATIVE_MIGRATION_PLAN.md` and `V3_OVERHAUL_PLAN.md`, created `plan.md` for Likkho v4.0 Overhaul.
- **Step 1 Completed:** Configured stealth SAF naming (`.lk_store/store_01.lkdb` & `store_02.lkdb`) with legacy fallback lookup (`StreamCryptoEngine.kt`, `VaultConfig.kt`), added v4.0 Habit/To-Do/Second-Space Multimedia data models (`VaultModels.kt`), and implemented `todos.enc` CRUD, To-Do Auto-Retention pruning, and `.nomedia` Second Space multimedia sandbox import/thumbnailing (`NativeVaultRepository.kt`).
- **Step 2 Completed:** Implemented `LKSTRM03` Hybrid Envelope Encryption (`StreamCryptoEngine.kt`) with 256-byte dual key slots (App-Managed 1-tap encryption + optional Personal Key lock & instant post-backup envelope re-keying), selective Main/Second Space backup scope (To-Dos excluded, Second Space `secretMediaItems` chunked), legacy `LKSTRM02`/`LKSTRM01`/`WIKILOG_VAULT_V1` restore compatibility, and updated `BackupRestoreScreen.kt` + `NativeVaultRepository.kt`.
- **Step 3 Completed:** Refactored `EverydayShellScreen.kt` to a clean 2-tab Main Space navigation shell (`Habits` | `Vault`) with zero visual hints of Quick Notes or Secret Space, implemented a 5-second continuous hold gesture on `"Likkho"` in the header (showing a minimal hairline progress bar only while held) to open the hidden silent Quick Notes Vault (`NotesTabScreen.kt`), wired separate App Shortcuts (`ACTION_QUICK_NOTE` vs `ACTION_TODO`), Widget buttons, `LikkhoQuickNoteTileService` / `LikkhoTodoTileService`, `TodoReceiver.java` in `.github/workflows/android-debug-apk.yml` + `NativeMainActivity.kt`, created `TodoModal.kt` + `TodoNotificationScheduler.kt`, and stripped all notification pinning/posting from `QuickNoteModal.kt` & Quick Note saves.
- **Step 4 Completed:** Built unified `HabitHubTabScreen.kt` (replacing `TrackersTabScreen.kt` and integrating `RemindersTabScreen.kt`) with 4 focused sub-views (`Today` default feed, `Habits`, `To-Dos`, `Alarms`); added `Build` / `Quit` / `Hisaab` habit modes, schedule filtering (`Daily`, `Weekdays`, `Weekly Goal`), `Calendar`-based streaks & 30-day consistency %, interactive monthly calendar dot-matrix/quantity log, optional daily habit alarm syncing via `ReminderAlarmScheduler`, inline + modal To-Do & interactive checklist management via `TodoNotificationScheduler` with auto-retention cleanup on load, and wired `HabitHubTabScreen` cleanly into `EverydayShellScreen.kt` plus `linkedTrackerId` preservation/`HABIT` badge in `RemindersTabScreen.kt`.
- **Step 5 Completed:** Created `EverydayVaultTabScreen.kt` merging `DocumentsTabScreen.kt` and `PasswordsTabScreen.kt` under a `[ Documents | Passwords ]` segmented switcher with item counts and `BackHandler` sub-section support, and wired it into `EverydayShellScreen.kt`; updated `SettingsScreen.kt` (and `NativeMainActivity.kt` `onTodosUpdated`) with Main Space To-Do Auto-Retention selector (`1 day`, `3 days`, `7 days`, `14 days`, `30 days`, `Never`) featuring immediate expiry pruning, notification cancellation/resync, and live prune summary, plus explicit Main Space `BACKUP SCOPE` indicator (`Quick Notes · Habits · Documents · Passwords`, excluding local-only To-Dos) and neutral `LKSTRM03` / `.lk_store` copy.
- **Step 6 Completed:** Created `SecretMediaVaultScreen.kt` (`SecretMediaVaultScreen` + `SecretEncryptedTextFilesSection`) with non-destructive multi-select media & `.txt`/`.md` import into private `.nomedia` `vault_media/` (`vault_media_thumbs/` `<=360px` thumbnails), full-screen EXIF-aware pinch-zoom photo viewer, native `VideoView` player with scrub/mute/seek controls, inline `MediaPlayer` audio playback with 0 ms startup, and AES-256-GCM encrypted long text notes (`secret_media.enc`); upgraded `SecretWritingScreen.kt` with top `[ Writing & Text | Media Vault ]` segmentation (`Reflections` + `Encrypted Text` sub-tabs) and `BackHandler` navigation; updated `BackedUpDiariesScreen.kt` for `.lk_store` & `LKSTRM03` Hybrid `inspectSafBackup` 1-tap App-Managed unlock and Second Space `secretMediaItems` counts; and wired `secretMediaItems` hydration/restore/reset lifecycle in `NativeMainActivity.kt`.
- **Step 7 Completed:** Verified `NativeMainActivity.kt` lifecycle, startup/unlock `pruneExpiredTodos` retention trigger, separate Quick Note vs To-Do shortcut/tile intents, Dual-Vault isolation, and `minSdk = 24` / `compileSdk = 35` Kotlin cleanliness across all 27 `.kt` source files; bumped version to `4.0.0` (`versionCode = 26`) across `package.json`, `app/build.gradle.kts`, `src/utils/appUpdateChecker.ts`, `SettingsScreen.kt`, and `.github/workflows/android-debug-apk.yml` (with v4.0.0 APK/AAB release targets); and verified `npm run build` (`compile_applet`) and `tsc --noEmit` (`lint_applet`) pass cleanly.
- **Post-Step Update Completed:** Replaced Main Space `Habits` tab with `Quick Notes` in `EverydayShellScreen.kt` (removing the 5-second hidden header hold and adding a header `To-Dos` drawer); removed all checklists, checkboxes, task labels, and done toggles from `NotesTabScreen.kt`, `QuickNoteModal.kt`, `TodoModal.kt`, and `TodoNotificationScheduler.kt`; updated Quick Notes launcher shortcut & Quick Settings tile names strictly to `Quick Notes` while keeping a separate `To-Dos` shortcut, widget action, and Quick Settings tile (`LikkhoTodoTileService`); and updated `SettingsScreen.kt` backup scope text (`Quick Notes · Documents · Passwords`).
