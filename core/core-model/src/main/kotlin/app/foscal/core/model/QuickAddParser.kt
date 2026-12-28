package app.foscal.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/**
 * Result of parsing a free-text quick-add string. `null` [date] or [time] means the user did not
 * specify one; the caller chooses a sensible default (e.g. today / next hour). [endDate] and
 * [endTime] are set only by a range ("vom 19. bis 23. Okt", "von 14 bis 16 Uhr"); without them
 * the event is one day long, or an hour.
 */
data class QuickAddResult(
    val title: String,
    val date: LocalDate?,
    val time: LocalTime?,
    val allDay: Boolean = false,
    val endDate: LocalDate? = null,
    val endTime: LocalTime? = null,
)

/** A date found in the text, and where. */
internal class QuickAddDate(val range: IntRange, val date: LocalDate, val endDate: LocalDate? = null)

/** A time found in the text, and where. */
internal class QuickAddTime(val range: IntRange, val time: LocalTime, val endTime: LocalTime? = null)

/**
 * Parser for the quick-add box. It takes a day or a span of days, a time or a span of time and an
 * "all day" marker out of the text; whatever remains is the title.
 *
 * When in doubt it leaves the words in the title, where the user sees them.
 *
 * In a German [Locale] it reads German first ([GermanQuickAdd]) and English after it
 * ([EnglishQuickAdd]), so English phrases keep working there. Other locales get English only:
 * German's two-letter weekdays ("So", "Do") are English words.
 */
object QuickAddParser {

    /**
     * [use24Hour] is the user's clock setting. With the 12-hour clock a bare "3:30" means the
     * afternoon; see [twelveHourGuess].
     */
    fun parse(
        input: String,
        today: LocalDate = LocalDate.now(),
        use24Hour: Boolean = true,
        locale: Locale = Locale.ENGLISH,
    ): QuickAddResult {
        val german = locale.language == "de"
        var text = input.trim()
        var allDay = false
        for (phrase in listOfNotNull(GermanQuickAdd.allDayPhrase.takeIf { german }, EnglishQuickAdd.allDayPhrase)) {
            if (phrase.containsMatchIn(text)) {
                allDay = true
                text = phrase.replace(text, " ")
            }
        }

        val timeMatch = (if (german) GermanQuickAdd.findTime(text, use24Hour) else null)
            ?: EnglishQuickAdd.findTime(text, use24Hour, german)
        timeMatch?.let { text = text.replaceRange(it.range, " ") }
        val dateMatch = (if (german) GermanQuickAdd.findDate(text, today) else null)
            ?: EnglishQuickAdd.findDate(text, today)
        dateMatch?.let { text = text.replaceRange(it.range, " ") }

        // A span of whole days with no time is an all-day event, as in any calendar's own editor.
        if (dateMatch?.endDate != null && timeMatch == null) allDay = true
        val title = text.replace(Regex("\\s+"), " ").trim()
        return QuickAddResult(
            title = title,
            date = dateMatch?.date,
            time = timeMatch?.time.takeUnless { allDay },
            allDay = allDay,
            endDate = dateMatch?.endDate,
            endTime = timeMatch?.endTime.takeUnless { allDay },
        )
    }

    /**
     * The hour a 12-hour user means by a bare "h:mm". 1 to 6 is the afternoon, because nobody
     * adds a 3:30 call at night; 7 to 11 is the morning and 12 is noon. An hour of 13 or more, or
     * one written with a leading zero, is already 24-hour and is read as written.
     */
    internal fun twelveHourGuess(written: String): Int {
        val hour = written.toInt()
        return if (written.startsWith("0") || hour !in 1..6) hour else hour + 12
    }

    internal fun nextAfter(today: LocalDate, target: DayOfWeek, strict: Boolean): LocalDate {
        var d = today
        if (strict) d = d.plusDays(1)
        while (d.dayOfWeek != target) d = d.plusDays(1)
        return d
    }
}
