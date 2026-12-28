package app.foscal.calendar

import android.content.ContentUris
import android.content.ContentValues
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.foscal.core.data.CalendarContractRepository
import app.foscal.core.data.CalendarPermissionState
import app.foscal.core.data.UserPreferencesRepository
import app.foscal.core.model.EventAccess
import app.foscal.core.model.EventAvailability
import app.foscal.core.model.EventInput
import app.foscal.core.model.EventStatus
import app.foscal.core.model.ExportDetails
import app.foscal.core.model.Frequency
import app.foscal.ui.common.moveEvent
import app.foscal.ui.editor.EventEditorViewModel
import app.foscal.ui.editor.RecurrenceScope
import app.foscal.ui.feedback.PendingDeletes
import app.foscal.ui.feedback.UserMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Edits of a repeating event against the phone's own Calendar Provider.
 *
 * What a write does to the other occurrences is decided by the provider, so a fake repository
 * cannot show it. Each test works on two calendars of its own and removes them again.
 */
@RunWith(AndroidJUnit4::class)
class SeriesEditTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val resolver = context.contentResolver
    private val repo = CalendarContractRepository(context, CalendarPermissionState(context))
    private val zone = ZoneId.systemDefault()
    private var local = 0L
    private var synced = 0L

    private fun cal(type: String): Long {
        val uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, type).build()
        val v = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, type)
            put(CalendarContract.Calendars.NAME, "$ACCOUNT-$type")
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "$ACCOUNT-$type")
            put(CalendarContract.Calendars.CALENDAR_COLOR, -0xff0100)
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, 700)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, ACCOUNT)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
        }
        return ContentUris.parseId(resolver.insert(uri, v)!!)
    }

    @Before fun up() { local = cal("LOCAL"); synced = cal(SYNCED_TYPE) }

    @After fun down() {
        for ((id, type) in listOf(local to "LOCAL", synced to SYNCED_TYPE)) {
            val uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
                .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT)
                .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, type).build()
            resolver.delete(uri, "_id=?", arrayOf(id.toString()))
        }
    }

    private fun at(s: String): Instant = LocalDateTime.parse(s).atZone(zone).toInstant()
    private fun ms(s: String): Long = at(s).toEpochMilli()

    private fun input(calendarId: Long, rule: String?, start: String = "2027-03-01T10:00", title: String = "S") =
        EventInput(
            calendarId = calendarId,
            title = title,
            location = null,
            description = null,
            start = at(start),
            end = at(start).plusSeconds(3600),
            allDay = false,
            timezone = zone.id,
            frequency = if (rule == null) Frequency.NONE else Frequency.DAILY,
            rrule = rule,
            reminderMinutes = emptyList(),
        )

    /** Every occurrence on [calendarId] as "title day hour", in order. */
    private suspend fun occurrences(calendarId: Long): List<String> =
        repo.getEvents(setOf(calendarId), at("2027-02-01T00:00"), at("2027-12-01T00:00"))
            .sortedBy { it.start }
            .map { it.title + it.start.atZone(zone).format(DateTimeFormatter.ofPattern(" MM-dd HH")) }

    /** Opens the occurrence at [start] in the editor, applies [change] and saves it at [scope]. */
    private suspend fun edit(
        id: Long,
        start: String,
        scope: RecurrenceScope,
        change: EventEditorViewModel.() -> Unit,
    ) = withContext(Dispatchers.Main) {
        val vm = editor(id, start)
        withTimeout(TIMEOUT) { vm.state.first { !it.loading } }
        vm.change()
        vm.save()
        if (vm.state.value.scopePrompt != null) vm.resolveScope(scope)
        assertTrue(withTimeout(TIMEOUT) { vm.state.first { !it.saving && it.scopePrompt == null } }.finished)
    }

    private fun editor(id: Long, start: String): EventEditorViewModel {
        val messages = UserMessages()
        return EventEditorViewModel(
            SavedStateHandle(mapOf("eventId" to id.toString(), "start" to ms(start).toString())),
            repo,
            UserPreferencesRepository(context),
            messages,
            PendingDeletes(repo, messages),
        )
    }

    private suspend fun move(id: Long, from: String, to: String, scope: RecurrenceScope): Boolean {
        val event = repo.getEventOccurrence(id, ms(from))!!
        return repo.moveEvent(event, ms(to), ms(to) + event.durationMillis, scope, zone)
    }

    private fun addReminder(id: Long, minutes: Int, method: Int) {
        resolver.insert(
            CalendarContract.Reminders.CONTENT_URI,
            ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, id)
                put(CalendarContract.Reminders.MINUTES, minutes)
                put(CalendarContract.Reminders.METHOD, method)
            },
        )
    }

    private fun reminders(id: Long): Set<Pair<Int, Int>> = resolver.query(
        CalendarContract.Reminders.CONTENT_URI,
        arrayOf(CalendarContract.Reminders.MINUTES, CalendarContract.Reminders.METHOD),
        "${CalendarContract.Reminders.EVENT_ID} = ?",
        arrayOf(id.toString()),
        null,
    )!!.use { c -> buildSet { while (c.moveToNext()) add(c.getInt(0) to c.getInt(1)) } }

    private suspend fun idOf(calendarId: Long, title: String): Long =
        repo.getEvents(setOf(calendarId), at("2027-02-01T00:00"), at("2027-12-01T00:00")).first { it.title == title }.id

    /** Five days at 10:00, the second one removed and the third moved to 15:00 as "X". */
    private suspend fun seriesWithExceptions(): Long {
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=5"))!!
        assertTrue(repo.deleteEventInstance(id, ms("2027-03-02T10:00")))
        assertTrue(repo.updateEventInstance(id, ms("2027-03-03T10:00"), input(local, null, "2027-03-03T15:00", "X")))
        assertEquals(listOf("S 03-01 10", "X 03-03 15", "S 03-04 10", "S 03-05 10"), occurrences(local))
        return id
    }

    @Test
    fun editingAllEventsFromALaterOccurrenceKeepsTheEarlierOnes() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=4"))!!
        edit(id, "2027-03-03T10:00", RecurrenceScope.ALL_EVENTS) { updateTitle("T") }
        assertEquals(listOf("T 03-01 10", "T 03-02 10", "T 03-03 10", "T 03-04 10"), occurrences(local))
    }

    @Test
    fun movingAWeeklySeriesToAnotherDayMovesEveryOccurrence() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=WEEKLY;BYDAY=MO;COUNT=3"))!!
        assertTrue(move(id, "2027-03-08T10:00", "2027-03-09T10:00", RecurrenceScope.ALL_EVENTS))
        assertEquals(listOf("S 03-02 10", "S 03-09 10", "S 03-16 10"), occurrences(local))
    }

    @Test
    fun movingThisAndFollowingToAnotherDayMovesTheRestOfTheSeries() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=WEEKLY;BYDAY=MO;COUNT=4"))!!
        assertTrue(move(id, "2027-03-08T10:00", "2027-03-09T10:00", RecurrenceScope.THIS_AND_FOLLOWING))
        assertEquals(listOf("S 03-01 10", "S 03-09 10", "S 03-16 10", "S 03-23 10"), occurrences(local))
    }

    @Test
    fun aRuleThatCannotMoveToAnotherDayIsRefusedUnchanged() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=MONTHLY;BYMONTHDAY=1,15;COUNT=3"))!!
        val before = occurrences(local)
        assertFalse(move(id, "2027-03-15T10:00", "2027-03-16T10:00", RecurrenceScope.ALL_EVENTS))
        assertEquals(before, occurrences(local))
    }

    @Test
    fun shiftingASeriesTakesItsRemovedAndEditedOccurrencesAlong() = runBlocking {
        val id = seriesWithExceptions()
        assertTrue(move(id, "2027-03-04T10:00", "2027-03-04T12:00", RecurrenceScope.ALL_EVENTS))
        assertEquals(listOf("S 03-01 12", "X 03-03 15", "S 03-04 12", "S 03-05 12"), occurrences(local))
    }

    @Test
    fun anOccurrenceRenamedInPlaceShiftsWithItsSeries() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=3"))!!
        repo.updateEventInstance(id, ms("2027-03-02T10:00"), input(local, null, "2027-03-02T10:00", "X"))
        assertTrue(move(id, "2027-03-01T10:00", "2027-03-01T12:00", RecurrenceScope.ALL_EVENTS))
        assertEquals(listOf("S 03-01 12", "X 03-02 12", "S 03-03 12"), occurrences(local))
    }

    @Test
    fun splittingASeriesKeepsRemovedOccurrencesRemoved() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=5"))!!
        repo.deleteEventInstance(id, ms("2027-03-04T10:00"))
        assertTrue(move(id, "2027-03-03T10:00", "2027-03-03T12:00", RecurrenceScope.THIS_AND_FOLLOWING))
        assertEquals(listOf("S 03-01 10", "S 03-02 10", "S 03-03 12", "S 03-05 12"), occurrences(local))
    }

    @Test
    fun endingTheRepeatLeavesOnlyTheOccurrenceBeingEdited() = runBlocking {
        val id = seriesWithExceptions()
        edit(id, "2027-03-04T10:00", RecurrenceScope.ALL_EVENTS) { updateFrequency(Frequency.NONE) }
        assertEquals(listOf("S 03-04 10"), occurrences(local))
    }

    @Test
    fun deletingAnEditedOccurrenceDoesNotBringTheOriginalBack() = runBlocking {
        seriesWithExceptions()
        assertTrue(repo.deleteEvent(idOf(local, "X")))
        assertEquals(listOf("S 03-01 10", "S 03-04 10", "S 03-05 10"), occurrences(local))
    }

    @Test
    fun deletingTheSeriesRemovesItsEditedOccurrences() = runBlocking {
        val id = seriesWithExceptions()
        assertTrue(repo.deleteEvent(id))
        assertEquals(emptyList<String>(), occurrences(local))
    }

    @Test
    fun aSeriesThatHasNotSyncedYetSurvivesSingleChanges() = runBlocking {
        val id = repo.createEvent(input(synced, "FREQ=DAILY;COUNT=4"))!!
        assertTrue(repo.deleteEventInstance(id, ms("2027-03-02T10:00")))
        assertTrue(repo.updateEventInstance(id, ms("2027-03-03T10:00"), input(synced, null, "2027-03-03T15:00", "X")))
        assertEquals(listOf("S 03-01 10", "X 03-03 15", "S 03-04 10"), occurrences(synced))
    }

    @Test
    fun aLocalSeriesFromAnotherAppSurvivesSingleChanges() = runBlocking {
        // Written past the repository, so it has no sync id, as another calendar app leaves it.
        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, local)
            put(Events.TITLE, "S")
            put(Events.DTSTART, ms("2027-03-01T10:00"))
            put(Events.DURATION, "PT1H")
            put(Events.RRULE, "FREQ=DAILY;COUNT=3")
            put(Events.EVENT_TIMEZONE, zone.id)
        }
        val id = ContentUris.parseId(resolver.insert(Events.CONTENT_URI, values)!!)
        assertTrue(repo.deleteEventInstance(id, ms("2027-03-02T10:00")))
        assertEquals(listOf("S 03-01 10", "S 03-03 10"), occurrences(local))
    }

    @Test
    fun anEditKeepsHowEachReminderIsDelivered() = runBlocking {
        val email = CalendarContract.Reminders.METHOD_EMAIL
        val alert = CalendarContract.Reminders.METHOD_ALERT
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=4"))!!
        addReminder(id, 30, email)

        edit(id, "2027-03-01T10:00", RecurrenceScope.ALL_EVENTS) { toggleReminder(5) }
        assertEquals(setOf(30 to email, 5 to alert), reminders(id))

        edit(id, "2027-03-02T10:00", RecurrenceScope.SINGLE) { updateTitle("X") }
        assertEquals(setOf(30 to email, 5 to alert), reminders(idOf(local, "X")))

        edit(id, "2027-03-03T10:00", RecurrenceScope.THIS_AND_FOLLOWING) { updateTitle("T") }
        assertEquals(setOf(30 to email, 5 to alert), reminders(idOf(local, "T")))

        edit(id, "2027-03-01T10:00", RecurrenceScope.ALL_EVENTS) { toggleReminder(30) }
        assertEquals(setOf(5 to alert), reminders(id))
    }

    @Test
    fun aSplitKeepsVisibilityAndAvailability() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=4"))!!
        val values = ContentValues().apply {
            put(Events.AVAILABILITY, Events.AVAILABILITY_FREE)
            put(Events.ACCESS_LEVEL, Events.ACCESS_PRIVATE)
        }
        resolver.update(ContentUris.withAppendedId(Events.CONTENT_URI, id), values, null, null)
        edit(id, "2027-03-03T10:00", RecurrenceScope.THIS_AND_FOLLOWING) { updateTitle("T") }
        resolver.query(
            ContentUris.withAppendedId(Events.CONTENT_URI, idOf(local, "T")),
            arrayOf(Events.AVAILABILITY, Events.ACCESS_LEVEL),
            null,
            null,
            null,
        )!!.use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(Events.AVAILABILITY_FREE, c.getInt(0))
            assertEquals(Events.ACCESS_PRIVATE, c.getInt(1))
        }
    }

    @Test
    fun changingTheCalendarMovesTheWholeSeriesUnderANewRow() = runBlocking {
        val id = seriesWithExceptions()
        val before = occurrences(local)
        edit(id, "2027-03-04T10:00", RecurrenceScope.ALL_EVENTS) { selectCalendar(synced) }
        assertEquals(emptyList<String>(), occurrences(local))
        assertEquals(before, occurrences(synced))
        // The old calendar's sync id must not reach the new one, whose server never issued it.
        resolver.query(Events.CONTENT_URI, arrayOf(Events._SYNC_ID), "${Events.CALENDAR_ID} = ?", arrayOf("$synced"), null)!!
            .use { c -> while (c.moveToNext()) assertTrue(c.isNull(0)) }
    }

    @Test
    fun changingTheCalendarOfOneOccurrenceMovesOnlyThatOne() = runBlocking {
        val id = repo.createEvent(input(local, "FREQ=DAILY;COUNT=3"))!!
        edit(id, "2027-03-02T10:00", RecurrenceScope.SINGLE) { selectCalendar(synced) }
        assertEquals(listOf("S 03-01 10", "S 03-03 10"), occurrences(local))
        assertEquals(listOf("S 03-02 10"), occurrences(synced))
    }

    @Test
    fun turningASeriesIntoAllDayKeepsItsDays() = runBlocking {
        val id = seriesWithExceptions()
        edit(id, "2027-03-04T10:00", RecurrenceScope.ALL_EVENTS) { updateAllDay(true) }
        val days = repo.getEvents(setOf(local), at("2027-02-01T00:00"), at("2027-12-01T00:00"))
            .map { it.title to it.startLocalDate(zone).dayOfMonth }
            .sortedBy { it.second }
        assertEquals(listOf("S" to 1, "X" to 3, "S" to 4, "S" to 5), days)
    }

    @Test
    fun anEventWithoutATitleIsListedAndStaysWithoutOne() = runBlocking {
        val id = repo.createEvent(input(local, null, title = ""))!!
        assertEquals(listOf(" 03-01 10"), occurrences(local))
        assertTrue(move(id, "2027-03-01T10:00", "2027-03-01T12:00", RecurrenceScope.ALL_EVENTS))
        assertEquals(listOf(" 03-01 12"), occurrences(local))
    }

    @Test
    fun exportReadsVisibilityStatusColourAndExtraDates() = runBlocking {
        val id = repo.createEvent(
            input(local, "FREQ=DAILY;COUNT=2").copy(
                access = EventAccess.PRIVATE,
                availability = EventAvailability.FREE,
                status = EventStatus.TENTATIVE,
                color = COLOR,
            ),
        )!!
        resolver.update(
            ContentUris.withAppendedId(Events.CONTENT_URI, id),
            ContentValues().apply { put(Events.RDATE, "20270310T090000Z") },
            null,
            null,
        )
        val plain = repo.createEvent(input(local, null, title = "Plain"))!!

        val exports = repo.getEventsForExport(setOf(local))!!.associateBy { it.event.id }
        val details = ExportDetails(EventAccess.PRIVATE, EventAvailability.FREE, EventStatus.TENTATIVE, COLOR)
        assertEquals(details, exports.getValue(id).details)
        assertEquals(
            listOf(Instant.parse("2027-03-10T09:00:00Z").toEpochMilli()),
            exports.getValue(id).extraOccurrences,
        )
        assertEquals(ExportDetails(), exports.getValue(plain).details)
    }

    @Test
    fun anEventThatIsGoneDoesNotOpenAsANewOne() = runBlocking {
        withContext(Dispatchers.Main) {
            val state = withTimeout(TIMEOUT) { editor(99_999_999L, "2027-03-01T10:00").state.first { !it.loading } }
            assertTrue(state.finished)
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val COLOR = 0xFFD81B60.toInt()
        const val ACCOUNT = "foscal-test"
        const val SYNCED_TYPE = "app.foscal.test"
    }
}
