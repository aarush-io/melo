/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLookTest {
    private val designs = listOf(AppSettings.DESIGN_MELO, AppSettings.DESIGN_BRUTAL, AppSettings.DESIGN_MATERIAL)

    @Test fun meloKeepsItsBackdropRules() {
        for (gradient in listOf(true, false)) for (mesh in listOf(true, false)) for (theme in listOf(ThemePreference.GLOBAL, ThemePreference.ALBUM_ART)) {
            val chosen = if (mesh) PlayerBackdrop.MESH else PlayerBackdrop.BLEND
            val look = PlayerLook.of(AppSettings(
                playerArtworkGradient = gradient, playerTheme = theme,
                playerBackdropStyle = if (mesh) AppSettings.BACKDROP_MESH else AppSettings.BACKDROP_BLEND,
            ))
            assertEquals(if (gradient) chosen else PlayerBackdrop.NONE, look.backdrop)
            // The queue draws the cover with the player's own backdrop off too.
            assertEquals(chosen, look.queueBackdrop)
            assertEquals(gradient, look.forcedDark)
            assertEquals(theme == ThemePreference.ALBUM_ART, look.songColours)
            assertTrue(look.fullCover)
        }
    }

    @Test fun neoBrutalismStaysOnPlainPaper() {
        val look = PlayerLook.of(AppSettings(designSystem = AppSettings.DESIGN_BRUTAL, playerTheme = ThemePreference.ALBUM_ART))
        assertEquals(PlayerLook(songColours = true, PlayerBackdrop.NONE, PlayerBackdrop.NONE, forcedDark = false, fullCover = true), look)
    }

    @Test fun googleReadsOnlyItsOwnSettings() {
        for (gradient in listOf(true, false)) for (cover in listOf(true, false)) for (song in listOf(true, false)) for (full in listOf(true, false)) {
            val look = PlayerLook.of(AppSettings(
                designSystem = AppSettings.DESIGN_MATERIAL, playerArtworkGradient = gradient, fullScreenCoverArt = cover,
                materialPlayerSongColours = song, materialPlayerFullCover = full,
            ))
            assertEquals(PlayerLook(song, PlayerBackdrop.NONE, PlayerBackdrop.NONE, forcedDark = false, fullCover = full), look)
        }
    }

    @Test fun theGoogleSettingsDoNotTouchTheOtherLooks() {
        for (design in designs - AppSettings.DESIGN_MATERIAL) assertEquals(
            PlayerLook.of(AppSettings(designSystem = design)),
            PlayerLook.of(AppSettings(designSystem = design, materialPlayerSongColours = false, materialPlayerFullCover = true)),
        )
    }

    @Test fun firstReadKeepsCoverColoursForWhoeverHasThemNow() {
        fun first(gradient: Boolean, theme: String) = AppSettings.fromJson(
            JSONObject().put("playerArtworkGradient", gradient).put("playerTheme", theme),
        ).materialPlayerSongColours
        assertTrue(first(true, ThemePreference.GLOBAL))
        assertTrue(first(true, ThemePreference.ALBUM_ART))
        assertTrue(first(false, ThemePreference.ALBUM_ART))
        assertFalse(first(false, ThemePreference.GLOBAL))
        assertTrue(AppSettings.fromJson(JSONObject()).materialPlayerSongColours)
        assertFalse(AppSettings.fromJson(JSONObject()).materialPlayerFullCover)
    }

    @Test fun theGoogleSettingsAreSaved() {
        val saved = AppSettings(playerArtworkGradient = true, materialPlayerSongColours = false, materialPlayerFullCover = true)
        val restored = AppSettings.fromJson(JSONObject(saved.toJson().toString()))
        assertFalse(restored.materialPlayerSongColours)
        assertTrue(restored.materialPlayerFullCover)
    }

    @Test fun theyDoNotMakeAGoogleUserCustom() {
        val v = QuickThemes.values(QuickTheme.GOOGLE)
        val google = AppSettings(
            designSystem = v.designSystem, themeMode = v.themeMode, surfaceStyle = v.surfaceStyle, ambientBackground = v.ambientBackground,
            playerProgressStyle = v.playerProgressStyle, homeDialTileStyle = v.homeDialTileStyle, navBarStyle = v.navBarStyle,
            playerBackdropStyle = v.playerBackdropStyle, materialPlayerSongColours = false, materialPlayerFullCover = true,
        )
        assertEquals(QuickTheme.GOOGLE, QuickThemes.matching(google))
    }
}
