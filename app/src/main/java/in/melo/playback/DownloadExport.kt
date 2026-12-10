/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

/** The mime type and file extension a download is exported as, from the format its file says. */
internal fun exportFormat(mimeType: String?): Pair<String, String> = when (mimeType) {
    "audio/opus" -> "audio/opus" to "opus"
    "audio/mp4a-latm", "audio/mp4" -> "audio/mp4" to "m4a"
    "audio/ogg" -> "audio/ogg" to "ogg"
    "audio/flac" -> "audio/flac" to "flac"
    "audio/wav" -> "audio/wav" to "wav"
    "audio/mpeg" -> "audio/mpeg" to "mp3"
    "audio/webm" -> "audio/webm" to "webm"
    "audio/aac" -> "audio/aac" to "aac"
    else -> "application/octet-stream" to "bin"
}

/** "Artist - Title.ext" with the characters a file name cannot hold taken out of both parts. */
internal fun exportFileName(title: String, artist: String, mimeType: String?): String {
    fun clean(value: String): String = value
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim().trimEnd('.', ' ')
    val base = listOf(clean(artist), clean(title)).filter(String::isNotEmpty).joinToString(" - ")
        .ifEmpty { "Unknown track" }
    return base.take(MAX_EXPORT_NAME_BASE).trimEnd('.', ' ') + "." + exportFormat(mimeType).second
}

private const val MAX_EXPORT_NAME_BASE = 80
