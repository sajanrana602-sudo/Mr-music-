# Mr Music — Offline ZIP Music Player

Professional, offline-first Android music player built with **Kotlin + Jetpack Compose + Media3 (ExoPlayer)**.
The UI/UX follows the attached reference screens (cosmic-aurora glassmorphism) and is implemented natively in
Compose, so it looks correct even before your PNG drawables are added.

> **Audio note:** the reference images say `OPUS`, but the real bundle contains **MP3** tracks. MP3 is therefore
> the primary codec and badge. Opus / M4A / FLAC / WAV are kept as compatibility fallbacks and are labelled
> accordingly in Settings → Preferred Audio Codec.

## Project location

```
/data/user/0/ai.antigem/files/home/AndroidProjects/mr-music
```

## Drop-in asset paths (create them or paste your files here)

```
app/src/main/res/drawable/     <- your 44 PNG drawables (any names; see ASSET_MAPPING.md)
app/src/main/assets/bundle.zip <- the offline audio archive (MP3 tracks)
```

`app/src/main/assets/` already exists. After you paste files, use **Settings → Asset & Bundle Health Check**
(or the first-run placement dialog) to confirm `R.drawable.*` and `bundle.zip` are detected.

## Build / install (on this phone)

```sh
cd /data/user/0/ai.antigem/files/home/AndroidProjects/mr-music
adev ./gradlew assembleDebug --console=plain
termux-open app/build/outputs/apk/debug/app-debug.apk
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
`adb` is not available in this environment; installs go through Android's installer via `termux-open`.

## Architecture

```
app/src/main/java/com/mrmusic/player/
  MrMusicApp.kt               Application + AppContainer (manual DI)
  core/model/                 Track, lyric, archive, settings, UI state models
  core/util/                  Formatting, hashing, LRC parsing helpers
  data/db/                    Room entities, DAOs, database
  data/scanner/               ZIP stream/index engine, MP3 ID3 tag reader
  data/repository/            Library, settings, LRU extractor, asset health
  data/updater/               GitHub Releases OTA updater
  playback/                   Media3 ExoPlayer + MediaSessionService
  ui/theme/                   Cosmic-aurora glass theme, backdrop, glass cards
  ui/components/              Track rows, mini player, bottom nav, transport, visualizer
  ui/screens/                 Home, Search, Now Playing, Up Next & Lyrics, Archive Matrix, Settings
  ui/MainViewModel.kt         MVVM state holder
  ui/MainActivity.kt          Compose host
```

## How indexing works

1. `bundle.zip` in `assets/` is copied once to `filesDir/archive/bundle.zip` (random access needed for fast extraction).
2. Entries are streamed on `Dispatchers.IO`. MP3 tags (ID3v2/v1) and cover art are parsed directly from bytes.
3. Metadata + thumbnail paths + lyrics are cached in Room for instant restarts.
4. Audio is extracted on demand to `filesDir/audio/` under a bounded LRU cache (default 10 MB, configurable).
5. "Scan Another ZIP" accepts any ZIP via the system file picker and re-indexes it.

Corrupted / unsupported entries are skipped and reported in the Archive Matrix; they never crash the UI.

## GitHub Releases OTA updater

- Settings → App Updates → **Check for Updates** queries
  `https://api.github.com/repos/<owner>/Mr-music-/releases/latest`.
- Set `<owner>` in Settings → App Updates → GitHub owner (no owner is hardcoded).
- A newer `tag_name`/`versionCode` shows **Update Now** / **Update Later**; dismissal persists per version.
- **Update Now** downloads the `.apk` asset with progress, verifies a SHA-256 printed in the release notes when
  present, then opens Android's installer via `FileProvider`.
- `REQUEST_INSTALL_PACKAGES` is declared; on Android 8+ the user must allow "Install unknown apps" once.

> **Signing-key continuity is mandatory.** Every OTA APK must be signed with the **same keystore** as the
> installed app, otherwise Android refuses the update or wipes data. The debug build is signed with the debug key
> only for development. Before publishing, create a permanent release keystore and keep it safe:
>
> ```sh
> keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 2048 -validity 10000
> ```
>
> Store `release.jks` and its passwords outside Git, put the passwords in
> `~/.gradle/gradle.properties`, and switch `signingConfigs.release` to that keystore.
> `.github/workflows/build.yml` shows the CI equivalent using GitHub Secrets.

## Push to a new GitHub repository

```sh
cd /data/user/0/ai.antigem/files/home/AndroidProjects/mr-music
git init
git add .
git commit -m "Initial Mr Music offline ZIP player"
gh repo create Mr-music- --private --source=. --remote=origin --push
# or, with an existing empty repo:
git remote add origin https://github.com/<owner>/Mr-music-.git
git branch -M main
git push -u origin main
```

`.gitignore` excludes Gradle/build outputs and local secrets. Never commit `release.jks`, `bundle.zip` (unless you
intentionally ship it as an asset), or `~/.gradle/gradle.properties`.

## Online streaming (optional)

Search is available online as well as in the ZIP archive (Search screen → **ONLINE** chip):

- **YouTube / YouTube Music** through [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0).
- **JioSaavn** through its public web catalog, with the web player's DES key to resolve stream URLs.
- Results can be streamed immediately or **saved offline** (Settings → cached file), and artist info comes from Last.fm.
- Online streams are resolved on play because provider URLs are time-limited. Provider availability and
  catalogue rights are controlled by those services and can change or break at any time.

## License

Mr Music is licensed under the **GNU General Public License v3.0** (see `LICENSE`), because it links
NewPipeExtractor, which is GPL-3.0. Any distributed build must remain GPL-3.0 and publish its source.

## Credits

- UI/UX direction and feature inspiration: [Mochy Music](https://github.com/realidkroo/Mochy-Music) (GPL-3.0),
  itself built on the Vivi Music / InnerTune lineage.
- Streaming extraction: [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0).
- Playback: AndroidX Media3 (ExoPlayer).
