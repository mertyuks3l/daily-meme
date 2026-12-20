package com.dailymeme.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/** Sets the alarm that fires once a day at the chosen time. */
object Scheduler {

    fun schedule(context: Context, justFired: Boolean = false) {
        val prefs = Prefs(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = alarmIntent(context)
        alarms.cancel(pending)
        if (!prefs.enabled) return

        // Right after an alarm fires, look from a minute later so it doesn't fire twice today.
        val from = System.currentTimeMillis() + if (justFired) 60_000 else 0
        val next = nextTrigger(prefs.hour, prefs.minute, from)
        if (canScheduleExact(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        }
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** When the next daily notification will come (if it's on). */
    fun nextTriggerMillis(context: Context): Long {
        val prefs = Prefs(context)
        return nextTrigger(prefs.hour, prefs.minute, System.currentTimeMillis())
    }

    private fun nextTrigger(hour: Int, minute: Int, from: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= from) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_DAILY),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
