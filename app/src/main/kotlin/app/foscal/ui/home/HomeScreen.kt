package app.foscal.ui.home

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.R
import app.foscal.core.model.DayTapAction
import app.foscal.ui.agenda.AgendaItem
import app.foscal.ui.agenda.AgendaRoute
import app.foscal.ui.agenda.AgendaViewModel
import app.foscal.ui.calendars.CalendarsViewModel
import app.foscal.ui.calendars.ImportIcsDialog
import app.foscal.ui.feedback.FeedbackSnackbarHost
import app.foscal.ui.month.MonthRoute
import app.foscal.ui.month.MonthViewModel
import app.foscal.ui.util.rememberSystemZone
import app.foscal.ui.week.TimelineRoute
import app.foscal.ui.week.WeekViewModel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

/**
 * The one screen this app really has, plus the controls that change what it shows.
 *
 * There is no bottom *navigation* bar because there is nowhere to navigate to: Day, 3 Days, Week,
 * Month and Agenda are five lenses on the same events, not five destinations. What sits at the
 * bottom instead is a bottom *app* bar — the switcher, Today, Search and one `+` — because those
 * are the controls used constantly, and the bottom of the screen is the only part of a phone that
 * is comfortably reachable. Views and calendars live in a sheet behind the switcher, which is the
 * only way to keep them one tap away without spending permanent chrome on them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoute(
    onOpenEditor: (calendarId: Long?, startMillis: Long?, endMillis: Long?) -> Unit,
    onOpenEventDetail: (eventId: Long, instanceStartMillis: Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    /** A day another app asked to see; null when nobody has asked. */
    focusDate: LocalDate? = null,
    onFocusDateConsumed: () -> Unit = {},
    /** An `.ics` file another app handed over; null when there is none. */
    importIcsUri: String? = null,
    onImportIcsFinished: () -> Unit = {},
) {
    // Null until the stored preference has been read. Rendering Month first and then snapping to
    // the real start view would flash the wrong screen on every cold start.
    var view by rememberSaveable { mutableStateOf<CalendarView?>(null) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    // Hoisted so the bottom bar can drive them: the Today button belongs to the bar now, but the
    // state it moves lives in whichever view is on screen.
    val zone = rememberSystemZone()
    val monthViewModel: MonthViewModel = hiltViewModel(key = "month-${zone.id}")
    val timelineViewModel: WeekViewModel = hiltViewModel(key = "timeline-${zone.id}")
    val agendaViewModel: AgendaViewModel = hiltViewModel(key = "agenda-${zone.id}")
    val calendarsViewModel: CalendarsViewModel = hiltViewModel()
    val settings: BehaviourViewModel = hiltViewModel()
    val prefs by settings.state.collectAsStateWithLifecycle()

    LaunchedEffect(prefs.resolvedStartView) {
        if (view == null) view = prefs.resolvedStartView
    }
    val current = view ?: return
    LaunchedEffect(current) { settings.rememberView(current.name) }

    val monthState by monthViewModel.state.collectAsStateWithLifecycle()
    val timelineState by timelineViewModel.state.collectAsStateWithLifecycle()
    val agendaState by agendaViewModel.state.collectAsStateWithLifecycle()
    val calendarsState by calendarsViewModel.state.collectAsStateWithLifecycle()

    val agendaListState = rememberLazyListState()
    var agendaHeaderHeight by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    // Another app asked to see a day. All three views move, not just the one on screen: switching
    // views hands the focused day across, so leaving the other two behind would quietly undo the
    // jump the moment the user changed view.
    LaunchedEffect(focusDate, current) {
        val date = focusDate ?: return@LaunchedEffect
        monthViewModel.goToDate(date)
        timelineViewModel.showFrom(date, timelineState.spanDays)
        val index = agendaState.indexOnOrAfter(date)
        if (index >= 0) agendaListState.scrollToItem(index, -agendaHeaderHeight)
        onFocusDateConsumed()
    }

    // Whichever day the current view is built around. Handing it to the next view is what stops a
    // switch from silently teleporting you back to today.
    val focusedDate = when (current) {
        CalendarView.Month -> monthState.selectedDate ?: monthState.today
        CalendarView.Agenda -> agendaState.today
        else -> {
            val visible = timelineState.days.map { it.date }
            // The middle of the range, not its first day. A week can begin in the month before the
            // one it mostly covers — Aug 31 to Sep 6 is six days of September — and handing the
            // first day to the month view would drop you back into August, undoing the very
            // navigation that got you there. Today still wins when it is on screen, since that is
            // unambiguously the day being looked at.
            visible.firstOrNull { it == timelineState.today }
                ?: visible.getOrNull(visible.size / 2)
                ?: timelineState.anchor
        }
    }

    // Today is offered only when it would change something.
    val agendaShowsToday by remember {
        derivedStateOf {
            agendaListState.layoutInfo.visibleItemsInfo.any { item ->
                item.offset + item.size > agendaHeaderHeight && item.index == agendaState.todayIndex
            }
        }
    }
    val awayFromToday = when (current) {
        CalendarView.Month ->
            monthState.visibleMonth != YearMonth.from(monthState.today) ||
                (monthState.selectedDate ?: monthState.today) != monthState.today
        CalendarView.Agenda -> agendaState.todayIndex >= 0 && !agendaShowsToday
        else -> timelineState.days.none { it.date == timelineState.today }
    }

    if (importIcsUri != null) {
        ImportIcsDialog(
            calendars = calendarsState.items.map { it.calendar },
            transfer = calendarsState.transfer,
            onImport = { calendarId ->
                calendarsViewModel.importFrom(Uri.parse(importIcsUri), calendarId)
            },
            onDismiss = {
                // The message belongs to the dialog that is going away; leaving it set would make
                // it reappear on the Settings transfer page the next time that is opened.
                calendarsViewModel.dismissTransferMessage()
                onImportIcsFinished()
            },
        )
    }

    if (sheetOpen) {
        ViewSheet(
            current = current,
            calendars = calendarsState.items,
            onSelect = { target ->
                val span = target.timelineDays
                when {
                    target == CalendarView.Month -> monthViewModel.goToDate(focusedDate)
                    span != null -> timelineViewModel.showFrom(focusedDate, span)
                    else -> Unit // The agenda is one continuous list; it has nowhere to jump to.
                }
                view = target
                sheetOpen = false
            },
            onToggleCalendar = calendarsViewModel::toggleHidden,
            onOpenSettings = {
                sheetOpen = false
                onOpenSettings()
            },
            onDismiss = { sheetOpen = false },
        )
    }

    val onEventClick: (Long, Long) -> Unit = { id, instanceStart ->
        onOpenEventDetail(id, instanceStart)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { FeedbackSnackbarHost() },
        bottomBar = {
            BottomAppBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                actions = {
                    ViewSwitcher(view = current, onClick = { sheetOpen = true })
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Outlined.Search, stringResource(R.string.home_search))
                    }
                    if (awayFromToday) {
                        TextButton(
                            onClick = {
                                when (current) {
                                    CalendarView.Month -> monthViewModel.goToMonth(YearMonth.now())
                                    // The agenda has no page to jump to, so Today means moving the
                                    // list to it. Snapped, not animated: `animateScrollToItem` cannot
                                    // know how tall the rows between here and there are, so over a
                                    // long distance it travels a guessed amount, discovers where the
                                    // target actually is, and animates again — two visible movements
                                    // for one tap. Every other view's Today lands in one step; this
                                    // one now does too.
                                    CalendarView.Agenda -> scope.launch {
                                        val index = agendaState.todayIndex
                                        if (index >= 0) {
                                            agendaListState.scrollToItem(index, -agendaHeaderHeight)
                                        }
                                    }
                                    else -> timelineViewModel.goToToday()
                                }
                            },
                        ) { Text(stringResource(R.string.view_today), maxLines = 1, softWrap = false) }
                    }
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = {
                            // The `+` adds to the day being looked at. In Month that is the
                            // selected day; in the timeline views it is the day the page is built
                            // around, and in Agenda the first day on screen. Elsewhere it used to
                            // add to today, however far the user had paged. Today itself keeps the
                            // default start, the next whole hour.
                            val date = when (current) {
                                CalendarView.Month -> monthState.selectedDate
                                // The first one below the pinned header: the list scrolls on
                                // underneath it, so its own first item is a day nobody can see.
                                CalendarView.Agenda -> agendaState.items
                                    .drop(
                                        agendaListState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.offset + it.size > agendaHeaderHeight }
                                            ?.index ?: agendaListState.firstVisibleItemIndex,
                                    )
                                    .firstNotNullOfOrNull { (it as? AgendaItem.Day)?.day?.date }
                                    ?.takeIf { it != agendaState.today }
                                else -> focusedDate.takeIf { it != timelineState.today }
                            }
                            if (date == null) {
                                onOpenEditor(null, null, null)
                            } else {
                                val start = date.atStartOfDay(zone).plusHours(9)
                                onOpenEditor(
                                    null,
                                    start.toInstant().toEpochMilli(),
                                    start.plusMinutes(prefs.defaultEventMinutes.toLong())
                                        .toInstant().toEpochMilli(),
                                )
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.view_new_event),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // In landscape the camera cutout and the navigation bar sit at the sides.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    fadeIn(tween(app.foscal.core.ui.theme.Motion.DurationShort)) togetherWith
                        fadeOut(tween(app.foscal.core.ui.theme.Motion.DurationShort))
                },
                label = "calendarView",
            ) { current ->
                when (current) {
                    CalendarView.Month -> MonthRoute(
                        onEventClick = onEventClick,
                        onChooseCalendars = { sheetOpen = true },
                        viewModel = monthViewModel,
                    )
                    CalendarView.Agenda -> AgendaRoute(
                        onEventClick = onEventClick,
                        listState = agendaListState,
                        headerHeightPx = agendaHeaderHeight,
                        onHeaderHeight = { agendaHeaderHeight = it },
                        onChooseCalendars = { sheetOpen = true },
                        viewModel = agendaViewModel,
                    )
                    else -> TimelineRoute(
                        span = current.timelineDays ?: 7,
                        onEventClick = onEventClick,
                        onNewEvent = { start, end -> onOpenEditor(null, start, end) },
                        // Tapping a day header in Week or 3 Days zooms into that day, which is the
                        // one thing a column header can usefully mean.
                        onOpenDay = { date ->
                            when (prefs.dayTapAction) {
                                DayTapAction.OPEN_DAY -> {
                                    timelineViewModel.showFrom(date, 1)
                                    view = CalendarView.Day
                                }
                                DayTapAction.NEW_EVENT -> {
                                    val start = date.atStartOfDay(zone)
                                        .plusHours(9)
                                    onOpenEditor(
                                        null,
                                        start.toInstant().toEpochMilli(),
                                        start.plusMinutes(prefs.defaultEventMinutes.toLong())
                                            .toInstant().toEpochMilli(),
                                    )
                                }
                            }
                        },
                        onChooseCalendars = { sheetOpen = true },
                        viewModel = timelineViewModel,
                    )
                }
            }
        }
    }
}

/** Opens the sheet, and names the view that is on screen. */
@Composable
private fun ViewSwitcher(view: CalendarView, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        ViewGlyph(
            view = view,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(view.labelRes), maxLines = 1)
    }
}
