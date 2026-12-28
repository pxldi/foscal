package app.foscal.ui.quickadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.foscal.R
import app.foscal.core.data.CalendarRepository
import app.foscal.core.data.Preferences
import app.foscal.core.model.Calendar
import app.foscal.core.model.CalendarReminderDefaults
import app.foscal.core.model.EventInput
import app.foscal.core.model.Frequency
import app.foscal.core.model.QuickAddParser
import app.foscal.core.model.QuickAddResult
import app.foscal.ui.feedback.UserMessages
import app.foscal.ui.util.uiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

data class QuickAddUiState(
    val loading: Boolean = true,
    val query: String = "",
    val calendars: List<Calendar> = emptyList(),
    val selectedCalendarId: Long? = null,
    val saving: Boolean = false,
    val finished: Boolean = false,
) {
    val canSave: Boolean get() = !loading && !saving && selectedCalendarId != null
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val repository: CalendarRepository,
    private val prefs: Preferences,
    private val messages: UserMessages,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    private val _state = MutableStateFlow(QuickAddUiState())
    val state: StateFlow<QuickAddUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val visible = repository.getCalendars()
                .filter { it.isShown && it.isWritable }
            val preferred = prefs.defaultCalendarId.first()
            _state.value = QuickAddUiState(
                loading = false,
                calendars = visible,
                selectedCalendarId = (visible.firstOrNull { it.id == preferred } ?: visible.firstOrNull())?.id,
            )
        }
    }

    fun updateQuery(value: String) = mutate { it.copy(query = value) }

    fun selectCalendar(id: Long) = mutate { it.copy(selectedCalendarId = id) }

    /**
     * [use24Hour] and [locale] must be the values the preview was parsed with, so the event matches
     * it.
     */
    fun save(use24Hour: Boolean, locale: Locale) {
        val current = _state.value
        if (!current.canSave) return
        mutate { it.copy(saving = true) }
        viewModelScope.launch {
            val parsed = QuickAddParser.parse(current.query, use24Hour = use24Hour, locale = locale)
            val start = resolveStart(parsed)
            val end = resolveEnd(parsed, start, prefs.defaultEventMinutes.first())
            val created = repository.createEvent(
                EventInput(
                    calendarId = current.selectedCalendarId!!,
                    title = parsed.title,
                    location = null,
                    description = null,
                    start = start,
                    end = end,
                    allDay = parsed.allDay,
                    // "UTC", not ZoneOffset.UTC.id, which is "Z"; see Ics.UTC.
                    timezone = if (parsed.allDay) "UTC" else zone.id,
                    frequency = Frequency.NONE,
                    rrule = null,
                    reminderMinutes = listOfNotNull(
                        CalendarReminderDefaults.resolve(
                            calendarId = current.selectedCalendarId,
                            perCalendar = prefs.calendarReminderDefaults.first(),
                            global = prefs.defaultReminderMinutes.first(),
                        ),
                    ),
                ),
            ) != null
            // Kept open with the text still in the field, so the user can retry or pick another
            // calendar instead of retyping it.
            mutate { it.copy(saving = false, finished = created) }
            if (!created) messages.post(uiText(R.string.message_add_failed))
        }
    }

    private fun resolveStart(parsed: QuickAddResult): Instant {
        val start = parsed.startsAt()
        return if (parsed.allDay) {
            start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant()
        } else {
            start.atZone(zone).toInstant()
        }
    }

    private fun resolveEnd(parsed: QuickAddResult, start: Instant, defaultMinutes: Int): Instant {
        val lastDay = parsed.endDate ?: parsed.date ?: LocalDate.now()
        // All-day ends are exclusive: midnight after the last day.
        if (parsed.allDay) return lastDay.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()
        val startTime = start.atZone(zone)
        val endTime = parsed.endTime
            ?: return start.plusSeconds(defaultMinutes * 60L)
        val end = lastDay.atTime(endTime).atZone(zone)
        // "von 22 bis 1 Uhr" runs past midnight.
        return (if (end.isAfter(startTime)) end else end.plusDays(1)).toInstant()
    }

    private fun mutate(transform: (QuickAddUiState) -> QuickAddUiState) = _state.update(transform)
}

/**
 * When a parsed phrase starts, filling in what it left out: today, at the next whole hour. That
 * hour is tomorrow's midnight after 23:00, and keeping only its clock time put the event at the
 * start of the day that was ending.
 */
internal fun QuickAddResult.startsAt(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
    val nextHour = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
    val day = date ?: if (time == null && !allDay) nextHour.toLocalDate() else now.toLocalDate()
    return day.atTime(time ?: nextHour.toLocalTime())
}
