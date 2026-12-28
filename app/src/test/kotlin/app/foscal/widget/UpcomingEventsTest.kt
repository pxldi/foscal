package app.foscal.widget

import app.foscal.allDayEvent
import app.foscal.timedEvent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UpcomingEventsTest {

    private val newYork = ZoneId.of("America/New_York")
    private val berlin = ZoneId.of("Europe/Berlin")
    private val day = LocalDate.of(2026, 5, 12)

    private fun at(time: String, zone: ZoneId) = LocalDateTime.parse(time).atZone(zone).toInstant()

    @Test
    fun `an all-day event stays through the evening west of UTC`() {
        val today = allDayEvent(1, day)
        val shown = upcomingEvents(listOf(today), at("2026-05-12T22:00", newYork), newYork)
        assertEquals(listOf(1L), shown.map { it.id })
    }

    @Test
    fun `yesterday's all-day event is gone after midnight east of UTC`() {
        val yesterday = allDayEvent(1, day.minusDays(1))
        val shown = upcomingEvents(listOf(yesterday), at("2026-05-12T00:30", berlin), berlin)
        assertEquals(emptyList<Long>(), shown.map { it.id })
    }

    @Test
    fun `tomorrow's all-day event comes after tonight's timed one`() {
        val tomorrow = allDayEvent(1, day.plusDays(1))
        val tonight = timedEvent(2, at("2026-05-12T21:00", newYork), at("2026-05-12T22:00", newYork))
        val shown = upcomingEvents(listOf(tomorrow, tonight), at("2026-05-12T18:00", newYork), newYork)
        assertEquals(listOf(2L, 1L), shown.map { it.id })
    }

    @Test
    fun `an event that ended is gone and a running one stays`() {
        val over = timedEvent(1, at("2026-05-12T08:00", berlin), at("2026-05-12T09:00", berlin))
        val running = timedEvent(2, at("2026-05-11T20:00", berlin), at("2026-05-12T11:00", berlin))
        val shown = upcomingEvents(listOf(over, running), at("2026-05-12T10:00", berlin), berlin)
        assertEquals(listOf(2L), shown.map { it.id })
    }
}
