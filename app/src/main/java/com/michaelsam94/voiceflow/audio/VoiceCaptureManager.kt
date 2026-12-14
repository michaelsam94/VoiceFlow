package com.michaelsam94.voiceflow.audio

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.min

private const val TAG = "VoiceCaptureManager"

enum class CaptureInputType {
    LIVE_DICTATION,
    AUDIO_TAPE
}

data class VoiceCaptureState(
    val isRecording: Boolean = false,
    val inputType: CaptureInputType = CaptureInputType.LIVE_DICTATION,
    val livePartialText: String = "",
    val committedText: String = "",
    val amplitude: Float = 0f,
    val elapsedMs: Long = 0L,
    val activeAudioPath: String? = null,
    val speechRecognitionAvailable: Boolean = true,
    val statusHint: String = ""
) {
    val combinedTranscript: String
        get() = listOf(committedText.trim(), livePartialText.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
}

class VoiceCaptureManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(
        VoiceCaptureState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceCaptureState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var timerJob: Job? = null
    private var restartJob: Job? = null
    private var continuousSession = false
    private var preferOfflineSpeech = true
    private var sessionStartMs = 0L

    fun startDictation(preferOffline: Boolean, continuous: Boolean, initialText: String = "") {
        stopAll()
        preferOfflineSpeech = preferOffline
        continuousSession = continuous

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                isRecording = false,
                speechRecognitionAvailable = false,
                committedText = initialText,
                statusHint = "On-device speech recognition service unavailable. Switched to Studio Audio Tape or type below."
            )
            return
        }

        sessionStartMs = System.currentTimeMillis()
        _state.value = VoiceCaptureState(
            isRecording = true,
            inputType = CaptureInputType.LIVE_DICTATION,
            committedText = initialText,
            livePartialText = "",
            amplitude = 0.08f,
            elapsedMs = 0L,
            speechRecognitionAvailable = true,
            statusHint = if (preferOffline) "Listening (offline-preferred)…" else "Listening…"
        )
        startTimer()
        launchRecognizer()
    }

    private fun launchRecognizer() {
        scope.launch(Dispatchers.Main) {
            try {
                speechRecognizer?.destroy()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(
                            statusHint = if (preferOfflineSpeech) "Listening offline…" else "Listening…"
                        )
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _state.value = _state.value.copy(amplitude = normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(amplitude = 0.05f)
                    }

                    override fun onError(error: Int) {
                        Log.w(TAG, "SpeechRecognizer error code: $error")
                        val current = _state.value
                        if (!current.isRecording) return

                        val shouldRetry = continuousSession && (
                            error == SpeechRecognizer.ERROR_NO_MATCH ||
                                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                            )
                        if (shouldRetry) {
                            scheduleRecognizerRestart()
                        } else if (error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                            error == SpeechRecognizer.ERROR_NETWORK ||
                            error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                        ) {
                            if (preferOfflineSpeech) {
                                preferOfflineSpeech = false
                                _state.value = current.copy(
                                    statusHint = "Offline pack missing; retrying standard speech…"
                                )
                                scheduleRecognizerRestart()
                            } else {
                                stopDictationInternal(
                                    "Speech recognition paused ($error). You can edit text or use Studio Audio Tape."
                                )
                            }
                        } else {
                            stopDictationInternal(
                                if (current.combinedTranscript.isNotBlank()) "Captured transcript."
                                else "No speech detected. Tap mic to retry or type below."
                            )
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val chunk = matches?.firstOrNull().orEmpty().trim()
                        val prev = _state.value
                        val updatedCommitted = listOf(prev.committedText.trim(), chunk)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        _state.value = prev.copy(
                            committedText = updatedCommitted,
                            livePartialText = ""
                        )
                        if (prev.isRecording && continuousSession) {
                            scheduleRecognizerRestart()
                        } else {
                            stopDictationInternal("Captured.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) {
                            _state.value = _state.value.copy(livePartialText = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    if (preferOfflineSpeech) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                stopDictationInternal("Speech recognition could not start: ${e.localizedMessage}")
            }
        }
    }

    private fun scheduleRecognizerRestart() {
        restartJob?.cancel()
        restartJob = scope.launch(Dispatchers.Main) {
            delay(250L)
            if (_state.value.isRecording && _state.value.inputType == CaptureInputType.LIVE_DICTATION) {
                launchRecognizer()
            }
        }
    }

    fun startAudioTapeRecording(initialText: String = "") {
        stopAll()
        val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }
        val outputFile = File(recordingsDir, "inkvoice_${System.currentTimeMillis()}.m4a")

        try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            sessionStartMs = System.currentTimeMillis()
            _state.value = VoiceCaptureState(
                isRecording = true,
                inputType = CaptureInputType.AUDIO_TAPE,
                committedText = initialText,
                amplitude = 0.1f,
                elapsedMs = 0L,
                activeAudioPath = outputFile.absolutePath,
                speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context),
                statusHint = "Recording local .m4a tape…"
            )
            startTimer(pollRecorderAmplitude = true)
        } catch (e: Exception) {
            Log.e(TAG, "MediaRecorder failed to start", e)
            runCatching { outputFile.delete() }
            _state.value = _state.value.copy(
                isRecording = false,
                activeAudioPath = null,
                statusHint = "Microphone recorder unavailable: ${e.localizedMessage}"
            )
        }
    }

    private fun startTimer(pollRecorderAmplitude: Boolean = false) {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (_state.value.isRecording) {
                val elapsed = System.currentTimeMillis() - sessionStartMs
                val amp = if (pollRecorderAmplitude) {
                    val raw = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    min(1f, (raw / 18000f).coerceAtLeast(0.06f))
                } else {
                    _state.value.amplitude
                }
                _state.value = _state.value.copy(
                    elapsedMs = elapsed,
                    amplitude = amp
                )
                delay(80L)
            }
        }
    }

    fun stopCapture(): VoiceCaptureState {
        return when (_state.value.inputType) {
            CaptureInputType.LIVE_DICTATION -> {
                stopDictationInternal("Ready to structure.")
                _state.value
            }
            CaptureInputType.AUDIO_TAPE -> {
                stopTapeInternal()
                _state.value
            }
        }
    }

    private fun stopDictationInternal(hint: String) {
        continuousSession = false
        restartJob?.cancel()
        timerJob?.cancel()
        scope.launch(Dispatchers.Main) {
            runCatching { speechRecognizer?.stopListening() }
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        val current = _state.value
        _state.value = current.copy(
            isRecording = false,
            committedText = current.combinedTranscript,
            livePartialText = "",
            amplitude = 0f,
            statusHint = hint
        )
    }

    private fun stopTapeInternal() {
        timerJob?.cancel()
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        mediaRecorder = null
        _state.value = _state.value.copy(
            isRecording = false,
            amplitude = 0f,
            statusHint = "Audio tape saved locally."
        )
    }

    fun updateManualText(text: String) {
        _state.value = _state.value.copy(
            committedText = text,
            livePartialText = ""
        )
    }

    fun clearSession() {
        stopAll()
        _state.value = VoiceCaptureState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    }

    fun stopAll() {
        continuousSession = false
        restartJob?.cancel()
        timerJob?.cancel()
        runCatching {
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        mediaRecorder = null
    }
}
