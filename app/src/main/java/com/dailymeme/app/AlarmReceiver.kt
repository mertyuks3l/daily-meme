package com.dailymeme.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlin.concurrent.thread

/** Handles the daily alarm and the "Another one" button on the notification. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val result = goAsync()
        thread {
            try {
                when (action) {
                    ACTION_DAILY -> {
                        Daily.showMemeNotification(context)
                        Scheduler.schedule(context, justFired = true)
                    }
                    ACTION_ANOTHER -> Daily.showMemeNotification(context, pickDifferent = true)
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION_DAILY = "com.dailymeme.app.DAILY"
        const val ACTION_ANOTHER = "com.dailymeme.app.ANOTHER"
    }
}

/** Alarms are wiped on reboot and time changes, so set it again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Scheduler.schedule(context)
    }
}
