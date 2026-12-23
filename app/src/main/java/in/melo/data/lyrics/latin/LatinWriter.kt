/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import java.text.Normalizer

/** Text in Latin letters that still knows which source letters each part came from. */
class LatinText internal constructor(
    /** The text it was written from, after Unicode normalization. */
    val source: String,
    val text: String,
    /** Where each source letter's Latin starts in [text]; one longer than [source]. */
    private val starts: IntArray,
) {
    val isChanged: Boolean get() = text != source

    /** The Latin written for source letters [from] until [to]. */
    fun slice(from: Int, to: Int): String = text.substring(starts[from], starts[to])
}

/** Collects the Latin of a line, in source order. */
internal class LatinBuilder(private val source: String) {
    private val out = StringBuilder()
    private val starts = IntArray(source.length + 1)

    /** Writes [latin] for source letters [from] until [to]; all of it belongs to the first of them. */
    fun put(from: Int, to: Int, latin: String) {
        starts[from] = out.length
        out.append(latin)
        for (i in from + 1 until to) starts[i] = out.length
    }

    fun build(): LatinText {
        starts[source.length] = out.length
        return LatinText(source, out.toString(), starts)
    }
}

/**
 * Writes lyrics in Latin letters on the phone, with nothing sent anywhere: Hindi and the other
 * Indian scripts, Korean, Cyrillic, Greek and Japanese kana. The spelling is the everyday one
 * people type ("zindagi", "saranghae"), not an academic one.
 *
 * Chinese, and Japanese lines with kanji, need a dictionary, and Arabic and Hebrew leave their
 * vowels out, so those stay as they are.
 *
 * @param song All of the song's lyrics: languages that share an alphabet are told apart by it.
 */
class LatinWriter(song: String) {
    private val cyrillic = CyrillicLatin.of(song)

    fun write(line: String): LatinText {
        val source = Normalizer.normalize(line, Normalizer.Form.NFC)
        val out = LatinBuilder(source)
        val hasKanji = source.any(::isKanji)
        var at = 0
        while (at < source.length) {
            val script = scriptAt(source, at).takeUnless { it == Script.Kana && hasKanji }
            if (script == null) {
                out.put(at, at + 1, source[at].toString())
                at++
                continue
            }
            var end = at + 1
            while (end < source.length && continues(script, source, at, end)) end++
            when (script) {
                Script.Indic -> IndicLatin.write(source, at, end, out)
                Script.IndicSign -> out.put(at, end, IndicLatin.sign(source[at]))
                Script.Hangul -> HangulLatin.write(source, at, end, out)
                Script.Cyrillic -> cyrillic.write(source, at, end, out)
                Script.Greek -> GreekLatin.write(source, at, end, out)
                Script.Kana -> KanaLatin.write(source, at, end, out)
            }
            at = end
        }
        return out.build()
    }

    private enum class Script { Indic, IndicSign, Hangul, Cyrillic, Greek, Kana }

    private companion object {
        const val ZWNJ = '\u200C'
        const val ZWJ = '\u200D'

        fun scriptAt(text: String, at: Int): Script? = when (val c = text[at]) {
            in '\u0900'..'\u0D7F' -> if (IndicLatin.isSign(c)) Script.IndicSign else Script.Indic
            in '\uAC00'..'\uD7A3' -> Script.Hangul
            in '\u0400'..'\u052F' -> Script.Cyrillic
            in '\u0370'..'\u03FF', in '\u1F00'..'\u1FFF' -> Script.Greek
            in '\u3041'..'\u3096', in '\u30A1'..'\u30FA', in '\uFF66'..'\uFF9D' -> Script.Kana
            else -> null
        }

        fun continues(script: Script, text: String, start: Int, at: Int): Boolean {
            val c = text[at]
            return when (script) {
                // One word is in one script; joiners inside it only shape its letters.
                Script.Indic -> c == ZWNJ || c == ZWJ ||
                    (scriptAt(text, at) == Script.Indic && IndicLatin.blockOf(c) == IndicLatin.blockOf(text[start]))
                Script.IndicSign -> false
                Script.Kana -> scriptAt(text, at) == Script.Kana || KanaLatin.isMark(c)
                else -> scriptAt(text, at) == script
            }
        }

        fun isKanji(c: Char) = c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF' || c == '\u3005'
    }
}

/** Gives [latin] the capitals of the letter at [at]: "Я" is "Ya" in a name and "YA" in capitals. */
internal fun capitalsOf(source: String, at: Int, latin: String): String {
    if (latin.isEmpty() || !source[at].isUpperCase()) return latin
    val next = source.getOrNull(at + 1)
    val shouting = if (next != null && next.isLetter()) next.isUpperCase()
    else source.getOrNull(at - 1)?.isUpperCase() == true
    return if (shouting) latin.uppercase() else latin.replaceFirstChar(Char::uppercaseChar)
}
