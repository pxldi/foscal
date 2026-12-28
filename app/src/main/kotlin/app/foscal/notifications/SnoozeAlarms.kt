package app.foscal.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONException
import org.json.JSONObject

/** How long the notification's Snooze button pushes a reminder back. */
internal const val SnoozeMinutes = 10

/**
 * The alarms behind the Snooze button, and a stored copy of each.
 *
 * A reboot and a force stop both drop every alarm. Reminders come back from the calendar, but a
 * snooze exists nowhere else, so [restore] re-arms them from the copy.
 */
internal object SnoozeAlarms {

    /**
     * A snoozed reminder coming back.
     *
     * Distinct from [AlarmReminderScheduler.ACTION_FIRE] so the two never share a `PendingIntent`:
     * the scheduler cancels its own alarms by request code, and a snooze must survive that.
     */
    const val ACTION_FIRE = "app.foscal.reminder.SNOOZED_FIRE"

    private const val PREFS = "foscal_snoozes"
    private const val AT = "at"

    /** A snooze this late says nothing useful any more. */
    private const val GIVE_UP_AFTER_MILLIS = 24 * 60 * 60_000L

    /** Stores the reminder in [source] under [key] and arms it for [SnoozeMinutes] from now. */
    @SuppressLint("ApplySharedPref")
    fun snooze(context: Context, source: Intent, key: Int, nowMillis: Long = System.currentTimeMillis()) {
        val at = nowMillis + SnoozeMinutes * 60_000L
        // commit: this runs in a receiver, and the process may be killed right after it.
        prefs(context).edit().putString(key.toString(), encode(source, at)).commit()
        arm(context, fireIntent(context, source), key, at)
    }

    /** Called when the snoozed reminder has fired. */
    fun forget(context: Context, key: Int) {
        prefs(context).edit().remove(key.toString()).apply()
    }

    /** Arms every stored snooze again. One that is already past due fires at once. */
    fun restore(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        for ((name, value) in prefs(context).all) {
            val key = name.toIntOrNull() ?: continue
            val stored = (value as? String)?.let(::decode)
            if (stored == null || nowMillis - stored.second > GIVE_UP_AFTER_MILLIS) {
                forget(context, key)
                continue
            }
            val intent = fireIntent(context, stored.first)
            if (isInFlight(stored.second, nowMillis) && pendingIntent(context, intent, key, create = false) != null) {
                continue
            }
            arm(context, intent, key, stored.second)
        }
    }

    /**
     * The broadcast a snooze arms: the reminder's extras unchanged, under its own action.
     *
     * The component is named by class literal. `javaClass` inside `Intent(source).apply { }`
     * is the Intent's class, which aimed the alarm at `android.content.Intent` and lost it.
     */
    fun fireIntent(context: Context, source: Intent): Intent = Intent(source).apply {
        action = ACTION_FIRE
        component = ComponentName(context, ReminderAlarmReceiver::class.java)
    }

    private fun arm(context: Context, intent: Intent, key: Int, at: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context, intent, key, create = true) ?: return
        // Exact, and allowed through Doze, for the same reason the original alarm is: a reminder
        // that arrives whenever the phone next happens to wake is not a reminder.
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (_: SecurityException) {
            // The exact-alarm permission was revoked between the check and the call.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun pendingIntent(context: Context, intent: Intent, key: Int, create: Boolean): PendingIntent? {
        val mode = if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(
            context.applicationContext,
            key,
            intent,
            mode or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun encode(source: Intent, at: Long): String = JSONObject()
        .put(AT, at)
        .put(EVENT_ID, source.getLongExtra(EVENT_ID, -1L))
        .put(WHEN, source.getLongExtra(WHEN, 0L))
        .put(MINUTES, source.getIntExtra(MINUTES, 0))
        .put(ALL_DAY, source.getBooleanExtra(ALL_DAY, false))
        .put(TITLE, source.getStringExtra(TITLE).orEmpty())
        .put(LOCATION, source.getStringExtra(LOCATION).orEmpty())
        .toString()

    private fun decode(text: String): Pair<Intent, Long>? = try {
        val json = JSONObject(text)
        val intent = Intent()
            .putExtra(EVENT_ID, json.getLong(EVENT_ID))
            .putExtra(WHEN, json.getLong(WHEN))
            .putExtra(MINUTES, json.getInt(MINUTES))
            .putExtra(ALL_DAY, json.getBoolean(ALL_DAY))
            .putExtra(TITLE, json.getString(TITLE))
            .putExtra(LOCATION, json.getString(LOCATION))
        intent to json.getLong(AT)
    } catch (_: JSONException) {
        null
    }

    private const val EVENT_ID = AlarmReminderScheduler.EXTRA_EVENT_ID
    private const val WHEN = AlarmReminderScheduler.EXTRA_WHEN_MILLIS
    private const val MINUTES = AlarmReminderScheduler.EXTRA_MINUTES
    private const val ALL_DAY = AlarmReminderScheduler.EXTRA_ALL_DAY
    private const val TITLE = AlarmReminderScheduler.EXTRA_TITLE
    private const val LOCATION = AlarmReminderScheduler.EXTRA_LOCATION
}

/**
 * Whether an alarm due at [atMillis] went off so recently that its broadcast may still be on the
 * way. Arming it again would notify twice.
 */
internal fun isInFlight(atMillis: Long, nowMillis: Long): Boolean =
    atMillis <= nowMillis && nowMillis - atMillis < 60_000L
