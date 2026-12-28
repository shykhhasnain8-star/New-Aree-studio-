package com.example.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AreeLocalStore
import com.example.data.ReminderCategory
import com.example.data.RepeatMode
import com.example.widgets.WidgetUpdater

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val isSnooze = intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_SNOOZE, false)

        val store = AreeLocalStore(context)
        val snapshot = store.load()
        val reminder = snapshot.reminders.firstOrNull { it.id == reminderId } ?: return
        if (!reminder.enabled && !isSnooze) return

        // Resolve message with rotating preset support
        val preset = snapshot.presets.firstOrNull { it.id == reminder.presetCategoryId }
        val messageBody = when {
            reminder.customMessage.isNotBlank() && !reminder.rotateMessages -> reminder.customMessage
            preset != null && preset.messages.isNotEmpty() -> {
                val idx = (reminder.rotationIndex % preset.messages.size).coerceAtLeast(0)
                preset.messages[idx]
            }
            reminder.description.isNotBlank() -> reminder.description
            else -> context.getString(R.string.welcome_exact_text)
        }

        // Advance rotation index or disable one-time alarm
        val updatedReminders = snapshot.reminders.map { item ->
            if (item.id == reminderId) {
                val nextIdx = if (preset != null && preset.messages.isNotEmpty() && item.rotateMessages) {
                    (item.rotationIndex + 1) % preset.messages.size
                } else {
                    item.rotationIndex
                }
                val stillEnabled = if (!isSnooze && RepeatMode.fromString(item.repeatMode) == RepeatMode.ONCE) {
                    false
                } else {
                    item.enabled
                }
                item.copy(rotationIndex = nextIdx, enabled = stillEnabled)
            } else {
                item
            }
        }
        store.save(snapshot.copy(reminders = updatedReminders))

        val notifSettings = snapshot.preferences.notifSettings[reminder.category]
        ReminderScheduler.ensureChannels(context, snapshot.preferences.notifSettings)

        val canPost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (canPost) {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                reminderId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val snoozeIntent = Intent(context, SnoozeReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_SNOOZE_REMINDER
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                ReminderScheduler.requestCodeFor(reminderId, true),
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val channelId = ReminderScheduler.channelIdFor(reminder.category)
            val soundUri = if (reminder.soundEnabled) {
                notifSettings?.soundUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            } else {
                null
            }
            val cat = ReminderCategory.fromString(reminder.category)

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("${cat.label} · ${reminder.title}")
                .setContentText(messageBody)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.action_snooze), snoozePi)

            if ((notifSettings?.style ?: "expanded") != "compact") {
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(messageBody))
            }
            if (soundUri != null) builder.setSound(soundUri)
            if (reminder.vibrationEnabled && (notifSettings?.vibrationEnabled ?: true)) {
                builder.setVibrate(ReminderScheduler.patternFor(notifSettings?.vibrationPattern ?: "gentle"))
            }

            try {
                NotificationManagerCompat.from(context).notify(reminderId.hashCode(), builder.build())
            } catch (_: SecurityException) {
                // Permission revoked mid-flight
            }
        }

        // Schedule next recurrence for repeating alarms
        val refreshed = updatedReminders.firstOrNull { it.id == reminderId }
        if (refreshed != null && refreshed.enabled && RepeatMode.fromString(refreshed.repeatMode) != RepeatMode.ONCE) {
            ReminderScheduler.scheduleReminder(context, refreshed)
        }
        WidgetUpdater.refreshAll(context)
    }
}
