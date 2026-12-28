package app.foscal.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import androidx.core.net.toUri
import app.foscal.MainActivity
import app.foscal.R
import app.foscal.core.model.Event
import app.foscal.ui.eventColors
import app.foscal.ui.month.monthEventsByDay
import app.foscal.ui.month.visibleMonthCells
import app.foscal.ui.util.localizedPattern
import app.foscal.ui.util.monthCalendarIds
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * A month on the home screen, with the titles of the events in it.
 *
 * It shows what the app's own month view shows: the same calendars, the same minimum length and the
 * same first day of the week. A tap on a day opens the app there.
 */
class MonthWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) = redraw(context, appWidgetManager, appWidgetIds)

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) = redraw(context, appWidgetManager, intArrayOf(appWidgetId))

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        store(context).edit { appWidgetIds.forEach { remove(it.toString()) } }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHOW_MONTH) {
            super.onReceive(context, intent)
            return
        }
        val manager = AppWidgetManager.getInstance(context) ?: return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val paged = PagedMonth.parse("${intent.getStringExtra(EXTRA_MONTH)} ${LocalDate.now()}")
        if (id == 0 || paged == null) return
        store(context).edit { putString(id.toString(), paged.store()) }
        redraw(context, manager, intArrayOf(id))
    }

    /** Reads the calendar off the main thread. `goAsync` keeps the process alive until it is done. */
    private fun redraw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ids.forEach { id -> manager.updateAppWidget(id, build(context, manager, id)) }
            } catch (e: RuntimeException) {
                // The widget keeps what it shows until the next update, which beats a crash dialog
                // from an app the user has not opened.
                Log.w(TAG, "Could not draw the month widget", e)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun build(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val repository = entry.calendarRepository()
        val prefs = entry.userPreferencesRepository()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val month = shownMonth(PagedMonth.parse(store(context).getString(id.toString(), null)), today)
        val firstDay = prefs.firstDayOfWeek.first()
        val dates = visibleMonthCells(month, firstDay)
        val events = monthEventsByDay(
            repository.getEvents(
                monthCalendarIds(repository, prefs).first(),
                // A day more on both sides: all-day events are stored in UTC.
                dates.first().minusDays(1).atStartOfDay(zone).toInstant(),
                dates.last().plusDays(2).atStartOfDay(zone).toInstant(),
            ),
            prefs.monthMinimumMinutes.first(),
            zone,
        )
        return Drawing(
            context = context,
            widgetId = id,
            options = manager.getAppWidgetOptions(id),
            month = month,
            today = today,
            dates = dates,
            firstDay = firstDay,
            eventsByDay = events,
            wash = prefs.eventColorStrength.first().wash,
            zone = zone,
        ).views()
    }

    companion object {
        /** Broadcasts an ACTION_APPWIDGET_UPDATE so the widgets read the calendar again. */
        fun triggerUpdate(context: Context, appWidgetIds: IntArray) {
            context.sendBroadcast(
                Intent(context, MonthWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds),
            )
        }

        private fun store(context: Context): SharedPreferences =
            context.getSharedPreferences("month_widget", Context.MODE_PRIVATE)
    }
}

private const val TAG = "MonthWidget"
private const val ACTION_SHOW_MONTH = "app.foscal.widget.action.SHOW_MONTH"
private const val EXTRA_MONTH = "month"

/** The surfaces of `colors.xml`, which a fill is washed toward. */
private val LightSurface = Color(0xFFF2F4F7)
private val DarkSurface = Color(0xFF1F2226)

/** How far days of the neighbouring months are pulled to the surface. */
private const val OUTSIDE_WASH = 0.65f

private val EventViews = intArrayOf(
    R.id.widget_month_event1,
    R.id.widget_month_event2,
    R.id.widget_month_event3,
    R.id.widget_month_event4,
    R.id.widget_month_event5,
)
private val MarkViews = intArrayOf(
    R.id.widget_month_mark1,
    R.id.widget_month_mark2,
    R.id.widget_month_mark3,
)

private class Drawing(
    private val context: Context,
    private val widgetId: Int,
    private val options: Bundle,
    private val month: YearMonth,
    private val today: LocalDate,
    private val dates: List<LocalDate>,
    private val firstDay: DayOfWeek,
    private val eventsByDay: Map<LocalDate, List<Event>>,
    private val wash: Float,
    private val zone: ZoneId,
) {
    private val locale = Locale.getDefault()
    private val isThisMonth = month == YearMonth.from(today)
    private val dateFormat =
        DateTimeFormatter.ofPattern(localizedPattern("EEEEMMMMd", locale), locale)
    private val isNight = context.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val isLandscape =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun views(): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_month)
        header(views)

        views.removeAllViews(R.id.widget_month_weekdays)
        repeat(7) { offset ->
            val day = firstDay.plus(offset.toLong())
            val label = RemoteViews(context.packageName, R.layout.widget_month_weekday)
            label.setTextViewText(
                R.id.widget_month_weekday,
                day.getDisplayName(TextStyle.NARROW, locale),
            )
            if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
                label.setTextColorRes(R.id.widget_month_weekday, R.color.widget_weekend)
            }
            views.addView(R.id.widget_month_weekdays, label)
        }

        val weeks = dates.chunked(7)
        val lines = lines(weeks.size)
        views.removeAllViews(R.id.widget_month_grid)
        weeks.forEach { week ->
            val row = RemoteViews(context.packageName, R.layout.widget_month_row)
            week.forEach { row.addView(R.id.widget_month_row, day(it, lines)) }
            views.addView(R.id.widget_month_grid, row)
        }
        return views
    }

    private fun header(views: RemoteViews) {
        val narrow = options.getInt(
            if (isLandscape) {
                AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
            } else {
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
            },
        ) < NARROW_DP
        val pattern = localizedPattern(if (narrow) "LLLyyyy" else "LLLLyyyy", locale)
        views.setTextViewText(
            R.id.widget_month_title,
            month.atDay(1).format(DateTimeFormatter.ofPattern(pattern, locale)),
        )
        views.setOnClickPendingIntent(
            R.id.widget_month_title,
            open(if (isThisMonth) today else month.atDay(1)),
        )
        views.setViewVisibility(
            R.id.widget_month_today,
            if (isThisMonth) View.GONE else View.VISIBLE,
        )
        views.setOnClickPendingIntent(R.id.widget_month_today, show(YearMonth.from(today), "today"))
        views.setOnClickPendingIntent(
            R.id.widget_month_previous,
            show(month.minusMonths(1), "previous"),
        )
        views.setOnClickPendingIntent(R.id.widget_month_next, show(month.plusMonths(1), "next"))
        views.setOnClickPendingIntent(
            R.id.widget_month_add,
            activity(
                Intent(context, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true),
            ),
        )
    }

    private fun day(date: LocalDate, lines: Int): RemoteViews {
        val cell = RemoteViews(context.packageName, R.layout.widget_month_cell)
        val inMonth = YearMonth.from(date) == month
        val events = inWidgetOrder(eventsByDay[date].orEmpty(), zone)

        cell.setTextViewText(R.id.widget_month_day, date.dayOfMonth.toString())
        when {
            date == today -> {
                cell.setInt(
                    R.id.widget_month_day,
                    "setBackgroundResource",
                    R.drawable.widget_today_disc,
                )
                cell.setTextColorRes(R.id.widget_month_day, R.color.widget_on_today)
            }
            !inMonth -> cell.setTextColorRes(R.id.widget_month_day, R.color.widget_outside)
        }

        val dayText = date.format(dateFormat).let {
            if (date == today) context.getString(R.string.month_day_today, it) else it
        }
        cell.setContentDescription(
            R.id.widget_month_cell,
            if (events.isEmpty()) {
                dayText
            } else {
                context.resources.getQuantityString(
                    R.plurals.month_day_events,
                    events.size,
                    events.size,
                    dayText,
                )
            },
        )
        cell.setOnClickPendingIntent(R.id.widget_month_cell, open(date))

        when (val content = dayContent(events, lines)) {
            DayContent.Empty -> Unit
            is DayContent.Marks -> {
                cell.setViewVisibility(R.id.widget_month_marks, View.VISIBLE)
                content.events.forEachIndexed { i, event ->
                    cell.setViewVisibility(MarkViews[i], View.VISIBLE)
                    cell.setInt(MarkViews[i], "setColorFilter", event.color)
                }
            }
            is DayContent.Lines -> {
                content.events.forEachIndexed { i, event -> line(cell, EventViews[i], event, inMonth) }
                if (content.more > 0) {
                    val view = EventViews[content.events.size]
                    cell.setViewVisibility(view, View.VISIBLE)
                    cell.setInt(view, "setBackgroundResource", 0)
                    cell.setTextViewText(
                        view,
                        context.getString(R.string.widget_month_more, content.more),
                    )
                    cell.setTextColorRes(view, R.color.widget_subtitle)
                }
            }
        }
        return cell
    }

    private fun line(cell: RemoteViews, view: Int, event: Event, inMonth: Boolean) {
        cell.setViewVisibility(view, View.VISIBLE)
        cell.setTextViewText(
            view,
            event.title.ifBlank { context.getString(R.string.event_untitled) },
        )
        // The same washes as the app's own blocks: see the composable eventColors.
        val dark = 0.30f + wash * 0.70f
        val lightColors =
            eventColors(event.color, LightSurface, if (inMonth) wash else maxOf(wash, OUTSIDE_WASH))
        val darkColors =
            eventColors(event.color, DarkSurface, if (inMonth) dark else maxOf(dark, OUTSIDE_WASH))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Both sets go along, because a change of theme redraws the views without asking us.
            cell.setColorStateList(
                view,
                "setBackgroundTintList",
                ColorStateList.valueOf(lightColors.container.toArgb()),
                ColorStateList.valueOf(darkColors.container.toArgb()),
            )
            cell.setColorInt(
                view,
                "setTextColor",
                lightColors.content.toArgb(),
                darkColors.content.toArgb(),
            )
        } else {
            val colors = if (isNight) darkColors else lightColors
            cell.setInt(view, "setBackgroundColor", colors.container.toArgb())
            cell.setTextColor(view, colors.content.toArgb())
        }
    }

    /** A colour resource that follows the theme where the platform can do that. */
    private fun RemoteViews.setTextColorRes(view: Int, color: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setColor(view, "setTextColor", color)
        } else {
            setTextColor(view, context.getColor(color))
        }
    }

    /** The launcher reports the size it gave the widget; the layout's fixed parts come off it. */
    private fun lines(weeks: Int): Int {
        val height = options.getInt(
            if (isLandscape) {
                AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
            } else {
                AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
            },
        )
        return linesThatFit(
            gridHeight = dp(height - FIXED_HEIGHT_DP - REPORTED_EXTRA_DP) - sp(WEEKDAY_HEIGHT_SP),
            weeks = weeks,
            dayHeight = sp(DAY_HEIGHT_SP),
            lineHeight = sp(LINE_HEIGHT_SP) + dp(1f),
        )
    }

    private fun dp(value: Float) = px(TypedValue.COMPLEX_UNIT_DIP, value)
    private fun sp(value: Float) = px(TypedValue.COMPLEX_UNIT_SP, value)
    private fun px(unit: Int, value: Float) =
        TypedValue.applyDimension(unit, value, context.resources.displayMetrics)

    /** The app on [date], in whichever view the user last had open. */
    private fun open(date: LocalDate): PendingIntent {
        val time = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        ContentUris.appendId(time, date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())
        return activity(
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(time.build()),
        )
    }

    private fun activity(intent: Intent): PendingIntent = PendingIntent.getActivity(
        context,
        REQ_ACTIVITY,
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP,
        ),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * Pages this widget to [target]. The data URI is what keeps the buttons of several widgets
     * apart: two PendingIntents that differ only in their extras are the same one.
     */
    private fun show(target: YearMonth, button: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQ_SHOW_MONTH,
        Intent(context, MonthWidgetProvider::class.java)
            .setAction(ACTION_SHOW_MONTH)
            .setData("foscal://widget/$widgetId/$button".toUri())
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(EXTRA_MONTH, target.toString()),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val REQ_ACTIVITY = 200
        const val REQ_SHOW_MONTH = 201

        /** Below this the month's full name does not fit beside four buttons. */
        const val NARROW_DP = 330

        // From widget_month.xml and widget_month_cell.xml: padding and header, the weekday line,
        // a day's number, and one event line.
        const val FIXED_HEIGHT_DP = 16f + 36f
        const val WEEKDAY_HEIGHT_SP = 15f
        const val DAY_HEIGHT_SP = 20f
        const val LINE_HEIGHT_SP = 14f

        // The Pixel launcher counts its own margin around the widget in: it reported 483 dp for a
        // widget drawn 461 dp tall, and the last event line was cut in half.
        const val REPORTED_EXTRA_DP = 24f
    }
}
