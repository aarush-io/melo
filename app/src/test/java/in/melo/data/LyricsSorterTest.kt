/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import `in`.melo.data.model.Lyrics
import `in`.melo.data.repository.LrcLibRecord
import `in`.melo.data.repository.LyricsLanguage
import `in`.melo.data.repository.LyricsLanguageFilter
import `in`.melo.data.repository.LyricsSearchResult
import `in`.melo.data.repository.LyricsSorter
import `in`.melo.data.repository.LyricsSyncFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsSorterTest {
    private fun item(id: Int, synced: String?, plain: String): LyricsSearchResult {
        val raw = synced ?: plain
        return LyricsSearchResult(
            record = LrcLibRecord(
                id = id,
                name = "Track $id",
                artistName = "Artist",
                albumName = "Album",
                duration = 180.0,
                plainLyrics = plain,
                syncedLyrics = synced,
            ),
            lyrics = Lyrics(),
            rawLyrics = raw,
        )
    }

    @Test
    fun detectsArabicAndEnglishText() {
        assertEquals(LyricsLanguage.ARABIC, LyricsSorter.detectLanguageFromText("مرحبا بالعالم يا صديقي"))
        assertEquals(LyricsLanguage.ENGLISH, LyricsSorter.detectLanguageFromText("Hello world from Melo"))
        assertEquals(LyricsLanguage.OTHER, LyricsSorter.detectLanguageFromText("12345 !!!"))
    }

    @Test
    fun sortsSyncedFirstAndFiltersByCategory() {
        val arUnsynced = item(1, null, "كلمات عربية بدون تزامن")
        val enSynced = item(2, "[00:01.00] Hello world", "Hello world")
        val arSynced = item(3, "[00:01.00] كلمات عربية متزامنة", "كلمات عربية متزامنة")
        val enUnsynced = item(4, null, "Plain English lyrics")

        val all = listOf(arUnsynced, enUnsynced, enSynced, arSynced)

        val sortedAll = LyricsSorter.sortAndFilter(all)
        assertEquals(listOf(3, 2, 1, 4), sortedAll.map { it.record.id })

        val onlySynced = LyricsSorter.sortAndFilter(all, syncFilter = LyricsSyncFilter.SYNCED)
        assertEquals(listOf(3, 2), onlySynced.map { it.record.id })

        val onlyUnsynced = LyricsSorter.sortAndFilter(all, syncFilter = LyricsSyncFilter.UNSYNCED)
        assertEquals(listOf(1, 4), onlyUnsynced.map { it.record.id })

        val onlyArabic = LyricsSorter.sortAndFilter(all, languageFilter = LyricsLanguageFilter.ARABIC)
        assertEquals(listOf(3, 1), onlyArabic.map { it.record.id })

        val syncedEnglish = LyricsSorter.sortAndFilter(all, LyricsSyncFilter.SYNCED, LyricsLanguageFilter.ENGLISH)
        assertEquals(listOf(2), syncedEnglish.map { it.record.id })
    }
}
