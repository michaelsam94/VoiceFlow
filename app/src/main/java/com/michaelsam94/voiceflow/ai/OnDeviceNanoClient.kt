package com.michaelsam94.voiceflow.ai

import android.os.Build
import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val TAG = "OnDeviceNanoClient"

sealed interface NanoCapabilityStatus {
    data object Checking : NanoCapabilityStatus
    data object Available : NanoCapabilityStatus
    data object Downloadable : NanoCapabilityStatus
    data class Downloading(val bytesDownloaded: Long) : NanoCapabilityStatus
    data class Unavailable(val reason: String) : NanoCapabilityStatus
}

class OnDeviceNanoClient {

    private var cachedModel: GenerativeModel? = null

    private fun getOrCreateModel(): GenerativeModel? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return cachedModel ?: runCatching {
            Generation.getClient().also { cachedModel = it }
        }.onFailure { e ->
            Log.w(TAG, "Unable to instantiate ML Kit GenAI client on this device", e)
        }.getOrNull()
    }

    suspend fun checkCapability(): NanoCapabilityStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return NanoCapabilityStatus.Unavailable("Requires Android 8.0 (API 26) or higher.")
        }
        val model = getOrCreateModel()
            ?: return NanoCapabilityStatus.Unavailable("AICore service is not present on this device.")

        return try {
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> NanoCapabilityStatus.Available
                FeatureStatus.DOWNLOADABLE -> NanoCapabilityStatus.Downloadable
                FeatureStatus.DOWNLOADING -> NanoCapabilityStatus.Downloading(0L)
                FeatureStatus.UNAVAILABLE ->
                    NanoCapabilityStatus.Unavailable("Gemini Nano is not supported on this hardware.")
                else ->
                    NanoCapabilityStatus.Unavailable("Unknown AICore status.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check AICore status", e)
            NanoCapabilityStatus.Unavailable(
                e.localizedMessage ?: "AICore is unavailable on this device."
            )
        }
    }

    fun downloadNanoModel(): Flow<NanoCapabilityStatus> = flow {
        val model = getOrCreateModel()
        if (model == null) {
            emit(NanoCapabilityStatus.Unavailable("AICore is not supported on this device."))
            return@flow
        }
        try {
            model.download().collect { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted ->
                        emit(NanoCapabilityStatus.Downloading(0L))
                    is DownloadStatus.DownloadProgress ->
                        emit(NanoCapabilityStatus.Downloading(status.totalBytesDownloaded))
                    DownloadStatus.DownloadCompleted ->
                        emit(NanoCapabilityStatus.Available)
                    is DownloadStatus.DownloadFailed ->
                        emit(
                            NanoCapabilityStatus.Unavailable(
                                status.e.localizedMessage ?: "Gemini Nano download failed."
                            )
                        )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Nano download threw exception", e)
            emit(
                NanoCapabilityStatus.Unavailable(
                    e.localizedMessage ?: "Gemini Nano download failed."
                )
            )
        }
    }

    suspend fun generateText(prompt: String): String {
        val model = getOrCreateModel()
            ?: throw IllegalStateException("On-device Gemini Nano is not available.")
        val request = generateContentRequest(TextPart(prompt)) {
            temperature = 0.2f
            maxOutputTokens = 768
        }
        val response = model.generateContent(request)
        return response.candidates.firstOrNull()?.text.orEmpty()
    }

    fun close() {
        runCatching { cachedModel?.close() }
        cachedModel = null
    }
}
