package app.foscal.widget

import app.foscal.core.model.Event
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * The month a widget was paged to, and the day that happened.
 *
 * The day is kept so that a widget left on another month is back on the current one the next
 * morning. A home screen that still shows March in May reads as broken.
 */
internal data class PagedMonth(val month: YearMonth, val on: LocalDate) {

    fun store(): String = "$month $on"

    companion object {
        fun parse(stored: String?): PagedMonth? {
            val parts = stored?.split(' ')?.takeIf { it.size == 2 } ?: return null
            return try {
                PagedMonth(YearMonth.parse(parts[0]), LocalDate.parse(parts[1]))
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }
}

internal fun shownMonth(paged: PagedMonth?, today: LocalDate): YearMonth =
    paged?.takeIf { it.on == today }?.month ?: YearMonth.from(today)

/** All-day and multi-day events first, so one that runs for days stays near the top of each. */
internal fun inWidgetOrder(events: List<Event>, zone: ZoneId): List<Event> =
    events.sortedWith(
        compareBy(
            { !it.allDay && it.startLocalDate(zone) == it.lastLocalDate(zone) },
            { it.start },
            { it.id },
        ),
    )

/** What one day draws under its number. */
internal sealed interface DayContent {
    data object Empty : DayContent

    /** Event lines, and how many more there are than fit. */
    data class Lines(val events: List<Event>, val more: Int) : DayContent

    /** Colour marks, for a widget too short for text. */
    data class Marks(val events: List<Event>) : DayContent
}

/**
 * [lines] is how many text lines fit under the number. With fewer than two, a day with several
 * events could only say how many it leaves out, so the whole widget draws marks.
 */
internal fun dayContent(events: List<Event>, lines: Int): DayContent = when {
    events.isEmpty() -> DayContent.Empty
    lines < 2 -> DayContent.Marks(events.take(MAX_MARKS))
    events.size <= lines -> DayContent.Lines(events, more = 0)
    else -> DayContent.Lines(events.take(lines - 1), more = events.size - (lines - 1))
}

/** How many event lines fit in a day of a grid [gridHeight] tall. All in the same unit. */
internal fun linesThatFit(gridHeight: Float, weeks: Int, dayHeight: Float, lineHeight: Float): Int =
    ((gridHeight / weeks - dayHeight) / lineHeight).toInt().coerceIn(0, MAX_LINES)

internal const val MAX_LINES = 5
internal const val MAX_MARKS = 3
