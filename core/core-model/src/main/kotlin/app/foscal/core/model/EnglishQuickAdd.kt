package app.foscal.core.model

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * The English half of [QuickAddParser]: "Dentist on Friday at 9:30am", "next Monday", "Oct 19",
 * "19th of October", "Oct 19-23", "in 2 weeks", "from 2 to 4pm", "14:00-15:30".
 *
 * A number is a time or a date only with something next to it that says so: am/pm, a colon, "from",
 * a month. "2 tickets" and "Room 2-4" stay in the title. Dates such as 10/11 stay there too, because
 * they mean different days in the US and in Britain.
 */
internal object EnglishQuickAdd {

    private const val START = """(?<![\p{L}\p{N}])"""
    private const val END = """(?![\p{L}\p{N}])"""

    private fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

    val allDayPhrase = regex("""${START}all[\s-]?day$END""")

    /** "to" and "-" between the two ends of a range. The words need a space on both sides. */
    private const val TO = """(?:\s*[-–]\s*|\s+(?:to|until|till|through)\s+)"""

    // Full names first, so the alternation takes the whole word before the end check.
    private const val WEEKDAYS = "monday|tuesday|wednesday|thursday|friday|saturday|sunday|" +
        "mon|tues|tue|wed|thurs|thur|thu|fri|sat|sun"

    private const val MONTHS = "january|february|march|april|may|june|july|august|september|" +
        "october|november|december|jan|feb|mar|apr|jun|jul|aug|sept|sep|oct|nov|dec"

    // ---- Times ------------------------------------------------------------------------------

    private const val HALF = """(?:\s*([ap])\.?m$END\.?)"""

    private val timeRange = regex(
        """$START(?:(from|between)\s+|(?:at|@)\s*)?(\d{1,2})(?::(\d{2}))?$HALF?""" +
            """(?:$TO|\s+and\s+)(\d{1,2})(?::(\d{2}))?$HALF?(?![\d:]|\p{L}|\s+(?:of\s+)?(?:$MONTHS)$END)""",
    )
    private val time12 = regex("""$START(?:(?:at|@)\s*)?(\d{1,2})(?::(\d{2}))?$HALF""")
    private val time24 = regex("""$START(?:(?:at|@)\s*)?([01]?\d|2[0-3]):([0-5]\d)(?!\d)""")

    /** "at 9", only at the end or before a day: "at 5 Guys" is a place. */
    private val atHour = regex(
        """${START}at\s+(\d{1,2})(?=\s*$|\s+(?:on|today|tomorrow|tmrw|next|this|$WEEKDAYS)$END)""",
    )
    private val noon = regex("""$START(?:at\s+)?noon$END""")
    private val midnight = regex("""$START(?:at\s+)?midnight$END""")

    /**
     * Each search skips a match whose numbers are out of range and keeps looking. The parser runs on
     * every keystroke inside composition, so an impossible time such as "3:75pm" has to stay in the
     * text and must not reach `LocalTime.of`.
     *
     * With [german], "am" may be the German "on": "3 am Freitag" is three of something on Friday.
     * Only a closing "am", or one written against the number, is the morning there.
     */
    fun findTime(text: String, use24Hour: Boolean, german: Boolean): QuickAddTime? {
        fun isGermanOn(match: MatchResult) = german && match.value.lowercase().endsWith(" am") &&
            text.substring(match.range.last + 1).isNotBlank()

        timeRange.findAll(text).forEach { m ->
            val (marker, startHour, startMinute, startHalf, endHour) = m.destructured
            val endMinute = m.groupValues[6]
            val endHalf = m.groupValues[7]
            val hasColon = startMinute.isNotEmpty() || endMinute.isNotEmpty()
            val hasHalf = startHalf.isNotEmpty() || endHalf.isNotEmpty()
            if (marker.isEmpty() && !hasColon && !hasHalf) return@forEach
            // "and" is a range only after "between": "lunch 1pm and 3pm" is two times.
            val and = Regex("""\sand\s""", RegexOption.IGNORE_CASE).containsMatchIn(m.value)
            if (and != marker.equals("between", ignoreCase = true)) return@forEach
            if (isGermanOn(m)) return@forEach
            val (start, end) = if (hasHalf) {
                halfDayRange(startHour, startMinute, startHalf, endHour, endMinute, endHalf)
            } else {
                writtenRange(startHour, startMinute, endHour, endMinute, use24Hour)
            } ?: return@forEach
            return QuickAddTime(m.range, start, end)
        }
        time12.findAll(text).forEach { m ->
            if (isGermanOn(m)) return@forEach
            val time = halfDay(m.groupValues[1], m.groupValues[2], m.groupValues[3]) ?: return@forEach
            return QuickAddTime(m.range, time)
        }
        time24.find(text)?.let { m ->
            return QuickAddTime(m.range, written(m.groupValues[1], m.groupValues[2], use24Hour) ?: return@let)
        }
        atHour.findAll(text).forEach { m ->
            val hour = QuickAddParser.twelveHourGuess(m.groupValues[1])
            if (hour in 0..23) return QuickAddTime(m.range, LocalTime.of(hour, 0))
        }
        noon.find(text)?.let { return QuickAddTime(it.range, LocalTime.NOON) }
        midnight.find(text)?.let { return QuickAddTime(it.range, LocalTime.MIDNIGHT) }
        return null
    }

    /**
     * A range where one end says am or pm. The other end takes the same half of the day, or the other
     * half when the range would otherwise run backwards: "2-4pm" starts at 14:00, "11-1pm" at 11:00.
     */
    private fun halfDayRange(
        startHour: String,
        startMinute: String,
        startHalf: String,
        endHour: String,
        endMinute: String,
        endHalf: String,
    ): Pair<LocalTime, LocalTime>? {
        val start = halfDay(startHour, startMinute, startHalf.ifEmpty { endHalf }) ?: return null
        val end = halfDay(endHour, endMinute, endHalf.ifEmpty { startHalf }) ?: return null
        return when {
            start < end -> start to end
            startHalf.isEmpty() -> start.plusHours(12) to end
            endHalf.isEmpty() -> start to end.plusHours(12)
            else -> start to end
        }
    }

    /** A range without am or pm. "9:00-5:00" and "from 9 to 5" end in the afternoon. */
    private fun writtenRange(
        startHour: String,
        startMinute: String,
        endHour: String,
        endMinute: String,
        use24Hour: Boolean,
    ): Pair<LocalTime, LocalTime>? {
        val start = written(startHour, startMinute, use24Hour) ?: return null
        val end = written(endHour, endMinute, use24Hour) ?: return null
        val afternoon = end <= start && start.hour < 12 && end.hour in 1..11 && !endHour.startsWith("0")
        return start to if (afternoon) end.plusHours(12) else end
    }

    /** [half] is "a" or "p". */
    private fun halfDay(hourText: String, minuteText: String, half: String): LocalTime? {
        val hour = hourText.toInt()
        val minute = minuteText.ifEmpty { "0" }.toInt()
        if (hour !in 1..12 || minute !in 0..59) return null
        return LocalTime.of(hour % 12 + if (half.equals("p", ignoreCase = true)) 12 else 0, minute)
    }

    private fun written(hourText: String, minuteText: String, use24Hour: Boolean): LocalTime? {
        val hour = if (use24Hour) hourText.toInt() else QuickAddParser.twelveHourGuess(hourText)
        val minute = minuteText.ifEmpty { "0" }.toInt()
        return if (hour in 0..23 && minute in 0..59) LocalTime.of(hour, minute) else null
    }

    // ---- Dates ------------------------------------------------------------------------------

    private const val WEEKDAY_PREFIX = """(?:(?:$WEEKDAYS)$END\.?,?\s+)?"""
    private const val DAY = """(\d{1,2})(?:st|nd|rd|th)?$END"""
    private const val MONTH = """($MONTHS)$END\.?"""
    private const val YEAR = """(?:,?\s+(\d{4})$END)?"""

    /** "Oct 19-23", "October 19 to November 2, 2027". */
    private val monthFirstRange = regex(
        """$START(?:(?:from|on)\s+)?$WEEKDAY_PREFIX$MONTH\s+$DAY$YEAR$TO$WEEKDAY_PREFIX(?:$MONTH\s+)?""" +
            """$DAY(?!\s+(?:$MONTHS)$END)$YEAR""",
    )

    /** "19-23 Oct", "from the 19th to the 23rd of October 2027", "28 Dec to 2 Jan". */
    private val dayFirstRange = regex(
        """$START(?:(?:from|on)\s+)?(?:the\s+)?$WEEKDAY_PREFIX$DAY(?:\s+(?:of\s+)?$MONTH$YEAR)?$TO""" +
            """(?:the\s+)?$WEEKDAY_PREFIX$DAY\s+(?:of\s+)?$MONTH$YEAR""",
    )
    private val monthFirst = regex("""$START(?:on\s+)?$WEEKDAY_PREFIX$MONTH\s+$DAY$YEAR""")
    private val dayFirst = regex(
        """$START(?:on\s+)?(?:the\s+)?$WEEKDAY_PREFIX$DAY\s+(?:of\s+)?$MONTH$YEAR""",
    )
    private val isoDate = regex("""$START(?:on\s+)?(\d{4})-(\d{2})-(\d{2})(?![\d-])""")

    private val today = regex("""$START(?:today|tonight)$END""")
    private val dayAfterTomorrow = regex("""$START(?:the\s+)?day\s+after\s+tomorrow$END""")
    private val tomorrow = regex("""$START(?:tomorrow|tmrw)$END""")
    private val inDays = regex("""${START}in\s+(\d{1,3}|an?|one|two|three)\s+(day|week)s?$END""")
    private val nextWeekday = regex("""$START(?:on\s+)?next\s+($WEEKDAYS)$END""")
    private val weekday = regex("""$START(?:(?:on|this)\s+)?($WEEKDAYS)$END""")

    fun findDate(text: String, now: LocalDate): QuickAddDate? {
        monthFirstRange.findAll(text).forEach { m ->
            val g = m.groupValues
            range(now, g[2], g[1], g[3], g[5], g[4].ifEmpty { g[1] }, g[6])
                ?.let { (start, end) -> return QuickAddDate(m.range, start, end) }
        }
        dayFirstRange.findAll(text).forEach { m ->
            val g = m.groupValues
            range(now, g[1], g[2].ifEmpty { g[5] }, g[3], g[4], g[5], g[6])
                ?.let { (start, end) -> return QuickAddDate(m.range, start, end) }
        }
        monthFirst.findAll(text).forEach { m ->
            val (month, day, year) = m.destructured
            dateOf(now, day, month, year)?.let { return QuickAddDate(m.range, it) }
        }
        dayFirst.findAll(text).forEach { m ->
            val (day, month, year) = m.destructured
            dateOf(now, day, month, year)?.let { return QuickAddDate(m.range, it) }
        }
        isoDate.findAll(text).forEach { m ->
            val (year, month, day) = m.destructured
            safeDate(year.toInt(), month.toInt(), day.toInt())?.let { return QuickAddDate(m.range, it) }
        }
        today.find(text)?.let { return QuickAddDate(it.range, now) }
        dayAfterTomorrow.find(text)?.let { return QuickAddDate(it.range, now.plusDays(2)) }
        tomorrow.find(text)?.let { return QuickAddDate(it.range, now.plusDays(1)) }
        inDays.find(text)?.let { m ->
            val count = when (val word = m.groupValues[1].lowercase()) {
                "a", "an", "one" -> 1L
                "two" -> 2L
                "three" -> 3L
                else -> word.toLong()
            }
            val days = if (m.groupValues[2].equals("week", ignoreCase = true)) count * 7 else count
            return QuickAddDate(m.range, now.plusDays(days))
        }

        // "next <weekday>" is the first one strictly after today, a bare weekday may be today.
        nextWeekday.find(text)?.let { m ->
            return QuickAddDate(m.range, QuickAddParser.nextAfter(now, weekdayOf(m.groupValues[1]), strict = true))
        }
        weekday.findAll(text).forEach { m ->
            val word = m.groups[1]!!
            if (!readsAsWeekday(word.value, text.substring(m.range.last + 1))) return@forEach
            return QuickAddDate(m.range, QuickAddParser.nextAfter(now, weekdayOf(word.value), strict = false))
        }
        return null
    }

    /** The end decides the year; the start is the last such day before it. */
    private fun range(
        now: LocalDate,
        startDay: String,
        startMonth: String,
        startYear: String,
        endDay: String,
        endMonth: String,
        endYear: String,
    ): Pair<LocalDate, LocalDate>? {
        val end = dateOf(now, endDay, endMonth, endYear) ?: return null
        val month = monthOf(startMonth)
        val year = startYear.toIntOrNull() ?: if (month > end.monthValue) end.year - 1 else end.year
        val start = safeDate(year, month, startDay.toInt()) ?: return null
        return if (start.isAfter(end)) null else start to end
    }

    /** Without a year, the next time that day comes round. */
    private fun dateOf(now: LocalDate, day: String, month: String, year: String): LocalDate? {
        val m = monthOf(month)
        val d = day.toInt()
        if (year.isNotEmpty()) return safeDate(year.toInt(), m, d)
        return safeDate(now.year, m, d)?.takeUnless { it.isBefore(now) } ?: safeDate(now.year + 1, m, d)
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }

    private fun monthOf(name: String): Int =
        listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
            .indexOf(name.lowercase().take(3)) + 1

    private fun weekdayOf(name: String): DayOfWeek =
        DayOfWeek.entries.first { it.name.startsWith(name.take(3), ignoreCase = true) }

    /**
     * Whether a weekday on its own means a day. An abbreviation in capitals is an acronym ("SAT
     * prep"). "sat", "sun" and "wed" are also English words, so one followed by a capitalised word is
     * read as the start of a name ("Sun Valley"). "next" in front removes both doubts, so
     * [findDate] does not ask there.
     */
    private fun readsAsWeekday(word: String, following: String): Boolean {
        if (word.length > 5 || word.lowercase() == "monday") return true
        if (word == word.uppercase()) return false
        if (word.lowercase() !in setOf("sat", "sun", "wed")) return true
        return following.trimStart().firstOrNull()?.isUpperCase() != true
    }
}
