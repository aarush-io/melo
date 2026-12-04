package `in`.melo.utils

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import `in`.melo.R
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.SettingsStore
import java.util.Locale

object Formats {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    internal fun resources(): Resources? {
        val ctx = appContext ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return ctx.resources
        val language = SettingsStore.get(ctx).settings.value.language
        if (language == AppSettings.LANGUAGE_SYSTEM) return ctx.resources
        val configuration = Configuration(ctx.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language))
        }
        return ctx.createConfigurationContext(configuration).resources
    }

    internal fun activeLocale(): Locale =
        resources()?.configuration?.locales?.get(0) ?: Locale.getDefault()
}

fun formatDuration(milliseconds: Long): String {
    if (milliseconds <= 0L) return "00:00"

    val totalSeconds = milliseconds / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

fun formatSongCount(count: Int): String {
    Formats.resources()?.let { res ->
        return res.getQuantityString(R.plurals.track_count, count, count)
    }
    val french = Locale.getDefault().language == "fr"
    return when {
        french -> if (count > 1) "$count titres" else "$count titre"
        count == 1 -> "1 track"
        else -> "$count tracks"
    }
}

fun formatRadioTitle(name: String): String {
    Formats.resources()?.let { res ->
        return res.getString(R.string.radio_title, name)
    }
    return if (Locale.getDefault().language == "fr") "Radio de $name" else "$name Radio"
}

fun formatByteSize(bytes: Long): String {
    val res = Formats.resources()
    val locale = Formats.activeLocale()
    val kb = res?.getString(R.string.unit_kb) ?: if (locale.language == "fr") "Ko" else "KB"
    val mb = res?.getString(R.string.unit_mb) ?: if (locale.language == "fr") "Mo" else "MB"
    val gb = res?.getString(R.string.unit_gb) ?: if (locale.language == "fr") "Go" else "GB"
    return when {
        bytes >= 1L shl 30 -> String.format(locale, "%.1f %s", bytes / (1L shl 30).toDouble(), gb)
        bytes >= 1L shl 20 -> String.format(locale, "%.0f %s", bytes / (1L shl 20).toDouble(), mb)
        else -> "${bytes / 1024} $kb"
    }
}

private val storedTrackCount = Regex(
    """^(\d+)\s*(?:tracks?|titres?|canciones?|canción|pistas?|Titel|bran[io]|faixas?|nummers?|utwory|utworów|utwór|skladeb|skladby|skladba|dalok|dal|sange?|låtar|låt|spor|kappaletta|kappale|треков|трека|трек|пісень|пісні|пісня|треки|треків|parça|de piese|piesă|piese|κομμάτια|κομμάτι|τραγούδια|τραγούδι|lagu|bài hát|bài|เพลง|首歌曲|首歌|首|曲|곡|ट्रैक|গান|பாடல்கள்|பாடல்|مقاطع|مقطع|قطعه|آهنگ)$""",
    RegexOption.IGNORE_CASE,
)

/** Parses a track count stored as the localized display subtitle. */
fun parseSongCount(subtitle: String): Int? =
    storedTrackCount.matchEntire(subtitle.trim())?.groupValues?.get(1)?.toIntOrNull()

/** Track counts are stored as display text; show them in the current language. */
fun localizeTrackCount(subtitle: String): String =
    parseSongCount(subtitle)?.let(::formatSongCount) ?: subtitle
