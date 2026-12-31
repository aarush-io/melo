/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.repository

/** Primary sync category for sorting and filtering lyrics search results. */
enum class LyricsSyncFilter { ALL, SYNCED, UNSYNCED }

/** Primary language category for sorting and filtering lyrics search results. */
enum class LyricsLanguageFilter { ALL, ARABIC, ENGLISH }

/** Detected script category for a lyrics result. */
enum class LyricsLanguage { ARABIC, ENGLISH, OTHER }

/**
 * Classifies, filters, and sorts [LyricsSearchResult] entries by the two main
 * categories: synced vs unsynced, and Arabic vs English.
 */
object LyricsSorter {
    fun isSynced(result: LyricsSearchResult): Boolean =
        !result.record.syncedLyrics.isNullOrEmpty()

    fun detectLanguage(result: LyricsSearchResult): LyricsLanguage =
        detectLanguageFromText(result.rawLyrics.ifBlank { result.record.plainLyrics.orEmpty() })

    fun detectLanguageFromText(text: String): LyricsLanguage {
        var arabicCount = 0
        var latinCount = 0
        for (ch in text) {
            when (ch) {
                in '\u0600'..'\u06FF',
                in '\u0750'..'\u077F',
                in '\u08A0'..'\u08FF' -> arabicCount++
                in 'a'..'z', in 'A'..'Z' -> latinCount++
            }
        }
        return when {
            arabicCount > 0 && arabicCount >= latinCount / 2 -> LyricsLanguage.ARABIC
            latinCount > 0 -> LyricsLanguage.ENGLISH
            else -> LyricsLanguage.OTHER
        }
    }

    fun sortAndFilter(
        results: List<LyricsSearchResult>,
        syncFilter: LyricsSyncFilter = LyricsSyncFilter.ALL,
        languageFilter: LyricsLanguageFilter = LyricsLanguageFilter.ALL,
    ): List<LyricsSearchResult> = results
        .filter { result ->
            val synced = isSynced(result)
            val syncMatch = when (syncFilter) {
                LyricsSyncFilter.ALL -> true
                LyricsSyncFilter.SYNCED -> synced
                LyricsSyncFilter.UNSYNCED -> !synced
            }
            val lang = detectLanguage(result)
            val langMatch = when (languageFilter) {
                LyricsLanguageFilter.ALL -> true
                LyricsLanguageFilter.ARABIC -> lang == LyricsLanguage.ARABIC
                LyricsLanguageFilter.ENGLISH -> lang == LyricsLanguage.ENGLISH
            }
            syncMatch && langMatch
        }
        .sortedWith(
            compareByDescending<LyricsSearchResult> { isSynced(it) }
                .thenBy {
                    when (detectLanguage(it)) {
                        LyricsLanguage.ARABIC -> 0
                        LyricsLanguage.ENGLISH -> 1
                        LyricsLanguage.OTHER -> 2
                    }
                }
        )
}
