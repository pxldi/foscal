package app.foscal.ui.month

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.R
import app.foscal.core.model.Event
import app.foscal.core.ui.theme.Motion
import app.foscal.core.ui.theme.onTodayDiscColor
import app.foscal.core.ui.theme.todayDiscColor
import app.foscal.ui.common.ColorMark
import app.foscal.ui.common.widestLabel
import app.foscal.ui.common.NoCalendarsShown
import app.foscal.ui.common.pageOnSwipe
import app.foscal.ui.util.displayTitle
import app.foscal.ui.util.Dates
import app.foscal.ui.util.LocalUse24HourClock
import app.foscal.ui.util.currentLocale
import app.foscal.ui.util.rememberSkeletonFormatter
import app.foscal.ui.util.timeFormatter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MonthRoute(
    onEventClick: (eventId: Long, instanceStartMillis: Long) -> Unit,
    onChooseCalendars: () -> Unit,
    viewModel: MonthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selectedDate = state.selectedDate ?: state.today
    val selectedEvents = state.eventsByDay[selectedDate].orEmpty()
    var showMonthPicker by remember { mutableStateOf(false) }

    if (showMonthPicker) {
        MonthJumpDialog(
            initialMonth = state.visibleMonth,
            onDismiss = { showMonthPicker = false },
            onSelect = { month ->
                showMonthPicker = false
                viewModel.goToMonth(month)
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    MonthTitle(
                        month = state.visibleMonth,
                        onClick = { showMonthPicker = true },
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val grid: @Composable (Modifier) -> Unit = { modifier ->
                MonthGrid(
                    state = state,
                    onPrevious = viewModel::previousMonth,
                    onNext = viewModel::nextMonth,
                    onDayClick = viewModel::selectDate,
                    modifier = modifier,
                )
            }
            val preview: @Composable (Modifier) -> Unit = { modifier ->
                DayPreviewPanel(
                    date = selectedDate,
                    events = selectedEvents,
                    loaded = state.loaded,
                    onEventClick = onEventClick,
                    modifier = modifier,
                )
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                // Half of a landscape phone's height is less than the week rows need.
                if (maxWidth > maxHeight) {
                    Row {
                        grid(Modifier.weight(1f))
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        preview(Modifier.weight(1f))
                    }
                } else {
                    Column {
                        grid(Modifier.weight(1f))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        preview(Modifier.weight(1f))
                    }
                }
            }
            if (!state.hasVisibleCalendars) {
                NoCalendarsShown(onChooseCalendars)
            }
        }
    }
}

@Composable
private fun MonthGrid(
    state: MonthUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        WeekHeader(firstDayOfWeek = state.firstDayOfWeek, showWeekNumbers = state.showWeekNumbers)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pageOnSwipe(
                    onPrevious = onPrevious,
                    onNext = onNext,
                ),
        ) {
            AnimatedContent(
                targetState = state.visibleMonth,
                transitionSpec = {
                    val direction = if (targetState > initialState) {
                        AnimatedContentTransitionScope.SlideDirection.Start
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.End
                    }
                    // Slide only. The fade that used to ride along dimmed both grids at once,
                    // so for the length of the transition neither month was readable. The
                    // movement already says which way the calendar went.
                    //
                    // Medium rather than short: this one travels the full width of the screen,
                    // and at 90ms that distance reads as a jump cut — the grid is simply
                    // different, with no sense of which way it went. A tab fade can be that
                    // quick because it is not moving anywhere.
                    slideIntoContainer(direction, tween(Motion.DurationMedium)) togetherWith
                        slideOutOfContainer(direction, tween(Motion.DurationMedium))
                },
                label = "monthGrid",
                modifier = Modifier.fillMaxSize(),
            ) { visibleMonth ->
                val rows = remember(visibleMonth, state.firstDayOfWeek) {
                    visibleMonthCells(visibleMonth, state.firstDayOfWeek).chunked(7)
                }
                val rowHeight = maxOf(maxHeight / rows.size, dayDiscSize() + 11.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    rows.forEach { week ->
                        MonthWeekRow(
                            weekStart = week.first(),
                            focusedMonth = visibleMonth,
                            today = state.today,
                            selectedDate = state.selectedDate,
                            eventsByDay = state.eventsByDay,
                            rowHeight = rowHeight,
                            showWeekNumber = state.showWeekNumbers,
                            onDayClick = onDayClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthTitle(month: YearMonth, onClick: () -> Unit) {
    val monthName = month.month.getDisplayName(TextStyle.FULL, currentLocale())
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleText(
            text = monthName,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.size(8.dp))
        TitleText(
            text = month.year.toString(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Normal,
        )
    }
}

@Composable
private fun MonthJumpDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit,
) {
    var year by remember(initialMonth) { mutableStateOf(initialMonth.year) }
    val monthRows = remember { java.time.Month.entries.chunked(3) }
    val locale = currentLocale()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { year-- }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        stringResource(R.string.month_previous_year),
                    )
                }
                Text(
                    year.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = { year++ }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        stringResource(R.string.month_next_year),
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                monthRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { month ->
                            val selected = year == initialMonth.year && month == initialMonth.month
                            Surface(
                                onClick = { onSelect(YearMonth.of(year, month)) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        month.getDisplayName(TextStyle.SHORT, locale),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(YearMonth.of(year, initialMonth.month)) }) {
                Text(stringResource(R.string.month_jump_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun TitleText(text: String, color: Color, fontWeight: FontWeight) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun DayPreviewPanel(
    date: LocalDate,
    events: List<Event>,
    loaded: Boolean,
    onEventClick: (eventId: Long, instanceStartMillis: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, top = 10.dp, end = 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 56.dp, bottom = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = date.format(rememberSkeletonFormatter("EEEMMMd")),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        // Nothing yet while the first read runs: "No events" is not known then.
                        if (loaded) {
                            Text(
                                text = if (events.isEmpty()) {
                                    stringResource(R.string.month_no_events)
                                } else {
                                    pluralStringResource(
                                        R.plurals.month_event_count,
                                        events.size,
                                        events.size,
                                    )
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (!loaded) return@Column
                if (events.isEmpty()) {
                    Text(
                        stringResource(R.string.month_empty_day_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                } else {
                    val timeWidth = previewTimeWidth(events)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(
                            events.sortedBy { it.start },
                            key = { it.id to it.start.toEpochMilli() },
                        ) { event ->
                            MonthPreviewEventRow(
                                event = event,
                                timeWidth = timeWidth,
                                onClick = { onEventClick(event.id, event.start.toEpochMilli()) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The widest time label of [events], so the titles line up and no label is cut off. */
@Composable
private fun previewTimeWidth(events: List<Event>): Dp {
    val is24Hour = LocalUse24HourClock.current
    val locale = currentLocale()
    val allDay = stringResource(R.string.view_all_day)
    val labels = events.map { previewTimeLabel(it, is24Hour, locale, allDay) }
    return widestLabel(labels, MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MonthPreviewEventRow(event: Event, timeWidth: Dp, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = previewTimeLabel(
                event,
                LocalUse24HourClock.current,
                currentLocale(),
                stringResource(R.string.view_all_day),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(timeWidth),
        )
        ColorMark(event.color)
        Text(
            text = event.displayTitle(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun previewTimeLabel(
    event: Event,
    is24Hour: Boolean,
    locale: Locale,
    allDayLabel: String,
): String =
    if (event.allDay) {
        allDayLabel
    } else {
        event.start.atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(timeFormatter(is24Hour, locale))
    }

@Composable
private fun WeekHeader(firstDayOfWeek: DayOfWeek, showWeekNumbers: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        // Matches the gutter the rows draw their week numbers in, so the columns line up.
        if (showWeekNumbers) Spacer(Modifier.width(WeekNumberGutter))
        val locale = currentLocale()
        val labels = remember(locale, firstDayOfWeek) {
            Dates.weekStartLabels(locale, firstDayOfWeek)
        }
        labels.forEachIndexed { index, label ->
            // By the day, not the column: with a Sunday start the last two columns are Friday and
            // Saturday, and they were coloured as the weekend.
            val day = firstDayOfWeek.plus(index.toLong())
            Text(
                label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (day == java.time.DayOfWeek.SATURDAY || day == java.time.DayOfWeek.SUNDAY) {
                    app.foscal.core.ui.theme.weekendLabelColor()
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun MonthWeekRow(
    weekStart: LocalDate,
    focusedMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate?,
    eventsByDay: Map<LocalDate, List<Event>>,
    rowHeight: Dp,
    showWeekNumber: Boolean,
    onDayClick: (LocalDate) -> Unit,
) {
    val weekDates = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            if (showWeekNumber) {
                Box(
                    modifier = Modifier.width(WeekNumberGutter).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text(
                        // ISO week, which is the one printed on European calendars and the only
                        // definition that does not change with the week's first day.
                        weekStart.get(WeekFields.ISO.weekOfWeekBasedYear()).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            weekDates.forEach { date ->
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    DayCell(
                        date = date,
                        isInFocusedMonth = YearMonth.from(date) == focusedMonth,
                        events = eventsByDay[date].orEmpty(),
                        isToday = date == today,
                        isSelected = date == selectedDate,
                        onClick = { onDayClick(date) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isInFocusedMonth: Boolean,
    events: List<Event>,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    // Both of these were animated, and neither could ever animate: AnimatedContent gives each month
    // its own subtree, so a cell's month membership and its today-ness are fixed for its whole
    // lifetime. The animations snapped to their targets on the first frame and charged 42 cells x 2
    // running animations per swipe for the privilege — spent during the exact frames the slide
    // needs. Today reads as a filled amber disc; a tapped day gets a soft tonal one in the accent,
    // so the two stop being the same blue and start meaning different things.
    val dayNumberColor = if (isInFocusedMonth) onSurface else muted
    val discColor = when {
        isToday -> todayDiscColor()
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val numberColor = when {
        isToday -> onTodayDiscColor()
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> dayNumberColor
    }
    // The cell draws a number and some dots, which read aloud as "3". The date, whether it is today
    // and how many events it holds are what a sighted user takes from it at a glance.
    val dateText = date.format(rememberSkeletonFormatter("EEEEMMMMd"))
    val dayText = if (isToday) stringResource(R.string.month_day_today, dateText) else dateText
    val description = if (events.isEmpty()) {
        dayText
    } else {
        pluralStringResource(R.plurals.month_day_events, events.size, events.size, dayText)
    }
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .selectable(selected = isSelected, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        val discSize = dayDiscSize()
        val roomy = maxHeight >= discSize + 21.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = if (roomy) 6.dp else 1.dp)
                .clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(discSize)
                    .clip(CircleShape)
                    .background(discColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = numberColor,
                    maxLines = 1,
                )
            }
            EventDots(events.take(4), inFocusedMonth = isInFocusedMonth)
        }
    }
}

@Composable
private fun dayDiscSize(): Dp = maxOf(30.dp, with(LocalDensity.current) { 28.sp.toDp() })

@Composable
private fun EventDots(events: List<Event>, inFocusedMonth: Boolean = true) {
    val alpha = if (inFocusedMonth) 1f else 0.4f
    // Keep the dot size fixed and small enough that the cell content fits even in a six-row month;
    // otherwise Compose squeezes the overflowing dots and they render smaller in taller months than
    // in shorter ones. See DayCell's vertical padding, which is tuned to leave room for this row.
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .padding(top = 4.dp)
            .height(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        events.forEach { event ->
            val color = Color(event.color).copy(alpha = alpha)
            Canvas(modifier = Modifier.size(5.dp)) {
                drawRoundRect(color = color, cornerRadius = CornerRadius(1.dp.toPx()))
            }
        }
    }
}

internal fun visibleMonthCells(
    month: YearMonth,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
): List<LocalDate> {
    val first = month.atDay(1)
    val offset = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val origin = first.minusDays(offset.toLong())
    // Only render as many whole weeks as the month actually spans (4, 5, or 6 rows) rather than
    // padding every month to a fixed six-week grid.
    val weeks = ((offset + month.lengthOfMonth()) + 6) / 7
    return (0 until weeks * 7).map { origin.plusDays(it.toLong()) }
}

/** Narrow enough to be a margin rather than a column, wide enough for two digits. */
private val WeekNumberGutter = 22.dp
