package app.foscal.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickAddParserTest {

    // A fixed "today" so date math is deterministic: Wednesday 2026-07-08.
    private val today = LocalDate.of(2026, 7, 8)

    @Test
    fun `bare text becomes the title with no date or time`() {
        val r = QuickAddParser.parse("Lunch with Sam", today)
        assertEquals("Lunch with Sam", r.title)
        assertNull(r.date)
        assertNull(r.time)
        assertFalse(r.allDay)
    }

    @Test
    fun `blank input falls back to untitled`() {
        val r = QuickAddParser.parse("   ", today)
        assertEquals("", r.title)
    }

    @Test
    fun `parses today`() {
        val r = QuickAddParser.parse("Standup today", today)
        assertEquals(today, r.date)
        assertEquals("Standup", r.title)
    }

    @Test
    fun `parses tomorrow and tmrw`() {
        assertEquals(today.plusDays(1), QuickAddParser.parse("Call tomorrow", today).date)
        assertEquals(today.plusDays(1), QuickAddParser.parse("Call tmrw", today).date)
    }

    @Test
    fun `bare weekday resolves on or after today`() {
        // Today is Wednesday; "monday" -> next Monday (5 days forward).
        val r = QuickAddParser.parse("Gym monday", today)
        assertEquals(LocalDate.of(2026, 7, 13), r.date)
        assertEquals("Gym", r.title)
    }

    @Test
    fun `bare weekday matching today resolves to today`() {
        // Today is Wednesday; "wednesday" -> today.
        val r = QuickAddParser.parse("Pickup wed", today)
        assertEquals(today, r.date)
    }

    @Test
    fun `next weekday skips today`() {
        // "next wed" from Wednesday 2026-07-08 -> 2026-07-15.
        val r = QuickAddParser.parse("Review next wed", today)
        assertEquals(LocalDate.of(2026, 7, 15), r.date)
    }

    @Test
    fun `does not read a weekday out of a longer word`() {
        // "monthly" must not be read as "mon".
        val r = QuickAddParser.parse("Monthly review", today)
        assertEquals("Monthly review", r.title)
        assertNull(r.date)
    }

    @Test
    fun `parses 12h time with colon and am`() {
        val r = QuickAddParser.parse("Flight at 7:30am", today)
        assertEquals(LocalTime.of(7, 30), r.time)
        assertEquals("Flight", r.title)
    }

    @Test
    fun `parses 12h time without colon and pm`() {
        val r = QuickAddParser.parse("Dinner 8pm", today)
        assertEquals(LocalTime.of(20, 0), r.time)
    }

    @Test
    fun `parses 12h time with variant suffix`() {
        assertEquals(LocalTime.of(15, 0), QuickAddParser.parse("Meet 3 p.m.", today).time)
        assertEquals(LocalTime.of(0, 0), QuickAddParser.parse("Meet 12am", today).time)
        assertEquals(LocalTime.of(12, 0), QuickAddParser.parse("Meet 12pm", today).time)
    }

    @Test
    fun `parses 24h time`() {
        val r = QuickAddParser.parse("Train 13:45", today)
        assertEquals(LocalTime.of(13, 45), r.time)
    }

    @Test
    fun `the 24-hour clock reads a bare time as written`() {
        val time = { text: String -> QuickAddParser.parse(text, today, use24Hour = true).time }
        assertEquals(LocalTime.of(3, 30), time("Call 3:30"))
        assertEquals(LocalTime.of(9, 0), time("Call 9:00"))
        assertEquals(LocalTime.of(12, 15), time("Call 12:15"))
    }

    @Test
    fun `the 12-hour clock reads 1 to 6 as afternoon, 7 to 11 as morning and 12 as noon`() {
        val time = { text: String -> QuickAddParser.parse(text, today, use24Hour = false).time }
        assertEquals(LocalTime.of(13, 0), time("Call 1:00"))
        assertEquals(LocalTime.of(15, 30), time("Call 3:30"))
        assertEquals(LocalTime.of(18, 59), time("Call 6:59"))
        assertEquals(LocalTime.of(7, 0), time("Call 7:00"))
        assertEquals(LocalTime.of(11, 45), time("Call 11:45"))
        assertEquals(LocalTime.of(12, 15), time("Call 12:15"))
    }

    @Test
    fun `the 12-hour clock leaves explicit times alone`() {
        val time = { text: String -> QuickAddParser.parse(text, today, use24Hour = false).time }
        assertEquals(LocalTime.of(15, 30), time("Call 15:30"))
        assertEquals(LocalTime.of(0, 30), time("Call 0:30"))
        assertEquals(LocalTime.of(3, 30), time("Call 03:30"))
        assertEquals(LocalTime.of(3, 30), time("Call 3:30am"))
        assertEquals(LocalTime.of(15, 30), time("Call 3:30pm"))
    }

    @Test
    fun `noon and midnight`() {
        assertEquals(LocalTime.of(12, 0), QuickAddParser.parse("Lunch noon", today).time)
        assertEquals(LocalTime.of(0, 0), QuickAddParser.parse("Walk midnight", today).time)
    }

    @Test
    fun `bare numbers without am-pm or colon stay in the title`() {
        val r = QuickAddParser.parse("Buy 2 tickets", today)
        assertEquals("Buy 2 tickets", r.title)
        assertNull(r.time)
    }

    @Test
    fun `all-day marker sets allDay and strips the time`() {
        val r = QuickAddParser.parse("Conference all day", today)
        assertTrue(r.allDay)
        assertEquals("Conference", r.title)
        assertNull(r.time)
    }

    @Test
    fun `all-day hyphen form also matches`() {
        val r = QuickAddParser.parse("PTO all-day tomorrow", today)
        assertTrue(r.allDay)
        assertEquals(today.plusDays(1), r.date)
        assertEquals("PTO", r.title)
    }

    @Test
    fun `combined date and time`() {
        val r = QuickAddParser.parse("Dentist friday 9:30am", today)
        // Today Wed 2026-07-08 -> friday 2026-07-10.
        assertEquals(LocalDate.of(2026, 7, 10), r.date)
        assertEquals(LocalTime.of(9, 30), r.time)
        assertEquals("Dentist", r.title)
    }

    @Test
    fun `impossible times stay in the title without throwing`() {
        for (input in listOf("Lunch 3:75pm", "Lunch 25:00", "Lunch 99am", "Lunch 12:60", "Lunch 13pm", "Lunch 0am")) {
            val r = QuickAddParser.parse(input, today)
            assertNull(input, r.time)
            assertEquals(input, input, r.title)
        }
    }

    @Test
    fun `an impossible time does not hide a valid one after it`() {
        val r = QuickAddParser.parse("Room 3:75pm or 4pm", today)
        assertEquals(LocalTime.of(16, 0), r.time)
        assertEquals("Room 3:75pm or", r.title)
    }

    @Test
    fun `every prefix of a typed time parses without throwing`() {
        val typed = "Lunch 3:75pm tomorrow"
        for (end in 1..typed.length) QuickAddParser.parse(typed.take(end), today)
    }

    @Test
    fun `the small words in front of a date and a time leave the title with them`() {
        val wed = QuickAddParser.parse("Wedding on Wed", today)
        assertEquals(today, wed.date)
        assertEquals("Wedding", wed.title)
        val r = QuickAddParser.parse("Dentist on Friday at 9:30am", today)
        assertEquals(LocalDate.of(2026, 7, 10), r.date)
        assertEquals(LocalTime.of(9, 30), r.time)
        assertEquals("Dentist", r.title)
    }

    @Test
    fun `an abbreviation in capitals is an acronym`() {
        val r = QuickAddParser.parse("SAT prep", today)
        assertNull(r.date)
        assertEquals("SAT prep", r.title)
    }

    @Test
    fun `a day word that starts a name is not a weekday`() {
        val r = QuickAddParser.parse("Ski trip Sun Valley", today)
        assertNull(r.date)
        assertEquals("Ski trip Sun Valley", r.title)
    }

    @Test
    fun `a day word before lowercase text or a time is still a weekday`() {
        // Today is Wednesday 2026-07-08; Sunday is 2026-07-12.
        assertEquals(LocalDate.of(2026, 7, 12), QuickAddParser.parse("Brunch Sun 11am", today).date)
        assertEquals(LocalDate.of(2026, 7, 11), QuickAddParser.parse("Hike sat morning", today).date)
    }

    @Test
    fun `a rejected day word does not hide a real weekday later`() {
        val r = QuickAddParser.parse("SAT prep friday", today)
        assertEquals(LocalDate.of(2026, 7, 10), r.date)
        assertEquals("SAT prep", r.title)
    }

    @Test
    fun `next overrides the name rule`() {
        val r = QuickAddParser.parse("Call next Sun Mum", today)
        assertEquals(LocalDate.of(2026, 7, 12), r.date)
        assertEquals("Call Mum", r.title)
    }

    @Test
    fun `the name rules cost a title-case or shouted abbreviation its date`() {
        // The price of reading "Sun Valley" and "SAT prep" as names. Spelled out, the day still counts.
        assertNull(QuickAddParser.parse("Sat Dinner with Mum", today).date)
        assertNull(QuickAddParser.parse("GYM FRI", today).date)
        assertEquals(LocalDate.of(2026, 7, 11), QuickAddParser.parse("Saturday Dinner with Mum", today).date)
    }

    private fun assertDates(input: String, start: LocalDate, end: LocalDate? = null) {
        val r = QuickAddParser.parse(input, today)
        assertEquals(input, start, r.date)
        assertEquals(input, end, r.endDate)
        assertEquals(input, "Trip", r.title)
        assertEquals(input, end != null, r.allDay)
    }

    @Test
    fun `a day with a month name is a date`() {
        val oct19 = LocalDate.of(2026, 10, 19)
        for (text in listOf("Oct 19", "October 19th", "19 Oct", "19th of October", "on Mon, Oct 19", "2026-10-19")) {
            assertDates("Trip $text", oct19)
        }
        assertDates("Oct 19 Trip", oct19)
        assertDates("Trip Oct 19, 2027", LocalDate.of(2027, 10, 19))
        // Already past this year.
        assertDates("Trip May 5", LocalDate.of(2027, 5, 5))
        assertDates("Trip July 8", today)
    }

    @Test
    fun `a span of days is an all-day event`() {
        val start = LocalDate.of(2026, 10, 19)
        val end = LocalDate.of(2026, 10, 23)
        for (text in listOf("Oct 19-23", "Oct 19 to 23", "from Oct 19 to Oct 23", "19-23 Oct", "from 19 to 23 October",
            "from the 19th to the 23rd of October")) {
            assertDates("Trip $text", start, end)
        }
        assertDates("Trip Dec 28 to Jan 2", LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 2))
        assertDates("Trip 28 Dec – 2 Jan 2028", LocalDate.of(2027, 12, 28), LocalDate.of(2028, 1, 2))
    }

    @Test
    fun `days counted from today`() {
        assertDates("Trip the day after tomorrow", today.plusDays(2))
        assertDates("Trip in 3 days", today.plusDays(3))
        assertDates("Trip in 2 weeks", today.plusDays(14))
        assertDates("Trip in a week", today.plusDays(7))
        assertDates("Trip tonight", today)
    }

    private fun assertTimes(input: String, start: LocalTime, end: LocalTime?, use24Hour: Boolean = true) {
        val r = QuickAddParser.parse(input, today, use24Hour)
        assertEquals(input, start, r.time)
        assertEquals(input, end, r.endTime)
        assertEquals(input, "Call", r.title)
    }

    @Test
    fun `a time range sets the end`() {
        val two = LocalTime.of(14, 0)
        val four = LocalTime.of(16, 0)
        for (text in listOf("2-4pm", "2pm-4pm", "2 to 4 pm", "from 2 to 4pm", "2pm - 4", "14:00-16:00",
            "between 2 and 4 p.m.", "from 14 to 16")) {
            assertTimes("Call $text", two, four)
        }
        assertTimes("Call 11-1pm", LocalTime.of(11, 0), LocalTime.of(13, 0))
        assertTimes("Call 10am-2", LocalTime.of(10, 0), two)
        assertTimes("Call 11pm-1am", LocalTime.of(23, 0), LocalTime.of(1, 0))
        assertTimes("Call 9:30-11am", LocalTime.of(9, 30), LocalTime.of(11, 0))
        assertTimes("Call from 9 to 5", LocalTime.of(9, 0), LocalTime.of(17, 0))
        assertTimes("Call 2:00-4:00", two, four, use24Hour = false)
    }

    @Test
    fun `a range of days and a range of hours in one text`() {
        val r = QuickAddParser.parse("Fair Oct 19-23 from 2 to 4pm", today)
        assertEquals("Fair", r.title)
        assertEquals(LocalDate.of(2026, 10, 19), r.date)
        assertEquals(LocalDate.of(2026, 10, 23), r.endDate)
        assertEquals(LocalTime.of(14, 0), r.time)
        assertEquals(LocalTime.of(16, 0), r.endTime)
    }

    @Test
    fun `at with a bare hour is a time only at the end or before a day`() {
        assertTimes("Call at 9", LocalTime.of(9, 0), null)
        assertTimes("Call at 3", LocalTime.of(15, 0), null)
        assertTimes("Call at 3 tomorrow", LocalTime.of(15, 0), null)
        assertNull(QuickAddParser.parse("Lunch at 5 Guys", today).time)
    }

    @Test
    fun `numbers that name something else stay in the title`() {
        for (input in listOf("Room 2-4", "Chapters 3 to 5", "Pay 10/11", "Mayor 5", "Order 66", "Lunch 1 and 3",
            "Oct 45", "Feb 30")) {
            val r = QuickAddParser.parse(input, today)
            assertNull(input, r.date)
            assertNull(input, r.time)
            assertEquals(input, input, r.title)
        }
    }

    @Test
    fun `every prefix of a typed range parses without throwing`() {
        for (typed in listOf("Fair Oct 39-93 from 22 to 44pm 2027", "Trip 28 Dec to 2 Jan 2028 9:75-11am")) {
            for (end in 1..typed.length) QuickAddParser.parse(typed.take(end), today, use24Hour = false)
        }
    }
}
