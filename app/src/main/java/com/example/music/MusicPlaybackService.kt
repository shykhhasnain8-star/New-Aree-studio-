package com.example.music

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.widgets.WidgetUpdater

class MusicPlaybackService : Service() {
    companion object {
        const val CHANNEL_ID = "aree_music_playback"
        const val NOTIF_ID = 9402
        const val ACTION_START_UPDATE = "com.example.music.START_UPDATE"
        const val ACTION_PLAY_PAUSE = "com.example.music.PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.music.NEXT"
        const val ACTION_PREV = "com.example.music.PREV"
        const val ACTION_STOP = "com.example.music.STOP"
    }

    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        mediaSession = MediaSessionCompat(this, "AreeMusicSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = MusicPlayerController.togglePlayPause(this@MusicPlaybackService)
                override fun onPause() = MusicPlayerController.togglePlayPause(this@MusicPlaybackService)
                override fun onSkipToNext() = MusicPlayerController.skipNext(this@MusicPlaybackService)
                override fun onSkipToPrevious() = MusicPlayerController.skipPrevious(this@MusicPlaybackService)
                override fun onStop() = stopSelf()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> MusicPlayerController.togglePlayPause(this)
            ACTION_NEXT -> MusicPlayerController.skipNext(this)
            ACTION_PREV -> MusicPlayerController.skipPrevious(this)
            ACTION_STOP -> {
                MusicPlayerController.stopPlayback()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                WidgetUpdater.refreshAll(this)
                return START_NOT_STICKY
            }
        }
        val state = MusicPlayerController.state.value
        updateNotification(state.currentTrack?.title ?: "Aree Music", state.currentTrack?.artist ?: "", state.isPlaying)
        WidgetUpdater.refreshAll(this)
        return START_STICKY
    }

    private fun updateNotification(title: String, artist: String, isPlaying: Boolean) {
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                .build()
        )
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_STOP
                )
                .setState(
                    if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    MusicPlayerController.state.value.positionMs,
                    1f
                )
                .build()
        )

        val openPi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun servicePi(action: String, code: Int): PendingIntent = PendingIntent.getService(
            this, code,
            Intent(this, MusicPlaybackService::class.java).apply { this.action = action },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(artist.ifBlank { "Aree" })
            .setContentIntent(openPi)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", servicePi(ACTION_PREV, 1))
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                servicePi(ACTION_PLAY_PAUSE, 2)
            )
            .addAction(android.R.drawable.ic_media_next, "Next", servicePi(ACTION_NEXT, 3))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", servicePi(ACTION_STOP, 4))
            .setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()

        startForeground(NOTIF_ID, notif)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_music),
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        mediaSession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
