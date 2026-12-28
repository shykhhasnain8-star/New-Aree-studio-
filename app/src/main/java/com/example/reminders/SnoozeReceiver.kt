package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        NotificationManagerCompat.from(context).cancel(reminderId.hashCode())
        ReminderScheduler.scheduleSnooze(context, reminderId, delayMinutes = 10)
    }
}
