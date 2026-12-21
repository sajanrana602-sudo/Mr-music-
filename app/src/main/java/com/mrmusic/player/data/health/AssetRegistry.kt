package com.mrmusic.player.data.health

import android.content.Context
import com.mrmusic.player.R

data class DrawableSlot(val key: String, val match: String, val aliases: List<String>)

/** Semantic names for the exact 44 PNGs placed in app/src/main/res/drawable/. */
object Slot {
    const val BG = "bg_app_cosmic_aurora"
    const val CARD = "card_glass_frosted_standard"
    const val ZIP_BADGE = "ic_zip_file"
    const val CODEC_BADGE = "badge_codec_status"
    const val INDEXED_BADGE = "badge_indexed_status"
    const val PRIMARY_BUTTON = "btn_primary_outline_glass"
    const val MINI_PLAYER = "mini_player_bar_glass"
    const val CONTROL_POD = "player_controls_pod_glass"
    const val LYRICS = "lyrics_container_glass_glow"
    const val VINYL = "cd_vinyl_ring_overlay"
    const val THUMB_ACTIVE = "slider_thumb_active"
    const val TAG_ACTIVE = "tag_chip_active"
    const val TAG_INACTIVE = "tag_chip_inactive"
    const val SWITCH_ON = "switch_on"
    const val SWITCH_OFF = "switch_off"
    const val AVATAR = "ic_user_avatar"
    const val BACK = "ic_back_arrow"
    const val CHEVRON = "ic_chevron_right"
    const val CLEAR = "ic_clear_search"
    const val MORE = "ic_more_options"
    const val ADD = "ic_add_plus_circle"
    const val DRAG = "ic_drag_handle"
    const val CAST = "ic_airplay_cast"
    const val QUEUE = "ic_queue_list"
    const val LIKE = "ic_like_heart"
    const val MUSIC = "ic_music_note"
    const val CACHE = "ic_cached_database"
    const val MEMORY = "ic_memory_chip"
    const val CODEC = "ic_codec_chip"
    const val PLAY = "ic_play_btn"
    const val PAUSE = "ic_pause_btn"
    const val NEXT = "ic_skip_next"
    const val PREV = "ic_skip_prev"
    const val SHUFFLE = "ic_shuffle"
    const val REPEAT = "ic_repeat"
    const val NAV_HOME = "ic_nav_home"
    const val NAV_HOME_ACTIVE = "ic_nav_home_active"
    const val NAV_SEARCH = "ic_nav_search"
    const val NAV_SEARCH_ACTIVE = "ic_nav_search_active"
    const val NAV_PLAYER = "ic_nav_player"
    const val NAV_PLAYER_ACTIVE = "ic_nav_player_active"
    const val NAV_VIS = "ic_nav_visualizer"
    const val NAV_VIS_ACTIVE = "ic_nav_visualizer_active"
    const val NAV_SETTINGS = "ic_nav_settings"
    const val NAV_SETTINGS_ACTIVE = "ic_nav_settings_active"
}

/** Resolves each of the 44 UI slots to a real drawable, or null so Compose can draw a vector/glass fallback. */
object AssetRegistry {
    private fun def(key: String) = DrawableSlot(key, key, listOf(key))

    val SLOTS: List<DrawableSlot> = listOf(
        def(Slot.BG), def(Slot.CARD), def(Slot.ZIP_BADGE), def(Slot.CODEC_BADGE),
        def(Slot.INDEXED_BADGE), def(Slot.PRIMARY_BUTTON), def(Slot.MINI_PLAYER),
        def(Slot.CONTROL_POD), def(Slot.LYRICS), def(Slot.VINYL), def(Slot.THUMB_ACTIVE),
        def(Slot.TAG_ACTIVE), def(Slot.TAG_INACTIVE), def(Slot.SWITCH_ON), def(Slot.SWITCH_OFF),
        def(Slot.AVATAR), def(Slot.BACK), def(Slot.CHEVRON), def(Slot.CLEAR), def(Slot.MORE),
        def(Slot.ADD), def(Slot.DRAG), def(Slot.CAST), def(Slot.QUEUE), def(Slot.LIKE), def(Slot.MUSIC),
        def(Slot.CACHE), def(Slot.MEMORY), def(Slot.CODEC), def(Slot.PLAY), def(Slot.PAUSE),
        def(Slot.NEXT), def(Slot.PREV), def(Slot.SHUFFLE), def(Slot.REPEAT),
        def(Slot.NAV_HOME), def(Slot.NAV_HOME_ACTIVE), def(Slot.NAV_SEARCH),
        def(Slot.NAV_SEARCH_ACTIVE), def(Slot.NAV_PLAYER), def(Slot.NAV_PLAYER_ACTIVE),
        def(Slot.NAV_VIS), def(Slot.NAV_VIS_ACTIVE), def(Slot.NAV_SETTINGS),
        def(Slot.NAV_SETTINGS_ACTIVE)
    )

    private var cachedNames: List<String>? = null

    fun availableNames(): List<String> {
        cachedNames?.let { return it }
        val names = try {
            R.drawable::class.java.fields.map { it.name }.distinct()
        } catch (_: Exception) {
            emptyList()
        }
        cachedNames = names
        return names
    }

    fun find(context: Context, slot: DrawableSlot): Int? {
        for (name in slot.aliases) {
            val id = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (id != 0) return id
        }
        val match = slot.match.lowercase()
        val candidate = availableNames().firstOrNull { it.lowercase().contains(match) } ?: return null
        val id = context.resources.getIdentifier(candidate, "drawable", context.packageName)
        return id.takeIf { it != 0 }
    }

    fun find(context: Context, key: String): Int? =
        SLOTS.firstOrNull { it.key == key }?.let { find(context, it) }
}
