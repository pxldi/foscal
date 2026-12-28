package app.foscal.core.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatter.BASIC_ISO_DATE
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * What moving one occurrence of a series does to all the others.
 *
 * A series is a start plus a rule, and the rule often repeats part of what the start says: a
 * meeting on Mondays carries `BYDAY=MO`. Moving the start alone leaves the rule generating the old
 * days, so the two have to change together, and so do the end of the series and the occurrences
 * that were edited or removed, which are recorded by the time they originally had.
 */
class SeriesShift private constructor(
    private val from: LocalDateTime,
    private val to: LocalDateTime,
    private val fromZone: ZoneId,
    private val toZone: ZoneId,
    private val mapDate: (LocalDate) -> LocalDate?,
    /** The rule after the move, or null when a rule this specific has no sensible equivalent. */
    val rrule: String?,
    /** False when nothing about the times changed. */
    val changesTimes: Boolean,
) {

    /** Where the occurrence that was at [old] is now, or null if it has no counterpart. */
    fun instant(old: Instant): Instant? {
        if (!changesTimes) return old
        val local = old.atZone(fromZone).toLocalDateTime()
        val date = mapDate(local.toLocalDate()) ?: return null
        return date.atTime(to.toLocalTime())
            .plus(Duration.between(from.toLocalTime(), local.toLocalTime()))
            .atZone(toZone)
            .toInstant()
    }

    /** The one day of the month a monthly or yearly rule names. */
    private sealed interface MonthDay {
        fun on(month: YearMonth): LocalDate?

        data class Number(val day: Int) : MonthDay {
            override fun on(month: YearMonth) = if (month.isValidDay(day)) month.atDay(day) else null
        }

        data object Last : MonthDay {
            override fun on(month: YearMonth): LocalDate = month.atEndOfMonth()
        }

        data class Weekday(val ordinal: Int, val day: DayOfWeek) : MonthDay {
            override fun on(month: YearMonth): LocalDate? = month.atDay(1)
                .with(TemporalAdjusters.dayOfWeekInMonth(ordinal, day))
                .takeIf { YearMonth.from(it) == month }
        }
    }

    companion object {
        /**
         * The shift that takes the occurrence at [from] to [to].
         *
         * @param fromZone the zone the series repeats in, UTC for an all-day one.
         * @param toZone the zone it repeats in afterwards, UTC when [toAllDay].
         */
        fun of(
            rrule: String?,
            from: Instant,
            to: Instant,
            fromZone: ZoneId,
            toZone: ZoneId,
            fromAllDay: Boolean,
            toAllDay: Boolean,
        ): SeriesShift {
            val old = from.atZone(fromZone).toLocalDateTime()
            val new = to.atZone(toZone).toLocalDateTime()
            if (old == new && fromAllDay == toAllDay) {
                return SeriesShift(old, new, fromZone, toZone, { it }, rrule, changesTimes = false)
            }
            val days = ChronoUnit.DAYS.between(old.toLocalDate(), new.toLocalDate())
            val parts = parts(rrule)
            val byParts = parts.filter { it.first.startsWith("BY") }.toMap()
            val plusDays = { date: LocalDate -> date.plusDays(days) }

            fun shift(
                mapDate: (LocalDate) -> LocalDate?,
                changed: Map<String, String>?,
                until: (LocalDateTime) -> LocalDateTime?,
            ) = SeriesShift(
                old, new, fromZone, toZone, mapDate,
                rrule = changed?.let { rewrite(parts, it, until, fromZone, toZone, toAllDay) },
                changesTimes = true,
            )

            val byDays = { end: LocalDateTime -> end.plus(Duration.between(old, new)) }
            if (days == 0L) return shift({ it }, emptyMap(), byDays)
            return when (parts.toMap()["FREQ"]?.uppercase()) {
                "MONTHLY", "YEARLY" -> {
                    val before = monthDay(byParts, old.toLocalDate())
                    if (before == null) {
                        shift(plusDays, null, byDays)
                    } else {
                        val after = moved(before, new.toLocalDate())
                        val months = ChronoUnit.MONTHS.between(YearMonth.from(old), YearMonth.from(new))
                        val map = { date: LocalDate -> after.on(YearMonth.from(date).plusMonths(months)) }
                        shift(map, monthParts(byParts, after, new.toLocalDate())) { end ->
                            // The last month the old rule still reached, moved like any other.
                            val month = YearMonth.from(end)
                            val reached = before.on(month)?.atTime(old.toLocalTime())?.isAfter(end) == false
                            after.on((if (reached) month else month.minusMonths(1)).plusMonths(months))
                                ?.atTime(LocalTime.of(23, 59, 59))
                        }
                    }
                }
                else -> shift(plusDays, weekParts(parts, byParts, days), byDays)
            }
        }

        private fun parts(rrule: String?): List<Pair<String, String>> =
            rrule.orEmpty().split(';').filter { '=' in it }.map {
                val (k, v) = it.split('=', limit = 2)
                k.trim().uppercase() to v.trim()
            }

        /**
         * The day a monthly or yearly rule falls on, or null if it names several days or uses a
         * part (BYWEEKNO, BYYEARDAY, …) that cannot be read as one.
         */
        private fun monthDay(byParts: Map<String, String>, occurrence: LocalDate): MonthDay? {
            val rest = byParts - "BYMONTH"
            if (byParts["BYMONTH"]?.toIntOrNull()?.equals(occurrence.monthValue) == false) return null
            if (',' in byParts["BYMONTH"].orEmpty()) return null
            return when (rest.keys) {
                emptySet<String>() -> MonthDay.Number(occurrence.dayOfMonth)
                setOf("BYMONTHDAY") -> when (val day = rest.getValue("BYMONTHDAY").toIntOrNull()) {
                    -1 -> MonthDay.Last
                    in 1..31 -> MonthDay.Number(day!!)
                    else -> null
                }
                setOf("BYDAY") -> {
                    val code = rest.getValue("BYDAY").uppercase()
                    weekday(code.takeLast(2), code.dropLast(2).toIntOrNull())
                }
                setOf("BYDAY", "BYSETPOS") ->
                    weekday(rest.getValue("BYDAY").uppercase(), rest.getValue("BYSETPOS").toIntOrNull())
                else -> null
            }
        }

        private fun weekday(code: String, ordinal: Int?): MonthDay? {
            val index = CODES.indexOf(code)
            if (index < 0 || ordinal == null || ordinal !in -1..5 || ordinal == 0) return null
            return MonthDay.Weekday(ordinal, DayOfWeek.of(index + 1))
        }

        /** The same kind of day as [before], read off the [date] the user picked. */
        private fun moved(before: MonthDay, date: LocalDate): MonthDay = when (before) {
            is MonthDay.Number -> MonthDay.Number(date.dayOfMonth)
            MonthDay.Last ->
                if (date.dayOfMonth == date.lengthOfMonth()) MonthDay.Last else MonthDay.Number(date.dayOfMonth)
            is MonthDay.Weekday -> {
                val nth = (date.dayOfMonth - 1) / 7 + 1
                val inLastWeek = date.dayOfMonth > date.lengthOfMonth() - 7
                // Most months have no fifth weekday, so that one is written as the last.
                val last = nth == 5 || (before.ordinal == -1 && inLastWeek)
                MonthDay.Weekday(if (last) -1 else nth, date.dayOfWeek)
            }
        }

        private fun monthParts(
            byParts: Map<String, String>,
            day: MonthDay,
            date: LocalDate,
        ): Map<String, String> = buildMap {
            if ("BYMONTH" in byParts) put("BYMONTH", date.monthValue.toString())
            when (day) {
                is MonthDay.Number -> if ("BYMONTHDAY" in byParts) put("BYMONTHDAY", day.day.toString())
                MonthDay.Last -> put("BYMONTHDAY", "-1")
                is MonthDay.Weekday -> {
                    val code = CODES[day.day.value - 1]
                    if ("BYSETPOS" in byParts) {
                        put("BYDAY", code)
                        put("BYSETPOS", day.ordinal.toString())
                    } else {
                        put("BYDAY", "${day.ordinal}$code")
                    }
                }
            }
        }

        /** The weekdays of a rule moved along, or null if it is limited by anything else. */
        private fun weekParts(
            parts: List<Pair<String, String>>,
            byParts: Map<String, String>,
            days: Long,
        ): Map<String, String>? {
            if (byParts.isEmpty()) return emptyMap()
            if (byParts.keys != setOf("BYDAY")) return null
            val codes = byParts.getValue("BYDAY").uppercase().split(',').map { it.trim() }
            if (codes.any { it !in CODES }) return null
            fun move(code: String) = CODES[Math.floorMod(CODES.indexOf(code) + days, 7)]
            return buildMap {
                put("BYDAY", codes.map(::move).sortedBy(CODES::indexOf).joinToString(","))
                // "Every second week on Monday and Sunday" depends on where a week begins, so the
                // week has to move with its days or the pairs are split differently.
                val map = parts.toMap()
                if (codes.size > 1 && (map["INTERVAL"]?.toIntOrNull() ?: 1) > 1) {
                    put("WKST", move(map["WKST"]?.uppercase()?.takeIf { it in CODES } ?: "MO"))
                }
            }
        }

        private fun rewrite(
            parts: List<Pair<String, String>>,
            changed: Map<String, String>,
            moveUntil: (LocalDateTime) -> LocalDateTime?,
            fromZone: ZoneId,
            toZone: ZoneId,
            toAllDay: Boolean,
        ): String {
            val written = parts.map { (key, value) ->
                key to when (key) {
                    "UNTIL" -> readUntil(value, fromZone)?.let(moveUntil)
                        ?.let { writeUntil(it, toZone, toAllDay) } ?: value
                    else -> changed[key] ?: value
                }
            }
            val added = changed.filterKeys { key -> parts.none { it.first == key } }.toList()
            return (written + added).joinToString(";") { (k, v) -> "$k=$v" }
        }

        /** UNTIL as wall time in [zone]. A plain date includes the whole of that day. */
        private fun readUntil(value: String, zone: ZoneId): LocalDateTime? = runCatching {
            when {
                value.length == 8 -> LocalDate.parse(value, BASIC_ISO_DATE).atTime(23, 59, 59)
                value.endsWith("Z", ignoreCase = true) -> LocalDateTime.parse(value.dropLast(1), LOCAL)
                    .atZone(ZoneOffset.UTC).withZoneSameInstant(zone).toLocalDateTime()
                else -> LocalDateTime.parse(value, LOCAL)
            }
        }.getOrNull()

        private fun writeUntil(until: LocalDateTime, zone: ZoneId, allDay: Boolean): String =
            if (allDay) {
                until.toLocalDate().format(BASIC_ISO_DATE)
            } else {
                until.atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(LOCAL) + "Z"
            }

        private val LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
        private val CODES = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
    }
}
