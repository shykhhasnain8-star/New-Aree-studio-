package com.example.music

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.audiofx.Equalizer
import android.os.Build
import com.example.data.MusicTrack
import com.example.security.VaultCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class RepeatPlayMode { OFF, ALL, ONE }

data class MusicPlayerState(
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: RepeatPlayMode = RepeatPlayMode.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val eqPresets: List<String> = emptyList(),
    val selectedEqPreset: Int = 0
) {
    val currentTrack: MusicTrack? get() = queue.getOrNull(currentIndex)
}

object MusicPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null
    private var onTrackPlayed: ((String) -> Unit)? = null

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    fun setOnTrackPlayedCallback(cb: (String) -> Unit) {
        onTrackPlayed = cb
    }

    fun playTrack(context: Context, track: MusicTrack, fullQueue: List<MusicTrack>) {
        val queue = if (fullQueue.isEmpty()) listOf(track) else fullQueue
        val idx = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _state.value = _state.value.copy(queue = queue, currentIndex = idx)
        startCurrentTrack(context)
    }

    private fun startCurrentTrack(context: Context) {
        val appContext = context.applicationContext
        val track = _state.value.currentTrack ?: return
        val file = File(VaultCrypto.musicDir(appContext), track.fileName)
        if (!file.exists()) return

        releasePlayer()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    player.start()
                    setupEqualizer(player.audioSessionId)
                    _state.value = _state.value.copy(
                        isPlaying = true,
                        durationMs = player.duration.toLong().coerceAtLeast(track.durationMs),
                        positionMs = 0L
                    )
                    onTrackPlayed?.invoke(track.id)
                    startTicker()
                    notifyService(appContext)
                }
                setOnCompletionListener {
                    handleCompletion(appContext)
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            _state.value = _state.value.copy(isPlaying = false)
        }
    }

    private fun setupEqualizer(audioSessionId: Int) {
        try {
            equalizer?.release()
            val eq = Equalizer(0, audioSessionId).apply { enabled = true }
            val count = eq.numberOfPresets.toInt()
            val names = (0 until count).map { eq.getPresetName(it.toShort()) }
            equalizer = eq
            _state.value = _state.value.copy(eqPresets = names)
        } catch (_: Exception) {
            _state.value = _state.value.copy(eqPresets = emptyList())
        }
    }

    fun selectEqPreset(index: Int) {
        try {
            equalizer?.usePreset(index.toShort())
            _state.value = _state.value.copy(selectedEqPreset = index)
        } catch (_: Exception) {
        }
    }

    fun togglePlayPause(context: Context) {
        val mp = mediaPlayer
        if (mp == null) {
            if (_state.value.currentTrack != null) startCurrentTrack(context)
            return
        }
        try {
            if (mp.isPlaying) {
                mp.pause()
                _state.value = _state.value.copy(isPlaying = false)
            } else {
                mp.start()
                _state.value = _state.value.copy(isPlaying = true)
                startTicker()
            }
            notifyService(context.applicationContext)
        } catch (_: Exception) {
        }
    }

    fun skipNext(context: Context) {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val nextIdx = if (cur.shuffle && cur.queue.size > 1) {
            cur.queue.indices.filter { it != cur.currentIndex }.random()
        } else {
            (cur.currentIndex + 1) % cur.queue.size
        }
        _state.value = cur.copy(currentIndex = nextIdx)
        startCurrentTrack(context)
    }

    fun skipPrevious(context: Context) {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val prevIdx = if (cur.currentIndex - 1 < 0) cur.queue.lastIndex else cur.currentIndex - 1
        _state.value = cur.copy(currentIndex = prevIdx)
        startCurrentTrack(context)
    }

    fun seekTo(ms: Long) {
        try {
            mediaPlayer?.seekTo(ms.toInt().coerceAtLeast(0))
            _state.value = _state.value.copy(positionMs = ms.coerceAtLeast(0L))
        } catch (_: Exception) {
        }
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(shuffle = !_state.value.shuffle)
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            RepeatPlayMode.OFF -> RepeatPlayMode.ALL
            RepeatPlayMode.ALL -> RepeatPlayMode.ONE
            RepeatPlayMode.ONE -> RepeatPlayMode.OFF
        }
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun startSleepTimer(context: Context, minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.value = _state.value.copy(sleepTimerRemainingSec = 0)
            return
        }
        val appContext = context.applicationContext
        var remaining = minutes * 60
        _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
        sleepJob = scope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
            }
            stopPlayback()
            notifyService(appContext, stop = true)
        }
    }

    fun stopPlayback() {
        releasePlayer()
        sleepJob?.cancel()
        _state.value = _state.value.copy(isPlaying = false, positionMs = 0L, sleepTimerRemainingSec = 0)
    }

    private fun handleCompletion(context: Context) {
        val cur = _state.value
        when {
            cur.repeatMode == RepeatPlayMode.ONE -> startCurrentTrack(context)
            cur.shuffle && cur.queue.size > 1 -> skipNext(context)
            cur.currentIndex + 1 < cur.queue.size -> skipNext(context)
            cur.repeatMode == RepeatPlayMode.ALL && cur.queue.isNotEmpty() -> {
                _state.value = cur.copy(currentIndex = 0)
                startCurrentTrack(context)
            }
            else -> _state.value = cur.copy(isPlaying = false, positionMs = cur.durationMs)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.isPlaying) {
                val pos = try { mediaPlayer?.currentPosition?.toLong() ?: 0L } catch (_: Exception) { 0L }
                _state.value = _state.value.copy(positionMs = pos)
                delay(500L)
            }
        }
    }

    private fun releasePlayer() {
        tickerJob?.cancel()
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun notifyService(context: Context, stop: Boolean = false) {
        val intent = Intent(context, MusicPlaybackService::class.java).apply {
            action = if (stop) MusicPlaybackService.ACTION_STOP else MusicPlaybackService.ACTION_START_UPDATE
        }
        try {
            if (stop) {
                context.stopService(intent)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
        }
    }
}
