package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AreeLocalStore
import com.example.widgets.WidgetUpdater

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val store = AreeLocalStore(context)
            val snapshot = store.load()
            ReminderScheduler.ensureChannels(context, snapshot.preferences.notifSettings)
            ReminderScheduler.rescheduleAll(context, snapshot.reminders)
            WidgetUpdater.refreshAll(context)
        }
    }
}
