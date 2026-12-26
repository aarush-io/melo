/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadExportTest {
    @Test fun anExportedFileIsNamedArtistTitleWithItsFormat() {
        assertEquals("M83 - Midnight City.opus", exportFileName("Midnight City", "M83", "audio/opus"))
        assertEquals("Band - Song.m4a", exportFileName("Song", "Band", "audio/mp4a-latm"))
        assertEquals("Band - Song.flac", exportFileName("Song", "Band", "audio/flac"))
        assertEquals("Band - Song.mp3", exportFileName("Song", "Band", "audio/mpeg"))
    }

    @Test fun exportFormatsAreDeclaredWithNamesPlayersRead() {
        assertEquals("audio/mp4" to "m4a", exportFormat("audio/mp4a-latm"))
        assertEquals("audio/mp4" to "m4a", exportFormat("audio/mp4"))
        assertEquals("audio/wav" to "wav", exportFormat("audio/wav"))
        assertEquals("application/octet-stream" to "bin", exportFormat(null))
        assertEquals("application/octet-stream" to "bin", exportFormat("audio/x-unknown"))
    }

    @Test fun charactersAFileNameCannotHoldAreTakenOut() {
        assertEquals(
            "AC DC - Live At Home.opus",
            exportFileName("Live: At/Home?", "AC/DC", "audio/opus"),
        )
        assertEquals(
            "Band - Song Name.opus",
            exportFileName("  Song   Name  ", " Band ", "audio/opus"),
        )
        assertEquals("Band - Title.opus", exportFileName("Title...", "Band", "audio/opus"))
    }

    @Test fun aMissingArtistOrTitleLeavesWhatIsThere() {
        assertEquals("Only Title.opus", exportFileName("Only Title", "", "audio/opus"))
        assertEquals("Only Artist.opus", exportFileName("", "Only Artist", "audio/opus"))
        assertEquals("Unknown track.opus", exportFileName("", "  ", "audio/opus"))
        assertEquals("Unknown track.bin", exportFileName("", "", null))
    }

    @Test fun aLongNameIsBoundedWithoutLosingItsExtension() {
        val name = exportFileName("t".repeat(300), "a".repeat(50), "audio/flac")
        assertTrue(name.endsWith(".flac"))
        assertTrue("length was ${name.length}", name.length <= 85)
    }
}
