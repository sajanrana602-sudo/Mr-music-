# Mr Music

Offline + online Android music player in **Kotlin + Jetpack Compose + Media3 (ExoPlayer)** with a cosmic-aurora glass UI.

**🚨 RESTORE / CONTINUE FROM HERE:** read **[HANDOFF.md](HANDOFF.md)** first. It contains the complete prompt/change history, architecture, current feature status, constraints, and the exact build/test/release runbook. This repo is the **source of truth** — do not rebuild the app from scratch.

- **Repository:** https://github.com/sajanrana602-sudo/Mr-music-.git
- **Package:** `com.mrmusic.player`
- **Firebase project:** `mr-music-ai` (`app/google-services.json` committed)
- **Current version:** `1.0.31` (`versionCode = 31`), latest GitHub release `v1.0.31`
- **License:** GPL-3.0 (links NewPipeExtractor v0.27.2; distributed builds must remain GPL-3.0 and publish source)

## Quick restore (AntiGem / fresh phone)

```sh
cd /data/user/0/ai.antigem/files/home/AndroidProjects
git clone https://github.com/sajanrana602-sudo/Mr-music-.git mr-music
cd mr-music
adev ./gradlew testDebugUnitTest assembleDebug --console=plain
cp app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/mr-music-debug.apk
termux-open /sdcard/Download/mr-music-debug.apk
```

`.antigem/run.json` provides one-tap terminal configurations. `adb` is unavailable; installs use `termux-open`. Debug diagnostics: `am broadcast -a com.mrmusic.player.DIAG -n com.mrmusic.player/.diag.DiagReceiver` → `/sdcard/Download/mrmusic-diag.txt`.

## What's in the app (v1.0.30)

- **Merged endless music feed:** offline/device library + online (JioSaavn + YouTube Music via NewPipeExtractor), deduped, quality-filtered, paged.
- **Home packed with tap-to-browse options:** Trending & New (Today Release, Top 50 India, …), Mood, Category, Era/Year, Artists (~50 chips) → instant Search results; Quick Access (Daily Mix, Recently Cached, Top Played, AI DJ Mix, Downloads, Playlists); Recently Played, Because you played X, With you, Downloaded, Watch Later, Playlists, LATEST ONLINE with REFRESH.
- **Playback & library:** Media3 session, sleep timer, speed, shuffle/repeat, queue up/down reorder + save/clear, likes, playlists (detail/picker/rename/delete), watch later (persisted), downloads (persisted, in-library, playable offline), sort, share, artist search.
- **Extras:** online lyrics fetch (LRCLIB) + synced display, stream URL cache, Gemini AI (Ask AI, AI Suggest, AI Playlist, AI DJ Mix), export/import library JSON, accessibility contentDescriptions, runtime notification permission, GitHub OTA updater with rate-limit fallbacks.
- **No `bundle.zip`:** bundled ZIP asset and all `bundle.zip` UI/options were intentionally removed per user request. Audio comes from device scan, downloaded online songs, and online streaming.

## Build / release runbook

Every user-visible batch must: bump `versionCode`/`versionName` in `app/build.gradle.kts`, run `adev ./gradlew testDebugUnitTest assembleDebug --console=plain`, copy APK to `/sdcard/Download/mr-music-debug.apk` and `/sdcard/Download/app-debug.apk`, push `main`, create a **new latest** GitHub release tag `v1.0.<N>` with `app-debug.apk` and its SHA-256 in notes (so in-app **Check for updates → Update now** sees it). APKs are ~100 MB and live in **GitHub Releases**, not in Git.

Full details, commit-by-commit history, pending items, and gotchas: **[HANDOFF.md](HANDOFF.md)**.

## Credits

- UI/UX direction: [Mochy Music](https://github.com/realidkroo/Mochy-Music) (GPL-3.0).
- Streaming extraction: [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0).
- Playback: AndroidX Media3 (ExoPlayer).
