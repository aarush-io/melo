package `in`.melo.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class FormatsTest {
    @Test fun parseSongCountRecognizesAllShippedLanguageForms() {
        val samples = listOf(
            "1 track" to 1,
            "12 tracks" to 12,
            "1 titre" to 1,
            "8 titres" to 8,
            "1 brano" to 1,
            "24 brani" to 24,
            "1 canción" to 1,
            "15 canciones" to 15,
            "1 faixa" to 1,
            "9 faixas" to 9,
            "1 Titel" to 1,
            "1 nummer" to 1,
            "7 nummers" to 7,
            "1 piesă" to 1,
            "4 piese" to 4,
            "20 de piese" to 20,
            "1 utwór" to 1,
            "3 utwory" to 3,
            "10 utworów" to 10,
            "1 skladba" to 1,
            "2 skladby" to 2,
            "6 skladeb" to 6,
            "1 трек" to 1,
            "3 трека" to 3,
            "5 треков" to 5,
            "3 треки" to 3,
            "11 треків" to 11,
            "1 ट्रैक" to 1,
            "1 গান" to 1,
            "18曲" to 18,
            "18곡" to 18,
            "12 首歌曲" to 12,
            "12首歌曲" to 12,
            "1 首歌曲" to 1,
            "3 首歌" to 3,
            "1 首" to 1,
        )
        for ((subtitle, expected) in samples) {
            assertEquals("Failed for '$subtitle'", expected, parseSongCount(subtitle))
        }
    }

    @Test fun parseSongCountIgnoresNonTrackCountSubtitles() {
        assertNull(parseSongCount(""))
        assertNull(parseSongCount("Playlist"))
        assertNull(parseSongCount("1989 Deluxe"))
        assertNull(parseSongCount("2024 Remaster"))
        assertNull(parseSongCount("首歌曲"))
        assertNull(parseSongCount("12 首歌曲合集"))
        assertNull(parseSongCount("12 首歌曲合輯"))
    }

    @Test fun localizeTrackCountConvertsRecognizedCountsAndPreservesOthers() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ENGLISH)
            assertEquals("1 track", localizeTrackCount("1 brano"))
            assertEquals("24 tracks", localizeTrackCount("24 brani"))
            assertEquals("1989 Deluxe", localizeTrackCount("1989 Deluxe"))
            assertEquals("12 tracks", localizeTrackCount("12 首歌曲"))
            assertEquals("1 track", localizeTrackCount("1首"))
            assertEquals("我的歌单", localizeTrackCount("我的歌单"))
            assertEquals("我的播放清單", localizeTrackCount("我的播放清單"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
