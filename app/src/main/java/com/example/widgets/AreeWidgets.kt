package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AreeLocalStore
import com.example.data.EntryKind
import com.example.music.MusicPlayerController
import com.example.reminders.ReminderScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WidgetUpdater {
    fun refreshAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val classes = listOf(
            ClockDateWidgetProvider::class.java,
            NextReminderWidgetProvider::class.java,
            CustomMessageWidgetProvider::class.java,
            MusicWidgetProvider::class.java
        )
        classes.forEach { cls ->
            val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    fun safeColor(hex: String, fallback: Int): Int = try {
        Color.parseColor(hex)
    } catch (_: Exception) {
        fallback
    }

    fun openAppPendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 100,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class ClockDateWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val snapshot = AreeLocalStore(context).load()
        val wp = snapshot.preferences.widgetPrefs
        val dateStr = SimpleDateFormat("EEEE · d MMMM", Locale.getDefault()).format(Date())
        val textCol = WidgetUpdater.safeColor(wp.textHex, Color.WHITE)
        val accentCol = WidgetUpdater.safeColor(wp.accentHex, Color.parseColor("#F48FB1"))

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_clock_date).apply {
                setTextColor(R.id.widget_clock, textCol)
                setTextViewText(R.id.widget_date, dateStr)
                setTextColor(R.id.widget_date, accentCol)
                setTextViewText(R.id.widget_caption, wp.customMessage.ifBlank { context.getString(R.string.welcome_exact_text) })
                setTextColor(R.id.widget_caption, textCol)
                setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openAppPendingIntent(context))
            }
            mgr.updateAppWidget(id, views)
        }
    }
}

class NextReminderWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val snapshot = AreeLocalStore(context).load()
        val wp = snapshot.preferences.widgetPrefs
        val next = snapshot.reminders
            .filter { it.enabled }
            .mapNotNull { r -> ReminderScheduler.computeNextTriggerMillis(r)?.let { r to it } }
            .minByOrNull { it.second }
        val textCol = WidgetUpdater.safeColor(wp.textHex, Color.WHITE)
        val accentCol = WidgetUpdater.safeColor(wp.accentHex, Color.parseColor("#F48FB1"))

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_next_reminder).apply {
                setTextColor(R.id.widget_reminder_label, accentCol)
                setTextColor(R.id.widget_reminder_title, textCol)
                setTextColor(R.id.widget_reminder_time, accentCol)
                setTextColor(R.id.widget_reminder_msg, textCol)
                if (next != null) {
                    val (r, triggerMs) = next
                    val timeFmt = SimpleDateFormat("hh:mm a · EEE", Locale.getDefault()).format(Date(triggerMs))
                    val preset = snapshot.presets.firstOrNull { it.id == r.presetCategoryId }
                    val msg = r.customMessage.ifBlank {
                        preset?.messages?.firstOrNull() ?: r.description.ifBlank { "Scheduled reminder" }
                    }
                    setTextViewText(R.id.widget_reminder_label, "NEXT · ${r.category}")
                    setTextViewText(R.id.widget_reminder_title, r.title)
                    setTextViewText(R.id.widget_reminder_time, timeFmt)
                    setTextViewText(R.id.widget_reminder_msg, msg)
                } else {
                    setTextViewText(R.id.widget_reminder_label, "AREE REMINDERS")
                    setTextViewText(R.id.widget_reminder_title, "All clear for now")
                    setTextViewText(R.id.widget_reminder_time, "Tap to enable a reminder")
                    setTextViewText(R.id.widget_reminder_msg, wp.customMessage)
                }
                setOnClickPendingIntent(R.id.widget_reminder_root, WidgetUpdater.openAppPendingIntent(context))
            }
            mgr.updateAppWidget(id, views)
        }
    }
}

class CustomMessageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val snapshot = AreeLocalStore(context).load()
        val wp = snapshot.preferences.widgetPrefs
        val favQuote = snapshot.entries.firstOrNull {
            (it.kind == EntryKind.QUOTE.name || it.kind == EntryKind.SHAYARI.name) && it.favorite
        }
        val body = wp.customMessage.ifBlank { favQuote?.body ?: context.getString(R.string.welcome_exact_text) }
        val textCol = WidgetUpdater.safeColor(wp.textHex, Color.WHITE)
        val accentCol = WidgetUpdater.safeColor(wp.accentHex, Color.parseColor("#F48FB1"))

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_custom_message).apply {
                setTextColor(R.id.widget_msg_title, accentCol)
                setTextViewText(R.id.widget_msg_body, body)
                setTextColor(R.id.widget_msg_body, textCol)
                setOnClickPendingIntent(R.id.widget_msg_root, WidgetUpdater.openAppPendingIntent(context))
            }
            mgr.updateAppWidget(id, views)
        }
    }
}

class MusicWidgetProvider : AppWidgetProvider() {
    companion object {
        const val ACTION_PREV = "com.example.ACTION_WIDGET_PREV"
        const val ACTION_PLAY_PAUSE = "com.example.ACTION_WIDGET_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.ACTION_WIDGET_NEXT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV -> MusicPlayerController.skipPrevious(context)
            ACTION_PLAY_PAUSE -> MusicPlayerController.togglePlayPause(context)
            ACTION_NEXT -> MusicPlayerController.skipNext(context)
        }
        if (intent.action in listOf(ACTION_PREV, ACTION_PLAY_PAUSE, ACTION_NEXT)) {
            WidgetUpdater.refreshAll(context)
        }
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val state = MusicPlayerController.state.value
        val snapshot = AreeLocalStore(context).load()
        val wp = snapshot.preferences.widgetPrefs
        val textCol = WidgetUpdater.safeColor(wp.textHex, Color.WHITE)
        val accentCol = WidgetUpdater.safeColor(wp.accentHex, Color.parseColor("#F48FB1"))

        fun btnPi(action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
            context, code,
            Intent(context, MusicWidgetProvider::class.java).apply { this.action = action },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_music).apply {
                setTextViewText(R.id.widget_music_title, state.currentTrack?.title ?: context.getString(R.string.widget_music_idle))
                setTextViewText(R.id.widget_music_artist, state.currentTrack?.artist ?: "Aree")
                setTextColor(R.id.widget_music_title, textCol)
                setTextColor(R.id.widget_music_artist, accentCol)
                setImageViewResource(
                    R.id.widget_music_play,
                    if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                )
                setOnClickPendingIntent(R.id.widget_music_root, WidgetUpdater.openAppPendingIntent(context))
                setOnClickPendingIntent(R.id.widget_music_prev, btnPi(ACTION_PREV, 201))
                setOnClickPendingIntent(R.id.widget_music_play, btnPi(ACTION_PLAY_PAUSE, 202))
                setOnClickPendingIntent(R.id.widget_music_next, btnPi(ACTION_NEXT, 203))
            }
            mgr.updateAppWidget(id, views)
        }
    }
}
