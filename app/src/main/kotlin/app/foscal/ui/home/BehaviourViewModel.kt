package app.foscal.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.foscal.core.data.Preferences
import app.foscal.core.model.DayTapAction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

data class BehaviourState(
    /** Empty means "whatever was open last". */
    val startView: String = "",
    val lastUsedView: String = "",
    val firstDayOfWeek: DayOfWeek = Preferences.DEFAULT_FIRST_DAY,
    val defaultEventMinutes: Int = Preferences.DEFAULT_EVENT_MINUTES,
    val showWeekNumbers: Boolean = false,
    val dayTapAction: DayTapAction = DayTapAction.Default,
    /** Events shorter than this are left out of the month grid. 0 shows everything. */
    val monthMinimumMinutes: Int = 0,
    /** Null means new events land on the first visible calendar. */
    val defaultCalendarId: Long? = null,
    /** False until the stored settings have been read. The values above are defaults until then. */
    val loaded: Boolean = false,
) {
    /**
     * The view to actually open on, or null while the settings are still being read. Answering with
     * the default that early opened Month on every start and then stored it as the last used view.
     *
     * Falls through pinned view, then last used, then Month. Names that no longer match a view —
     * from an older install, or a view we renamed — fall through the same way rather than failing,
     * so the worst outcome of a stale preference is landing on the default screen.
     */
    val resolvedStartView: CalendarView?
        get() = if (loaded) named(startView) ?: named(lastUsedView) ?: CalendarView.Month else null

    private fun named(name: String): CalendarView? =
        CalendarView.entries.firstOrNull { it.name == name }
}

/** The preferences that decide how the calendar behaves, as opposed to how it looks. */
@HiltViewModel
class BehaviourViewModel @Inject constructor(
    private val prefs: Preferences,
) : ViewModel() {

    val state: StateFlow<BehaviourState> = combine(
        combine(
            prefs.startView,
            prefs.lastUsedView,
            prefs.defaultCalendarId,
        ) { start, last, calendar -> Triple(start, last, calendar) },
        prefs.firstDayOfWeek,
        prefs.defaultEventMinutes,
        prefs.showWeekNumbers,
        // Paired because the outer combine is already at its five-argument overload.
        combine(prefs.dayTapAction, prefs.monthMinimumMinutes, ::Pair),
    ) { views, firstDay, minutes, weekNumbers, tapAndMonth ->
        val (tap, monthMinimum) = tapAndMonth
        BehaviourState(
            startView = views.first,
            lastUsedView = views.second,
            defaultCalendarId = views.third,
            firstDayOfWeek = firstDay,
            defaultEventMinutes = minutes,
            showWeekNumbers = weekNumbers,
            dayTapAction = tap,
            monthMinimumMinutes = monthMinimum,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BehaviourState())

    /**
     * Records the view on screen so "Last used" has something to resolve to.
     *
     * Written on every switch rather than on the way out: a calendar app is usually killed in the
     * background rather than closed, so there is no reliable later moment to save it.
     */
    fun rememberView(name: String) {
        if (name == state.value.lastUsedView) return
        viewModelScope.launch { prefs.setLastUsedView(name) }
    }

    fun setStartView(name: String) {
        viewModelScope.launch { prefs.setStartView(name) }
    }

    fun setFirstDayOfWeek(day: DayOfWeek) {
        viewModelScope.launch { prefs.setFirstDayOfWeek(day) }
    }

    fun setDefaultEventMinutes(minutes: Int) {
        viewModelScope.launch { prefs.setDefaultEventMinutes(minutes) }
    }

    fun setShowWeekNumbers(enabled: Boolean) {
        viewModelScope.launch { prefs.setShowWeekNumbers(enabled) }
    }

    fun setMonthMinimumMinutes(minutes: Int) {
        viewModelScope.launch { prefs.setMonthMinimumMinutes(minutes) }
    }

    fun setDayTapAction(action: DayTapAction) {
        viewModelScope.launch { prefs.setDayTapAction(action) }
    }

    fun setDefaultCalendarId(id: Long?) {
        viewModelScope.launch { prefs.setDefaultCalendarId(id) }
    }
}
