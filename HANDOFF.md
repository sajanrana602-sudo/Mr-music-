# Mr Music — Complete Project Handoff / Restore Guide

> **Purpose:** This file lets a fresh AI agent (e.g. after clearing AntiGem data and reinstalling) restore this exact Android project from the GitHub repo link and **continue from the current state — NOT rebuild from scratch**.
>
> **Repository:** `https://github.com/sajanrana602-sudo/Mr-music-.git` (note the trailing hyphen)
> **Owner / GitHub user:** `sajanrana602-sudo`
> **Firebase project:** `mr-music-ai` (`app/google-services.json` is committed, package `com.mrmusic.player`)
> **Current version:** `versionCode = 31`, `versionName = "1.0.31"`, latest release tag `v1.0.31`
> **Current HEAD:** tip of `main` (39 commits, all pushed; check `git rev-parse --short HEAD`; working tree clean as of 2026-12-23)
> **License:** GPL-3.0 (links NewPipeExtractor v0.27.2 — any distributed build must stay GPL-3.0 and publish source)

---

## 1. Restore on a fresh AntiGem install (do this first)

1. Authenticate GitHub CLI if needed (`gh auth login`) — required for `gh release` operations.
2. Clone the repository:
   ```sh
   cd /data/user/0/ai.antigem/files/home/AndroidProjects
   git clone https://github.com/sajanrana602-sudo/Mr-music-.git mr-music
   cd mr-music
   ```
   (If the directory already exists: `git pull --ff-only origin main`.)
3. Build, test, and install with the Android SDK/Gradle shim used in AntiGem:
   ```sh
   adev ./gradlew :app:compileDebugKotlin --console=plain
   adev ./gradlew testDebugUnitTest assembleDebug --console=plain
   cp app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/mr-music-debug.apk
   termux-open /sdcard/Download/mr-music-debug.apk
   ```
   `adb` is not available in this environment; installs go through Android's installer via `termux-open`.
4. Optional debug self-test via broadcast receiver (`app/src/debug/java/.../DiagReceiver.kt`):
   ```sh
   am broadcast -a com.mrmusic.player.DIAG -n com.mrmusic.player/.diag.DiagReceiver
   cat /sdcard/Download/mrmusic-diag.txt
   ```
   Verifies library indexing, extraction, ZIP/device/online playback READY and online feed count.
5. **Everything needed to compile is in this repo:** Gradle wrapper (`gradlew`, `gradle-wrapper.jar`, `gradle-wrapper.properties`), version catalog (`gradle/libs.versions.toml`), 44 drawable slots (`app/src/main/res/drawable/`), `ic_launcher.xml`, `strings.xml`, `themes.xml`, `file_paths.xml`, `app/google-services.json`, `.antigem/run.json`, `.github/workflows/build.yml`, `LICENSE`, `ASSET_MAPPING.md`.
   **No `bundle.zip` is required or wanted** — see §5 "Critical constraints".

---

## 2. What the user wants (core objective & preferences)

- One merged, endless, easy-to-browse music experience: **offline/device library + online (YouTube Music + JioSaavn)** in the same flow; latest/trending online songs shown before search.
- **Home must be packed with tap-to-browse options** so songs can be found without typing: Trending & New, Mood, Category, Era/Year, Artists — tapping any chip loads matching songs (online + offline) immediately on the Search results screen.
- All controls, tabs, buttons, menus must work; smooth Mochy-style cosmic-aurora UI/animations.
- Reliable playback of every song type (ZIP/device/online/download) and fast perceived loading.
- In-app GitHub **Check for updates → Update now** must show and install the newest release every time a fix is implemented.
- Keep app free / personal use; only free GitHub/Firebase capabilities.
- **Bundle ZIP must stay completely removed** (assets + all UI naming/options).
- User works **batch-wise**, gives full authority to choose priorities, and speaks Hinglish. Deliverables each batch: build + unit tests pass, commit & push `main`, bump `versionCode`/`versionName`, create/update GitHub **latest** release with `app-debug.apk` + SHA-256 in notes, copy APK to `/sdcard/Download/mr-music-debug.apk`.
- **Never rebuild from scratch** — always continue from `main` HEAD.

---

## 3. Current architecture & file map (114 tracked files)

```
app/src/main/java/com/mrmusic/player/
  MrMusicApp.kt                 Application + AppContainer (manual DI: archive, deviceScanner,
                                settings, Room library, extraction, dataSourceFactory, http,
                                online, lastFm, lyrics, health, update, versionName)
  core/model/Models.kt          Track, LyricLine, Screen (HOME, SEARCH, NOW_PLAYING, QUEUE,
                                MATRIX, SETTINGS, DOWNLOADS, PLAYLISTS), HomeFilter
                                (ALL/ARTISTS/ALBUMS/GENRE/LIKED/DOWNLOADED), SortMode,
                                SearchFilter, AppSettings, ArchiveInfo, HealthReport,
                                UpdateInfo, Playlist, UiState, DEFAULT_GITHUB_OWNER
  core/model/OnlineModels.kt    OnlineTrack(id,source,title,artist,album,durationMs,
                                artworkUrl,extraUrl), StreamSource, OnlinePage, ArtistInfo
  core/util/Utils.kt            Fmt, cleanTag, entryId, semanticVersionParts, isNewerVersion,
                                parseLyrics, activeLyricIndex, etc.
  data/ai/GeminiService.kt      Firebase AI Gemini (gemini-2.0-flash) wrapper
  data/db/                      Room MusicDatabase (MIGRATION_1_2), TrackEntity, LibraryDao
  data/health/AssetRegistry.kt  44 drawable slot constants + lookup
  data/health/HealthChecker.kt  drawable/library health report (no asset ZIP check)
  data/online/OnlineRepository.kt   Merges JioSaavn + YouTube, dedupe, 30-min stream URL cache,
                                quality filter (mashup/megamix/nonstop/jukebox/8d/slowed/
                                reverb/tiktok/reels/shorts/status/ringtone/nightcore/
                                bass boosted/etc.), paged latest/search
  data/online/JioSaavnProvider.kt  JioSaavn search/resolve
  data/online/YouTubeProvider.kt   NewPipeExtractor kiosk/search (30s-15m songs only)/resolve
  data/online/LastFmClient.kt      Artist info
  data/online/LyricsProvider.kt    LRCLIB synced/plain lyrics fetch (added v1.0.28)
  data/repository/LibraryRepository.kt  upsert/insert/replace/deleteById, tracksFlow
  data/repository/SettingsRepository.kt SharedPreferences + persisted watchLater/playlists JSON
  data/repository/ExtractionManager.kt  LRU temp audio cache (clear/stats/trim)
  data/scanner/ArchiveManager.kt  local ZIP index/extract, usePickedZip; bundled asset removed
  data/scanner/DeviceMusicScanner.kt, Mp3TagReader.kt  MediaStore + ID3 tag parsing
  data/updater/UpdateRepository.kt   GitHub releases check (API + redirect fallback),
                                download (primary + releases/latest/download/app-debug.apk
                                fallback), SHA-256 verify, FileProvider install
  playback/PlaybackService.kt    Media3 MediaSessionService
  playback/ZipCacheDataSource.kt Critical fix: delegates read/close/getUri/transferListener
                                to active source (file for mrmusic:// ZIP, DefaultDataSource
                                for content:// and https://) — restored device/online playback
  ui/MainActivity.kt            Compose host, ZIP picker, storage permission,
                                POST_NOTIFICATIONS runtime request (Android 13+)
  ui/MainRoot.kt                AnimatedContent screen routing, MiniPlayer, BottomNav,
                                dialogs (Placement, Update, TrackMenu, OnlineTrackMenu,
                                PlaylistDetail, PlaylistPicker), snackbar
  ui/MainViewModel.kt           All state & actions: playback/queue, online search/latest/
                                paging, tags, downloads, playlists, watch later, likes,
                                recent/AI/lyrics/sleep timer/speed/share/update/persistence
  ui/components/                Common.kt, Dialogs.kt, Live.kt (lyrics + waveform),
                                Motion.kt, Visualizer.kt
  ui/screens/HomeScreen.kt      BROWSE MUSIC chip rows + Quick Access + Filters +
                                Recently Played / Because you played / With you /
                                Downloaded / Watch Later / Playlists / LATEST ONLINE
  ui/screens/SearchScreen.kt    Local + online results, source chips, infinite scroll,
                                artist/album grouping, sorting
  ui/screens/LibraryScreens.kt  DownloadsScreen + PlaylistsScreen (added v1.0.29)
  ui/screens/NowPlayingScreen.kt, QueueLyricsScreen.kt, ArchiveMatrixScreen.kt,
  ui/screens/OnlineSearchScreen.kt, SettingsScreen.kt
  ui/theme/                     Aurora cosmic glass theme, motions, LocalAccent
  res/drawable/                 44 PNG slots + ic_launcher.xml + ic_like_heart.xml
  res/values/strings.xml, themes.xml; res/xml/file_paths.xml
app/google-services.json        Firebase `mr-music-ai` config (committed)
.antigem/run.json               AntiGem terminal configurations
.github/workflows/build.yml     CI signed release (uses GitHub Secrets for keystore)
app/src/debug/.../DiagReceiver.kt  Debug diagnostics
app/src/test/...                UtilsTest, OnlineProbeTest, Mp3TagReaderTest
```

---

## 4. Complete chronological history of user prompts, decisions & changes

Every prompt/request from the user and the corresponding commits are preserved below so a new agent knows **why** things are the way they are.

### Initial scaffold & visual foundation (2026-12-20, commits `9f00a7d`..`4d32864`)
- User asked to build **Mr Music** Android app from Mochy-style reference screenshots (cosmic-aurora glassmorphism), Kotlin + Jetpack Compose + Media3, offline ZIP MP3 playback with 44 custom drawables and metadata/tags/lyrics indexing, Room cache, LRU extraction, Archive Matrix, Settings, Now Playing with orbital disc/visualizer/lyrics.
- Built full native Compose UI (not HTML), Room DB, ZIP stream indexer, ID3/MP3 tag reader, ZipCacheDataSource, Media3 playback service, 44 drawable slots, health check, first-run placement dialog, animations (springs, staggered entrances, orbital rings, animated nav), device library scan, cover accents, system-bar insets. GPL-3.0 LICENSE added.
- Commits: `9f00a7d`, `bca1de0`, `264abd5`, `9dacc4e`, `4d32864`, `2a06ed8`, `6524fb8`.

### Online streaming, merged feed & playback fixes (2026-12-20, `ce8ee04`..`2b7d23e`)
- User requested online music too + one merged endless experience, fixing broken playback/buttons.
- Added **YouTube Music (NewPipeExtractor v0.27.2, GPL-3.0)** + **JioSaavn** providers, `OnlineRepository` merge/dedupe/paging, `OnlineTrack`/`StreamSource`, last.fm artist info, GPL-3.0 license.
- Merged online/offline Home & Search, preloaded latest online feed, endless scroll, working track `⋯` menus, Quick Access cards, theme cycle, visualizer/lyrics toggles, equalizer panel, download action, update owner (`DEFAULT_GITHUB_OWNER = "sajanrana602-sudo"`).
- Fixed: `ZipCacheDataSource` delegating `read/close/getUri/transferListener` (critical — restored device + online playback; diag confirmed READY for ZIP, device, YouTube, JioSaavn), music-only trending (no lives), device mime filtering, auto-skip on player error, `latest()` fallback to `search("trending music")`, isolated `vm.position` StateFlow to avoid full recomposition, diag harness.
- Commits: `ce8ee04`, `2c48c08`, `9ddd9c5`, `2b7d23e`, `4fee57c`.

### Futuristic feature batches 1–4 (2026-12-21, `b3dada0`..`bf2f224`)
- User wanted smooth Mochy-style futuristic features, quick filter chips, working options.
- Batch 1: Recently Played, "Because you played X", "With you", ambient waveform; bigger quick chips; quick chips moved to top + All Songs.
- Batch 2: Likes/Favorites + Liked filter, basic playlists, recent search chips, online dedupe by ID.
- Batch 3: ambient night mode, Watch Later for online tracks, export/import library JSON, clear recent.
- Accessibility: `AssetIcon` contentDescriptions for TalkBack.
- Gemini AI: Ask AI natural search, AI Suggest, AI Playlist, AI DJ Mix via Firebase (`Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel("gemini-2.0-flash")`, `com.google.firebase.Firebase` + `com.google.firebase.ai.ai`, Firebase BoM 35.3.0 + `firebase-ai` + `firebase-appcheck-debug`, google-services plugin 4.4.3).
- Playback extras: sleep timer, speed, share, Now Playing like.
- Sorting (Default/Title/Artist/Duration), queue save/clear, Watch Later section, artist tap-to-search.
- Commits: `b3dada0`, `96ac7d2`, `fddcf66`, `c4bc156`, `5cf5a03`, `491adc6`, `6fb8ce9`, `b16b543`, `17b8bd8`, `bf2f224`.

### Browse tags, quality filtering, speed & OTA versioning (2026-12-22, `d147c81`..`90730d2`)
- User: "mashup and top hits tik tok hits aise type ke hi jyada song aa rha h or song jaldi load v nhi ho rha"; "top me nhi dikh rha… or v option bohot sare add karne… tap karne ke bad iska ek alg screen ho".
- Moved **BROWSE BY TAGS** to very top of Home; 20 square tags; `vm.openTag(q, label)` opens Search screen immediately with matching songs (`searchOnline(q, immediate = true)` — removed 450 ms delay).
- `OnlineRepository.filterQuality()` blocks mashup/megamix/nonstop/jukebox/8d/slowed/reverb/tiktok/reels/shorts/status/ringtone/sped-up; JioSaavn added to latest feed; YouTube `latest()` fallback changed to `"latest hindi songs official"`; YouTube search filters duration 30..900s.
- User: "check for updates pe tap karne se update ka option kyu nhi aa rha" → discovered `versionCode = 1`, `versionName = "1.0"` and release overwritten on same `v1.0` tag. Bumped to `1.0.18` (code 18), created new **latest** tag `v1.0.18` with `app-debug.apk`. Rule established: **every batch must bump version + create new latest release**, otherwise in-app updater never sees an update.
- Commits: `d147c81`, `de7b6fd`, `90730d2`, release `v1.0`.

### 20-point audit + Batch 1 (2026-12-22, `ffd2a0f`)
- User asked to check and list everything missing/broken, then "first 4 chize khud decide karo", then "next batch start karo".
- Audit delivered (20 items: downloads not in library, playlist detail, watch later manage, duplicate download icon, search filters, "Genre (MP3)" mislabel, notification permission, lyrics, AI status, equalizer, queue reorder, share, downloads screen, playlist screen, artist/album pages, lyrics fetch, Firebase login, notifications, sorting, real genre catalog).
- Fixed: `downloadOnline()` now inserts saved track into Room library (`container.library.insert(saved)`); Downloads filter + "DOWNLOADED / SAVED OFFLINE" Home section; `PlaylistDetailDialog` (open/play all/rename/delete/remove track); `HomeFilter.DOWNLOADED`; Search artist/album grouping; "MP3" label; Now Playing download icon online-only.
- Version `1.0.19` / release `v1.0.19`. Commit `ffd2a0f`.

### Batch 2 (2026-12-22, `745e2ed`)
- `PlaylistPickerDialog` + "Add to playlist" in track menu, playlist rename field, Now Playing source-aware status pill, "Save & add to playlist" for online tracks.
- Version `1.0.20` / release `v1.0.20`. Commit `745e2ed`.

### Batch 3 (2026-12-22, `0f60247`)
- `SettingsRepository.saveWatchLater/loadWatchLater` + `savePlaylists/loadPlaylists`, `MainViewModel.loadPersistedCollections()` in `init`, `persistWatchLater()`/`persistPlaylists()` on mutations; Watch Later rows with Play/Remove; persisted playlists.
- Version `1.0.21` / release `v1.0.21`. Commit `0f60247`.

### Batch 4 (2026-12-22, `cfcbb75`, `ea601d4`)
- Fixed downloaded file playback URI in `mediaItemFor()` (`Uri.fromFile(File(path))` for absolute paths; keep `content://`, `file://`, `http`), duplicate download avoidance, save-online-and-add-to-playlist.
- Better latest feed queries (new bollywood/hindi/punjabi/trending mix), stronger quality block list, Home "LATEST ONLINE" **REFRESH** retry.
- Versions `1.0.22` (`cfcbb75`), `1.0.23` (`ea601d4`) / releases `v1.0.22`, `v1.0.23`.

### Batch 5 + in-app update rate limit fix (2026-12-22, `bba1965`)
- User: "update now pe tap kar rha hu to update load ho rha h fr update failed rate limit something".
- `UpdateRepository.check()`: API with User-Agent + `checkViaRedirect()` fallback (GitHub `/releases/latest` redirect resolves tag; constructs direct APK URL), clearer 403/404 messages, `extractChecksum()` restored, APK download uses User-Agent.
- Home Artists/Albums grouped browse (tap to open songs), delete downloaded song (`LibraryDao.deleteById` + file deletion) in track menu, playlist removal persistence fix.
- Version `1.0.24` / release `v1.0.24`. Commit `bba1965`.

### Batch 6 + "remove bundle.zip completely" (2026-12-22, `37a8f90`, `7977af7`)
- Queue labels no longer hardcoded to `bundle.zip`, Downloads "PLAY ALL", Downloads filter narrowed to `source == "DOWNLOAD"`.
- **User explicitly ordered:** "bundle zip ko pura app se remove karo pura hata do bundle zip naam ka koi option mujhe nhi chahiye or bundle zip agar assets me h to usse v delete karo".
- Deleted `app/src/main/assets/bundle.zip` (53 MB), removed `assetBundleExists()`/`ensureBundledArchive()`, auto-index on launch, "Source ZIP File", "Asset & Bundle Health Check" → "App Health Check", "OFFLINE ZIP ARCHIVE" card, "SCAN ANOTHER ZIP FILE" button, all `bundle.zip` strings from Home/Search/Settings/Dialogs/ArchiveMatrix/HealthChecker/DiagReceiver/Models default name.
- **Mistake made & corrected in next commit:** a refactor accidentally deleted Home's top BROWSE BY TAGS / Quick Access / Filter section, making it look like the online system and options were gone (see next item).
- Versions `1.0.25` (`37a8f90`), `1.0.26` (`7977af7`) / releases `v1.0.25`, `v1.0.26`.

### Home restore + rich browse catalog (2026-12-22, `897addf`, `c5318b3`)
- User: "tumne pura online system hatao diya or home me bollywood, 90s, hip hop, trending, today release, artist aise option sab hata diya kyu — thik karo ab ke ab" then "pura home tab option se bharpur chaiye… artists wise year wise category wise mood wise song dhudh pau".
- Restored Home top section and expanded into **BROWSE MUSIC** 5 horizontal chip rows (~50 options):
  - **Trending & New:** All Songs, Trending, Today Release, Latest, Top Hits, Top 50 India, New Hindi, New Punjabi, Viral
  - **Mood:** Romantic, Sad, Happy, Chill, Lo-Fi, Party, Workout, Focus, Sleep, Devotional, Bhakti
  - **Category:** Bollywood, Punjabi, Hip Hop, Pop, Indie, Ghazal, Sufi, Classical, English, Rap
  - **Era / Year:** 2026, 2025, 2024, 2020s, 2010s, 2000s, 90s Hits, 80s Hits, Old Songs
  - **Artists:** Arijit Singh, Diljit Dosanjh, Badshah, Honey Singh, Shreya Ghoshal, KK, Lata Mangeshkar, Atif Aslam, Jubin Nautiyal, Neha Kakkar, Udit Narayan, Sonu Nigam
- All chips call `vm.openTag(q, label)` → immediate online+offline results on Search screen. Online feed (`LATEST ONLINE` + search + endless scroll) is fully intact. bundle.zip remains removed.
- `OnlineRepository.resolve()` now caches `StreamSource` in memory (30 min TTL) for faster replay; settings label cleanup.
- Versions `1.0.27` (`897addf`), `1.0.28` (`c5318b3`) / releases `v1.0.27`, `v1.0.28`.

### Lyrics fetch, queue controls, Downloads/Playlists screens, updater robustness (2026-12-22, `4758ee5`, `3b2ed20`, `e30f4a1`)
- `LyricsProvider.kt` (LRCLIB `syncedLyrics`/`plainLyrics`), `UiState.fetchedLyrics`, auto-fetch on track change & online play, `LiveLyricsExpanded` fallback + "FETCH LYRICS" button.
- Queue up/down reorder buttons (replacing unclear drag gesture).
- `LibraryScreens.kt`: full **DownloadsScreen** and **PlaylistsScreen**, wired in `MainRoot` + Home Quick Access cards.
- Track menu: **Share song** (`vm.shareTrack` text share chooser) + **More from artist** (`vm.openArtistDetail`) + Delete download.
- User again reported `APK download failed (offline or rate-limited)` on Update now → `UpdateRepository.download()` hardened: User-Agent `MrMusic-Updater`, Accept header, size > 1 KB check, fallback `https://github.com/<owner>/Mr-music-/releases/latest/download/app-debug.apk`.
- Versions `1.0.28` (`4758ee5`), `1.0.29` (`3b2ed20`), `1.0.30` (`e30f4a1`) / releases `v1.0.28`, `v1.0.29`, `v1.0.30`.

---

## 5. Critical constraints / gotchas (READ BEFORE EDITING)

1. **bundle.zip is intentionally GONE.** Do NOT re-add `app/src/main/assets/bundle.zip`, `assetBundleExists()`, `ensureBundledArchive()`, or any `bundle.zip` UI string. Startup does not auto-index any bundled archive. Local music comes from MediaStore device scan, user-picked ZIP (generic picker code remains but UI entries were removed), and downloaded online songs.
2. **Version bump + new tag is mandatory for in-app updates.** Every change that should be delivered OTA:
   - increment `versionCode` and `versionName` in `app/build.gradle.kts` (currently 30 / 1.0.30 → next: 31 / 1.0.31),
   - `adev ./gradlew testDebugUnitTest assembleDebug --console=plain`,
   - copy APK to `/sdcard/Download/mr-music-debug.apk` and `/sdcard/Download/app-debug.apk`,
   - `git tag -f v1.0.<N> && git push origin v1.0.<N> -f`,
   - `gh release create v1.0.<N> /sdcard/Download/app-debug.apk --repo sajanrana602-sudo/Mr-music- --latest --title "Mr Music v1.0.<N>" --notes "… APK: app-debug.apk\nSHA-256: <sha256>"`.
   Do NOT overwrite an existing release tag the app has already seen.
3. **APK is ~100 MB** (debug, includes native libs/drawables). It lives in **GitHub Releases** (`v1.0.18`..`v1.0.30`, asset `app-debug.apk`), **not in Git** (GitHub blocks files ≥ 100 MB). Latest APK SHA-256 (`v1.0.31`) is in the `v1.0.31` release notes (previous `v1.0.30`: `4003b5f0f77d095853bae8b5167b6c08616243da67eb03ed7820e7c0513f68cc`).
4. **Signing-key continuity:** release build currently uses `signingConfigs.getByName("debug")` so debug/OTA installs match on this device. Changing keystore breaks OTA upgrades and wipes data unless handled carefully. `.github/workflows/build.yml` has a signed-release skeleton using GitHub Secrets.
5. **OTA updater:** repo name fixed `Mr-music-`, default owner `DEFAULT_GITHUB_OWNER = "sajanrana602-sudo"` (configurable in Settings). API 403/rate-limit falls back to HTML `/releases/latest` redirect; download falls back to `/releases/latest/download/app-debug.apk`. If a user is on an old build (< 1.0.24) showing "APK download failed", they need one manual install of the current APK to get the fixed updater.
6. **Firebase:** `app/google-services.json` targets `com.mrmusic.player` / `mr-music-ai`; Gemini via `firebase-ai` (`gemini-2.0-flash`) + `firebase-appcheck-debug`. Firebase AI must be enabled in the project for Ask AI/AI DJ/AI Suggest/AI Playlist; features fail gracefully otherwise.
7. **Drawable slots:** 44 PNG slots are tracked; `AssetRegistry.SLOTS` maps them. `AssetIcon` exposes `contentDescription` for accessibility. Drawable names must stay stable.
8. **NewPipeExtractor** is GPL-3.0 and network-dependent (provider pages/URLs may break). YouTube search filters to 30–900 s; JioSaavn is preferred first for speed/song quality; `filterQuality()` suppresses mashup/TikTok/jukebox noise.
9. **No `adb`**; use `adev` for Gradle and `termux-open` for install. `gh` CLI is authenticated as `sajanrana602-sudo` with repo/workflow scopes.
10. **User-facing language:** Hinglish, concise; explain honestly when something is provider/network-limited or when screenshots can't be viewed.

---

## 6. Feature status after v1.0.30 (20-point audit updated)

| # | Item | Status |
|---|------|--------|
| 1 | Downloaded songs added to library/DB | ✅ `downloadOnline()` saves file + `library.insert()`, duplicate check, playback URI fix |
| 2 | Playlist detail UI | ✅ `PlaylistDetailDialog` (open/play all/rename/delete/remove) + picker |
| 3 | Watch Later manage | ✅ Persisted + Play/Remove rows on Home |
| 4 | Now Playing duplicate download icon | ✅ Online-only download action; "Saved" for local |
| 5 | Search Artists/Albums filters | ✅ Grouped/distinct + play group |
| 6 | "Genre (MP3)" mislabel | ✅ "MP3" |
| 7 | Android 13+ notification permission | ✅ `POST_NOTIFICATIONS` request in MainActivity |
| 8 | Real/synced lyrics | ✅ Embedded + LRCLIB synced/plain fallback + FETCH LYRICS button |
| 9 | AI status/setup screen | ⚠️ Graceful fallback only |
| 10 | Equalizer | ⚠️ System panel only (device dependent) |
| 11 | Queue reorder UX | ✅ Up/Down controls |
| 12 | Share/download local as file | ⚠️ Text share implemented; file share not |
| 13 | Downloads/Offline saved screen | ✅ `DownloadsScreen` + Quick Access + Home section |
| 14 | Playlist screen | ✅ `PlaylistsScreen` + detail dialog |
| 15 | Artist/Album detail full pages | ⚠️ Grouped browse + "More from artist" search jump (no dedicated full page) |
| 16 | Online lyrics fetch + sync | ✅ LRCLIB (provider-dependent availability) |
| 17 | Firebase login / cloud sync | ❌ Not implemented |
| 18 | Notification/media button polish | ⚠️ Basic Media3 session only |
| 19 | Sorting in more places | ⚠️ Home sort exists |
| 20 | Real genre/mood catalog | ✅ Practical chip catalog (Trending/Mood/Category/Era/Artists) + online search |

**Natural next batch if user says "next":** full Artist/Album detail screens, Firebase Auth + cloud backup of playlists/likes/watch-later, local audio file share via FileProvider, notification action polish, AI status/setup screen.

---

## 7. Release / version history

All tags exist on GitHub `sajanrana602-sudo/Mr-music-` with asset `app-debug.apk` (except `v1.0`, updated in place):

| Version | Commit | Highlights |
|---------|--------|------------|
| v1.0 | d147c81 | Base merged online/offline app, debug APK |
| v1.0.18 | 90730d2 | Top Browse by Tags (20), instant tag search, mashup filtering, working OTA version |
| v1.0.19 | ffd2a0f | Downloads in library, playlist detail, search filters, MP3 label |
| v1.0.20 | 745e2ed | Add-to-playlist picker, rename, downloads section |
| v1.0.21 | 0f60247 | Persist playlists/watch later, watch later Play/Remove |
| v1.0.22 | cfcbb75 | Downloaded playback URI fix, save & add to playlist |
| v1.0.23 | ea601d4 | Better latest feed queries, stronger mashup filter, REFRESH retry |
| v1.0.24 | bba1965 | In-app updater rate-limit fallback, delete download, Artists/Albums grouped |
| v1.0.25 | 37a8f90 | Queue label cleanup, Downloads Play All |
| v1.0.26 | 7977af7 | bundle.zip asset + all bundle.zip UI removed |
| v1.0.27 | 897addf | Home options restored + expanded (BROWSE MUSIC chip catalog) |
| v1.0.28 | 4758ee5 | Lyrics fetch, stream URL cache, queue up/down controls |
| v1.0.29 | 3b2ed20 | Downloads screen, Playlists screen, share/artist menu actions |
| v1.0.30 | e30f4a1 | Hardened APK download fallback |
| v1.0.31 | main tip | Full HANDOFF/restore guide, README refresh, last internal legacy ZIP filename renamed (current latest) |

Commit history is complete in Git (`git log --oneline`, 38 commits) — this file is the narrative layer on top of it.

---

## 8. Restore verification checklist for a new agent

- [ ] `git status` clean, branch `main`, HEAD `e30f4a1` or newer (never reset to `v1.0`)
- [ ] `app/build.gradle.kts` versionCode 31 / versionName 1.0.31 (or newer after your batch)
- [ ] `adev ./gradlew testDebugUnitTest assembleDebug --console=plain` passes
- [ ] Home shows **BROWSE MUSIC** (5 chip rows) at the very top + Quick Access + `LATEST ONLINE`
- [ ] No `bundle.zip` assets/UI options (`grep -rn "bundle.zip" app/src` → only one internal one-time migration constant in `ArchiveManager.legacyZip`, invisible to UI)
- [ ] Firebase `google-services.json` present, Gemini calls fail gracefully if AI not enabled
- [ ] GitHub latest release tag matches `versionName` and has `app-debug.apk` with SHA-256 in notes
- [ ] `/sdcard/Download/mr-music-debug.apk` matches the latest release APK
