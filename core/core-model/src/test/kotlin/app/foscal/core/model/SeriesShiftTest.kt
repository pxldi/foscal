package app.foscal.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class SeriesShiftTest {

    private val vienna = ZoneId.of("Europe/Vienna")

    private fun at(text: String, zone: ZoneId = vienna): Instant =
        LocalDateTime.parse(text).atZone(zone).toInstant()

    private fun shift(rule: String, from: String, to: String) =
        SeriesShift.of(rule, at(from), at(to), vienna, vienna, fromAllDay = false, toAllDay = false)

    @Test
    fun `an untouched time leaves the rule and every occurrence alone`() {
        val shift = shift("FREQ=WEEKLY;BYDAY=MO;WKST=SU", "2027-03-01T10:00", "2027-03-01T10:00")
        assertFalse(shift.changesTimes)
        assertEquals("FREQ=WEEKLY;BYDAY=MO;WKST=SU", shift.rrule)
        assertEquals(at("2027-02-01T10:00"), shift.instant(at("2027-02-01T10:00")))
    }

    @Test
    fun `a move keeps its wall time across a clock change`() {
        // The occurrence is in summer time and the first one in winter time.
        val shift = shift("FREQ=DAILY", "2027-04-05T10:00", "2027-04-05T12:00")
        assertEquals(at("2027-03-01T12:00"), shift.instant(at("2027-03-01T10:00")))
    }

    @Test
    fun `weekdays move with the day`() {
        val shift = shift("FREQ=WEEKLY;BYDAY=MO,WE,SU;COUNT=9", "2027-03-01T10:00", "2027-03-02T10:00")
        assertEquals("FREQ=WEEKLY;BYDAY=MO,TU,TH;COUNT=9", shift.rrule)
        assertEquals(at("2027-02-23T10:00"), shift.instant(at("2027-02-22T10:00")))
    }

    @Test
    fun `a time change on the same day keeps the weekdays`() {
        val shift = shift("FREQ=WEEKLY;BYDAY=MO", "2027-03-01T10:00", "2027-03-01T08:30")
        assertEquals("FREQ=WEEKLY;BYDAY=MO", shift.rrule)
    }

    @Test
    fun `the start of the week moves along when the interval depends on it`() {
        val shift = shift("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,SU", "2027-03-01T10:00", "2027-03-02T10:00")
        assertEquals("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,TU;WKST=TU", shift.rrule)
    }

    @Test
    fun `the end moves with the series`() {
        // Ends on its last occurrence, 10 March 10:00 in Vienna. Left alone, the 12:00 one is cut off.
        val shift = shift("FREQ=DAILY;UNTIL=20270310T090000Z", "2027-03-01T10:00", "2027-03-01T12:00")
        assertEquals("FREQ=DAILY;UNTIL=20270310T110000Z", shift.rrule)
    }

    @Test
    fun `a day of the month follows the day picked`() {
        val shift = shift("FREQ=MONTHLY;BYMONTHDAY=15", "2027-03-15T10:00", "2027-03-17T10:00")
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=17", shift.rrule)
        assertEquals(at("2027-01-17T10:00"), shift.instant(at("2027-01-15T10:00")))
    }

    @Test
    fun `a monthly series moved back over the month end keeps one day of the month`() {
        val shift = shift("FREQ=MONTHLY", "2027-03-01T10:00", "2027-02-28T10:00")
        assertEquals(at("2026-12-28T10:00"), shift.instant(at("2027-01-01T10:00")))
    }

    @Test
    fun `an ordinal weekday is read off the new date`() {
        // Second Tuesday to second Thursday. In September 2026 the second Thursday comes first.
        val shift = shift("FREQ=MONTHLY;BYDAY=2TU", "2027-03-09T10:00", "2027-03-11T10:00")
        assertEquals("FREQ=MONTHLY;BYDAY=2TH", shift.rrule)
        assertEquals(at("2026-09-10T10:00"), shift.instant(at("2026-09-08T10:00")))
        assertEquals(at("2026-12-10T10:00"), shift.instant(at("2026-12-08T10:00")))
    }

    @Test
    fun `the last weekday stays the last one, also when written with BYSETPOS`() {
        assertEquals(
            "FREQ=MONTHLY;BYDAY=-1TH",
            shift("FREQ=MONTHLY;BYDAY=-1FR", "2027-03-26T10:00", "2027-03-25T10:00").rrule,
        )
        assertEquals(
            "FREQ=MONTHLY;BYDAY=TH;BYSETPOS=-1",
            shift("FREQ=MONTHLY;BYDAY=FR;BYSETPOS=-1", "2027-03-26T10:00", "2027-03-25T10:00").rrule,
        )
    }

    @Test
    fun `a yearly rule follows into another month`() {
        val shift = shift("FREQ=YEARLY;BYMONTH=3;BYMONTHDAY=31", "2027-03-31T10:00", "2027-04-02T10:00")
        assertEquals("FREQ=YEARLY;BYMONTH=4;BYMONTHDAY=2", shift.rrule)
        assertEquals(at("2025-04-02T10:00"), shift.instant(at("2025-03-31T10:00")))
    }

    @Test
    fun `the end of a monthly series keeps its last month`() {
        // The 15th of June is the last one. Two days later it would fall behind an end on the 16th.
        val shift = shift(
            "FREQ=MONTHLY;BYMONTHDAY=15;UNTIL=20270616T215959Z",
            "2027-03-15T10:00",
            "2027-03-17T10:00",
        )
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=17;UNTIL=20270617T215959Z", shift.rrule)
    }

    @Test
    fun `a rule naming several month days has no equivalent on another day`() {
        val rule = "FREQ=MONTHLY;BYMONTHDAY=1,15"
        assertNull(shift(rule, "2027-03-15T10:00", "2027-03-16T10:00").rrule)
        assertEquals(rule, shift(rule, "2027-03-15T10:00", "2027-03-15T11:00").rrule)
    }

    @Test
    fun `turning a timed series into an all-day one writes the end as a date`() {
        val shift = SeriesShift.of(
            "FREQ=DAILY;UNTIL=20270310T225959Z",
            at("2027-03-03T10:00"),
            at("2027-03-03T00:00", ZoneOffset.UTC),
            vienna,
            ZoneOffset.UTC,
            fromAllDay = false,
            toAllDay = true,
        )
        assertEquals("FREQ=DAILY;UNTIL=20270310", shift.rrule)
        assertEquals(at("2027-03-01T00:00", ZoneOffset.UTC), shift.instant(at("2027-03-01T10:00")))
    }

    @Test
    fun `turning an all-day series into a timed one keeps its last day`() {
        val shift = SeriesShift.of(
            "FREQ=DAILY;UNTIL=20270310",
            at("2027-03-03T00:00", ZoneOffset.UTC),
            at("2027-03-03T10:00"),
            ZoneOffset.UTC,
            vienna,
            fromAllDay = true,
            toAllDay = false,
        )
        // 11 March 09:59:59 in Vienna: after the 10th at 10:00, before the 11th at 10:00.
        assertEquals("FREQ=DAILY;UNTIL=20270311T085959Z", shift.rrule)
        assertEquals(at("2027-03-01T10:00"), shift.instant(at("2027-03-01T00:00", ZoneOffset.UTC)))
    }
}
