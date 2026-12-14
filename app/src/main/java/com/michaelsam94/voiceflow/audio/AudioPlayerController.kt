package com.michaelsam94.voiceflow.audio

import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "AudioPlayerController"

data class AudioPlaybackState(
    val activePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

class AudioPlayerController(private val scope: CoroutineScope) {

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var progressJob: Job? = null

    fun togglePlayPause(filePath: String) {
        val current = _state.value
        if (current.activePath == filePath && player != null) {
            val mp = player ?: return
            if (mp.isPlaying) {
                mp.pause()
                progressJob?.cancel()
                _state.value = current.copy(isPlaying = false, positionMs = mp.currentPosition)
            } else {
                mp.start()
                _state.value = current.copy(isPlaying = true)
                startProgressLoop()
            }
            return
        }

        stop()
        val file = File(filePath)
        if (!file.exists()) return

        try {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                setOnCompletionListener {
                    progressJob?.cancel()
                    _state.value = _state.value.copy(isPlaying = false, positionMs = 0)
                }
                start()
            }
            player = mp
            _state.value = AudioPlaybackState(
                activePath = filePath,
                isPlaying = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(1)
            )
            startProgressLoop()
        } catch (e: Exception) {
            Log.e(TAG, "Playback failed for $filePath", e)
            stop()
        }
    }

    fun seekTo(positionMs: Int) {
        val mp = player ?: return
        runCatching {
            mp.seekTo(positionMs)
            _state.value = _state.value.copy(positionMs = mp.currentPosition)
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (_state.value.isPlaying) {
                val mp = player ?: break
                _state.value = _state.value.copy(
                    positionMs = mp.currentPosition,
                    durationMs = mp.duration.coerceAtLeast(1)
                )
                delay(120L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _state.value = AudioPlaybackState()
    }
}
