# Drawable asset mapping — 44 PNGs (verified present)

All 44 PNGs are in `app/src/main/res/drawable/`. `AssetRegistry` resolves each one by exact name, so the UI uses
your real art. Active/pressed states that lack their own PNG are tinted Compose fallbacks.

| # | PNG filename | Exact UI slot |
|---|--------------|---------------|
| 1 | `bg_app_cosmic_aurora.png` | Aurora backdrop on all 6 screens |
| 2 | `card_glass_frosted_standard.png` | All glass cards (ZIP card, track rows, setting groups, diagnostics) |
| 3 | `badge_codec_status.png` | Codec badge (`MP3`, `M4A`) |
| 4 | `badge_indexed_status.png` | `INDEXED` status badge in Archive Matrix list |
| 5 | `btn_primary_outline_glass.png` | Primary outlined buttons (Re-Index, Scan Another ZIP, Check for Updates) |
| 6 | `mini_player_bar_glass.png` | Persistent mini-player bar |
| 7 | `player_controls_pod_glass.png` | Now Playing transport capsule |
| 8 | `lyrics_container_glass_glow.png` | Lyrics card (Now Playing + Up Next) |
| 9 | `cd_vinyl_ring_overlay.png` | Rotating orbital vinyl/CD ring |
| 10 | `slider_thumb_active.png` | Seek / LRU slider thumb |
| 11 | `tag_chip_active.png` | Active filter + browse-by-tag chips |
| 12 | `tag_chip_inactive.png` | Inactive filter chips |
| 13 | `switch_on.png` | Settings toggle ON |
| 14 | `switch_off.png` | Settings toggle OFF |
| 15 | `ic_user_avatar.png` | Profile avatar (Home + Settings) |
| 16 | `ic_back_arrow.png` | Top bar back button |
| 17 | `ic_chevron_right.png` | Settings row chevron |
| 18 | `ic_clear_search.png` | Search clear (X) |
| 19 | `ic_more_options.png` | Overflow menus / track row ⋯ |
| 20 | `ic_add_plus_circle.png` | Scan another ZIP |
| 21 | `ic_drag_handle.png` | Queue reorder handles |
| 22 | `ic_airplay_cast.png` | Output / cast button |
| 23 | `ic_queue_list.png` | Queue button + bottom nav queue icon |
| 24 | `ic_music_note.png` | Top Played quick-access card |
| 25 | `ic_cached_database.png` | Cache diagnostics card |
| 26 | `ic_memory_chip.png` | Memory diagnostics card |
| 27 | `ic_codec_chip.png` | Codec diagnostics card |
| 28 | `ic_play_btn.png` | Play (rows, mini player, cards, top-match) |
| 29 | `ic_pause_btn.png` | Pause (mini player, transport) |
| 30 | `ic_skip_next.png` | Next track |
| 31 | `ic_skip_prev.png` | Previous track |
| 32 | `ic_shuffle.png` | Shuffle |
| 33 | `ic_repeat.png` | Repeat / repeat-one |
| 34 | `ic_zip_file.png` | ZIP archive card icon + source file row |
| 35 | `ic_nav_home.png` / `ic_nav_home_active.png` | Bottom nav Home |
| 36 | `ic_nav_search.png` / `ic_nav_search_active.png` | Bottom nav Search |
| 37 | `ic_nav_player.png` / `ic_nav_player_active.png` | Bottom nav Player (center) |
| 38 | `ic_nav_visualizer.png` / `ic_nav_visualizer_active.png` | Bottom nav Visualizer → Archive Matrix |
| 39 | `ic_nav_settings.png` / `ic_nav_settings_active.png` | Bottom nav Settings |

Rows 35–39 cover 10 PNGs; the total is 44 as verified in `res/drawable/`.

## Audio bundle

`app/src/main/assets/bundle.zip` — `51 MB`, 10 MP3 entries (`bundle/*.mp3`, `(MP3_160K)`), ZIP integrity OK.
On first launch it is copied once to `filesDir/archive/bundle.zip` for random-access indexing; MP3 tags are parsed
from the first 512 KB of each entry and cover art is written to `filesDir/thumbs/`. Nothing is renamed.

If you drop different PNG names later, update `ASSET_MAPPING.md` and the `Slot` constants in
`data/health/AssetRegistry.kt`; the UI still falls back to pure Compose art for any unresolved slot.
