package app.foscal.widget

import app.foscal.allDayEvent
import app.foscal.timedEvent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthWidgetContentTest {

    private val zone = ZoneId.of("Europe/Vienna")
    private val day = LocalDate.of(2026, 12, 28)

    private fun at(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant()

    private fun events(count: Int) = (1L..count).map {
        timedEvent(it, at("2026-12-28T10:00"), at("2026-12-28T11:00"))
    }

    @Test
    fun `a paged widget stays on its month for the rest of the day`() {
        val paged = PagedMonth(YearMonth.of(2027, 3), day)
        assertEquals(YearMonth.of(2027, 3), shownMonth(paged, day))
    }

    @Test
    fun `a paged widget is back on the current month the next day`() {
        val paged = PagedMonth(YearMonth.of(2027, 3), day)
        assertEquals(YearMonth.of(2027, 1), shownMonth(paged, LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `a stored month is read back, and anything else is ignored`() {
        val paged = PagedMonth(YearMonth.of(2027, 3), day)
        assertEquals(paged, PagedMonth.parse(paged.store()))
        assertNull(PagedMonth.parse(null))
        assertNull(PagedMonth.parse("null 2026-12-28"))
        assertNull(PagedMonth.parse("2027-03"))
    }

    @Test
    fun `events that fit are all drawn`() {
        assertEquals(DayContent.Lines(events(3), more = 0), dayContent(events(3), lines = 3))
    }

    @Test
    fun `the last line counts the events that do not fit`() {
        assertEquals(DayContent.Lines(events(2), more = 3), dayContent(events(5), lines = 3))
    }

    @Test
    fun `a widget too short for two lines draws marks`() {
        assertEquals(DayContent.Marks(events(3)), dayContent(events(5), lines = 1))
        assertEquals(DayContent.Empty, dayContent(emptyList(), lines = 1))
    }

    @Test
    fun `lines never go below zero or past the views in the layout`() {
        assertEquals(0, linesThatFit(100f, weeks = 6, dayHeight = 20f, lineHeight = 15f))
        assertEquals(3, linesThatFit(330f, weeks = 5, dayHeight = 20f, lineHeight = 15f))
        assertEquals(MAX_LINES, linesThatFit(2000f, weeks = 4, dayHeight = 20f, lineHeight = 15f))
    }

    @Test
    fun `events over several days come before those of one day`() {
        val lunch = timedEvent(1, at("2026-12-28T12:00"), at("2026-12-28T13:00"))
        val night = timedEvent(2, at("2026-12-28T22:00"), at("2026-12-29T06:00"))
        val holiday = allDayEvent(3, day)
        assertEquals(
            listOf(3L, 2L, 1L),
            inWidgetOrder(listOf(lunch, night, holiday), zone).map { it.id },
        )
    }
}
