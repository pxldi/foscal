package app.foscal.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SnoozeIntentTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun snoozedAlarmTargetsTheReminderReceiver() {
        val source = Intent(context, ReminderAlarmReceiver::class.java)
            .putExtra(AlarmReminderScheduler.EXTRA_EVENT_ID, 42L)

        val intent = SnoozeAlarms.fireIntent(context, source)

        assertEquals(context.packageName, intent.component?.packageName)
        assertEquals(ReminderAlarmReceiver::class.java.name, intent.component?.className)
        assertEquals(42L, intent.getLongExtra(AlarmReminderScheduler.EXTRA_EVENT_ID, -1L))
    }

    @Test
    fun snoozedAlarmResolvesToADeclaredReceiver() {
        val intent = SnoozeAlarms.fireIntent(context, Intent())

        // The int overload, because the flags object only exists from API 33 and minSdk is 26.
        @Suppress("DEPRECATION")
        val receivers = context.packageManager.queryBroadcastReceivers(intent, 0)

        assertEquals(
            listOf(ReminderAlarmReceiver::class.java.name),
            receivers.map { it.activityInfo.name },
        )
    }

    @Test
    fun snoozeIsArmedAgainAfterItsAlarmIsGone() {
        val key = 991
        try {
            SnoozeAlarms.snooze(context, source(eventId = 42L), key)
            armed(key)!!.cancel()

            SnoozeAlarms.restore(context)

            assertNotNull(armed(key))
        } finally {
            clear(key)
        }
    }

    @Test
    fun firedAndOutdatedSnoozesStayGone() {
        val fired = 992
        val outdated = 993
        try {
            SnoozeAlarms.snooze(context, source(eventId = 42L), fired)
            SnoozeAlarms.forget(context, fired)
            armed(fired)!!.cancel()
            // Two days ahead of the stored time, the way a phone comes back after a weekend off.
            SnoozeAlarms.snooze(context, source(eventId = 43L), outdated)
            armed(outdated)!!.cancel()

            SnoozeAlarms.restore(context, nowMillis = System.currentTimeMillis() + 2 * 24 * 3_600_000L)

            assertNull(armed(fired))
            assertNull(armed(outdated))
        } finally {
            clear(fired)
            clear(outdated)
        }
    }

    private fun source(eventId: Long) = Intent(context, ReminderAlarmReceiver::class.java)
        .putExtra(AlarmReminderScheduler.EXTRA_EVENT_ID, eventId)

    private fun armed(key: Int): PendingIntent? = PendingIntent.getBroadcast(
        context,
        key,
        SnoozeAlarms.fireIntent(context, Intent()),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun clear(key: Int) {
        SnoozeAlarms.forget(context, key)
        armed(key)?.let {
            context.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }
}
