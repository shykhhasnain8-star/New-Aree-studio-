package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import com.example.R
import com.example.data.CategoryNotifSettings
import com.example.data.ReminderCategory
import com.example.data.ReminderItem
import com.example.data.RepeatMode
import java.util.Calendar

object ReminderScheduler {
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val ACTION_FIRE_REMINDER = "com.example.ACTION_FIRE_REMINDER"
    const val ACTION_SNOOZE_REMINDER = "com.example.ACTION_SNOOZE_REMINDER"

    fun channelIdFor(categoryName: String, customSuffix: String = ""): String =
        if (customSuffix.isBlank()) "aree_channel_${categoryName.lowercase()}"
        else "aree_channel_${categoryName.lowercase()}_$customSuffix"

    fun ensureChannels(
        context: Context,
        settingsMap: Map<String, CategoryNotifSettings> = emptyMap()
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val names = mapOf(
            ReminderCategory.NAMAZ to context.getString(R.string.notif_channel_namaz),
            ReminderCategory.GYM to context.getString(R.string.notif_channel_gym),
            ReminderCategory.ROUTINE to context.getString(R.string.notif_channel_routine),
            ReminderCategory.MADARSA to context.getString(R.string.notif_channel_madarsa),
            ReminderCategory.HIFZ to context.getString(R.string.notif_channel_hifz),
            ReminderCategory.WAKEUP to context.getString(R.string.notif_channel_wakeup),
            ReminderCategory.SLEEP to context.getString(R.string.notif_channel_sleep),
            ReminderCategory.CUSTOM to context.getString(R.string.notif_channel_custom)
        )

        val audioAttrs = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .build()

        names.forEach { (cat, label) ->
            val setting = settingsMap[cat.name]
            val id = channelIdFor(cat.name)
            val channel = NotificationChannel(id, label, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Aree $label alerts"
                enableVibration(setting?.vibrationEnabled ?: true)
                vibrationPattern = patternFor(setting?.vibrationPattern ?: "gentle")
                val soundUri = setting?.soundUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                setSound(soundUri, audioAttrs)
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun patternFor(key: String): LongArray = when (key) {
        "heartbeat" -> longArrayOf(0, 160, 120, 220, 320, 160, 120, 220)
        "standard" -> longArrayOf(0, 350, 200, 350)
        else -> longArrayOf(0, 180, 120, 180)
    }

    fun scheduleReminder(context: Context, reminder: ReminderItem) {
        cancelReminder(context, reminder.id)
        if (!reminder.enabled) return
        val triggerAt = computeNextTriggerMillis(reminder) ?: return
        scheduleAlarmAt(context, reminder.id, triggerAt, isSnooze = false)
    }

    fun scheduleSnooze(context: Context, reminderId: String, delayMinutes: Int = 10) {
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleAlarmAt(context, reminderId, triggerAt, isSnooze = true)
    }

    private fun scheduleAlarmAt(
        context: Context,
        reminderId: String,
        triggerAtMillis: Long,
        isSnooze: Boolean
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        val reqCode = requestCodeFor(reminderId, isSnooze)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun cancelReminder(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        listOf(false, true).forEach { isSnooze ->
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_FIRE_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCodeFor(reminderId, isSnooze),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun rescheduleAll(context: Context, reminders: List<ReminderItem>) {
        reminders.forEach { r ->
            if (r.enabled) scheduleReminder(context, r) else cancelReminder(context, r.id)
        }
    }

    fun computeNextTriggerMillis(reminder: ReminderItem, nowMillis: Long = System.currentTimeMillis()): Long? {
        val mode = RepeatMode.fromString(reminder.repeatMode)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, reminder.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, reminder.minute.coerceIn(0, 59))
        }

        if (mode == RepeatMode.ONCE) {
            if (reminder.oneTimeDateMillis > 0L) {
                val target = Calendar.getInstance().apply {
                    timeInMillis = reminder.oneTimeDateMillis
                    set(Calendar.HOUR_OF_DAY, reminder.hour.coerceIn(0, 23))
                    set(Calendar.MINUTE, reminder.minute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return if (target.timeInMillis > nowMillis) target.timeInMillis else null
            }
            if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }

        if (mode == RepeatMode.DAILY) {
            if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }

        // WEEKDAYS mask: bit 0=Mon .. bit 6=Sun
        val mask = if (reminder.weekdaysMask == 0) 0b1111111 else reminder.weekdaysMask
        for (offset in 0..7) {
            val candidate = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = candidate.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2 .. Sat=7
            val bit = if (dow == Calendar.SUNDAY) 6 else dow - 2
            if ((mask and (1 shl bit)) != 0 && candidate.timeInMillis > nowMillis) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    fun requestCodeFor(id: String, isSnooze: Boolean): Int {
        val base = id.hashCode() and 0x3FFFFFFF
        return if (isSnooze) base or 0x40000000 else base
    }
}
