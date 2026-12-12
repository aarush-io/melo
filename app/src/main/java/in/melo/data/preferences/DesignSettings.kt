/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

/**
 * Appearance settings that only mean something in Melo's own design (Melo and Apple), and so are
 * not shown while the Google theme's Material 3 design is on. Hiding one only takes its row off the
 * page and out of settings search: its saved value is kept, so going back to Melo or Apple brings
 * it back as it was.
 */
enum class DesignOnlySetting {
    /** Glass, Frost or Solid: Material 3 has its own tonal surfaces. */
    APP_STYLE,

    /** Glass transparency, blur, saturation and tint. */
    GLASS_OPTIONS,

    /** The colour wash behind the pages. */
    AMBIENT_BACKGROUND,

    /** Floating or full-width tab bar: Material 3's navigation bar is always full width. */
    NAV_BAR_STYLE,

    /** Folding the mini player into the tab bar. */
    FOLD_MINI_PLAYER,

    /** Plain, Edge or Glass Speed Dial tiles. */
    DIAL_TILE_STYLE,
}

object DesignSettings {
    private fun material(designSystem: String) = designSystem == AppSettings.DESIGN_MATERIAL

    /** Whether [setting]'s row is shown under [designSystem]. */
    fun shows(setting: DesignOnlySetting, designSystem: String): Boolean = !material(designSystem)

    /** The progress bar styles offered: Glow is Melo's own, so Material keeps Wavy and Flat. */
    fun progressStyles(designSystem: String): List<String> =
        if (material(designSystem)) listOf(AppSettings.PROGRESS_PLAIN, AppSettings.PROGRESS_WAVE)
        else listOf(AppSettings.PROGRESS_PLAIN, AppSettings.PROGRESS_GLOW, AppSettings.PROGRESS_WAVE)

    /** The progress style shown as chosen: a saved Glow reads as Flat under Material, and is kept. */
    fun shownProgressStyle(saved: String, designSystem: String): String =
        if (saved in progressStyles(designSystem)) saved else AppSettings.PROGRESS_PLAIN

    /** The Speed Dial tile style drawn: always plain under Material, whatever is saved. */
    fun drawnDialTileStyle(saved: String, designSystem: String): String =
        if (material(designSystem)) AppSettings.DIAL_TILE_STYLE_PLAIN else saved
}
