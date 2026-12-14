package com.michaelsam94.voiceflow.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.michaelsam94.voiceflow.data.local.AiEngineUsed
import com.michaelsam94.voiceflow.data.local.NoteMode
import com.michaelsam94.voiceflow.data.local.RouterSettings
import com.michaelsam94.voiceflow.data.local.RoutingMode
import com.michaelsam94.voiceflow.data.local.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "SmartHybridAiRouter"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024
private const val MAX_NANO_WORDS = 2600

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class DraftExpense(
    val amount: Double,
    val currency: String,
    val category: String,
    val merchantOrDescription: String
)

data class DraftTask(
    val title: String,
    val dueDateLabel: String,
    val priority: TaskPriority
)

data class DraftEvent(
    val title: String,
    val dateTimeLabel: String,
    val participants: String,
    val locationOrNotes: String
)

data class ExtractionResult(
    val title: String,
    val transcript: String,
    val overview: String,
    val bullets: List<String>,
    val decisions: List<String>,
    val tags: List<String>,
    val expenses: List<DraftExpense>,
    val tasks: List<DraftTask>,
    val events: List<DraftEvent>,
    val engineUsed: AiEngineUsed
)

sealed interface RouterOutcome {
    data class Success(val result: ExtractionResult) : RouterOutcome
    data class BlockedOfflineOnly(val reason: String, val canDownloadNano: Boolean) : RouterOutcome
    data class Failure(val message: String) : RouterOutcome
}

class SmartHybridAiRouter(
    private val context: Context,
    private val nanoClient: OnDeviceNanoClient
) {

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short 3 to 7 word notebook entry title"),
            "transcript" to Schema.string(description = "Clean punctuated transcript text"),
            "overview" to Schema.string(description = "Concise 1 to 2 sentence summary"),
            "bullets" to Schema.array(
                items = Schema.string(),
                description = "Bulleted summary takeaways"
            ),
            "decisions" to Schema.array(
                items = Schema.string(),
                description = "Key decisions finalized"
            ),
            "tags" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 short lowercase topic tags"
            ),
            "expenses" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "amount" to Schema.double(description = "Monetary amount spent"),
                        "currency" to Schema.string(description = "Three-letter currency code"),
                        "category" to Schema.enumeration(
                            values = listOf("Food", "Transport", "Office", "Utilities", "Shopping", "Other"),
                            description = "Spending category"
                        ),
                        "description" to Schema.string(description = "Expense description or merchant")
                    )
                ),
                description = "Extracted spending entries"
            ),
            "tasks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Action item title"),
                        "dueDateLabel" to Schema.string(description = "Due date or time phrase"),
                        "priority" to Schema.enumeration(
                            values = listOf("HIGH", "NORMAL", "LOW"),
                            description = "Priority level"
                        )
                    ),
                    optionalProperties = listOf("dueDateLabel")
                ),
                description = "Extracted reminders and action items"
            ),
            "events" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Event or meeting title"),
                        "dateTimeLabel" to Schema.string(description = "Scheduled date and time"),
                        "participants" to Schema.string(description = "People attending"),
                        "notes" to Schema.string(description = "Location or extra context")
                    ),
                    optionalProperties = listOf("participants", "notes")
                ),
                description = "Scheduled meetings or calendar events"
            )
        ),
        optionalProperties = listOf("decisions", "tags")
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = extractionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryCloudModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCloudModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun processVoiceNote(
        transcript: String,
        audioFilePath: String?,
        mode: NoteMode,
        settings: RouterSettings,
        onStatusUpdate: (String) -> Unit
    ): RouterOutcome {
        val cleanTranscript = transcript.trim()
        val hasAudioFile = !audioFilePath.isNullOrBlank() && File(audioFilePath).exists()

        if (cleanTranscript.isBlank() && !hasAudioFile) {
            return RouterOutcome.Failure("No transcript or audio recording was captured.")
        }

        val wordCount = cleanTranscript.split(Regex("\\s+")).count { it.isNotBlank() }

        val shouldTryOnDevice = settings.routingMode != RoutingMode.CLOUD_PREFERRED &&
            cleanTranscript.isNotBlank() &&
            wordCount <= MAX_NANO_WORDS

        if (shouldTryOnDevice) {
            onStatusUpdate("Checking on-device Gemini Nano…")
            when (val status = nanoClient.checkCapability()) {
                NanoCapabilityStatus.Available -> {
                    onStatusUpdate("Structuring locally with Gemini Nano…")
                    try {
                        val nanoPrompt = buildOnDevicePrompt(cleanTranscript, mode, settings.defaultCurrency)
                        val rawOutput = nanoClient.generateText(nanoPrompt)
                        val parsed = parseJsonStringToResult(
                            rawJson = extractBalancedJson(rawOutput),
                            fallbackTranscript = cleanTranscript,
                            defaultCurrency = settings.defaultCurrency,
                            engineUsed = AiEngineUsed.ON_DEVICE_NANO
                        )
                        if (parsed != null) {
                            return RouterOutcome.Success(parsed)
                        }
                        Log.w(TAG, "Gemini Nano returned unparseable JSON; checking fallback options.")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "On-device Gemini Nano failed; evaluating fallback", e)
                    }
                }
                NanoCapabilityStatus.Downloadable -> {
                    if (settings.routingMode == RoutingMode.STRICT_ON_DEVICE) {
                        return RouterOutcome.BlockedOfflineOnly(
                            reason = "On-device Gemini Nano is supported on this phone but needs a one-time system download.",
                            canDownloadNano = true
                        )
                    }
                }
                is NanoCapabilityStatus.Downloading -> {
                    if (settings.routingMode == RoutingMode.STRICT_ON_DEVICE) {
                        return RouterOutcome.BlockedOfflineOnly(
                            reason = "Gemini Nano is currently downloading in the background.",
                            canDownloadNano = false
                        )
                    }
                }
                is NanoCapabilityStatus.Unavailable, NanoCapabilityStatus.Checking -> {
                    if (settings.routingMode == RoutingMode.STRICT_ON_DEVICE) {
                        val reason = (status as? NanoCapabilityStatus.Unavailable)?.reason
                            ?: "On-device Gemini Nano is unavailable on this device."
                        return RouterOutcome.BlockedOfflineOnly(
                            reason = reason,
                            canDownloadNano = false
                        )
                    }
                }
            }
        } else if (settings.routingMode == RoutingMode.STRICT_ON_DEVICE) {
            val reason = if (cleanTranscript.isBlank()) {
                "Strict Offline Shield cannot transcribe raw .m4a audio without Live Dictation text on this device."
            } else {
                "Transcript exceeds the 4,000-token on-device Gemini Nano context limit."
            }
            return RouterOutcome.BlockedOfflineOnly(reason = reason, canDownloadNano = false)
        }

        if (!isNetworkAvailable()) {
            return RouterOutcome.Failure(
                "Offline right now and on-device Gemini Nano is unavailable. Save the raw note locally and process when back online."
            )
        }

        return runCloudExtraction(
            transcript = cleanTranscript,
            audioFilePath = audioFilePath,
            mode = mode,
            defaultCurrency = settings.defaultCurrency,
            onStatusUpdate = onStatusUpdate
        )
    }

    private suspend fun runCloudExtraction(
        transcript: String,
        audioFilePath: String?,
        mode: NoteMode,
        defaultCurrency: String,
        onStatusUpdate: (String) -> Unit
    ): RouterOutcome {
        val promptText = buildCloudPrompt(transcript, mode, defaultCurrency)
        val audioBytes: ByteArray? = if (transcript.isBlank() && !audioFilePath.isNullOrBlank()) {
            val file = File(audioFilePath)
            if (file.exists() && file.length() in 1..MAX_INLINE_AUDIO_BYTES) {
                file.readBytes()
            } else {
                null
            }
        } else {
            null
        }

        if (transcript.isBlank() && audioBytes == null) {
            return RouterOutcome.Failure("Audio recording is missing or exceeds 18 MB inline limit.")
        }

        val inputContent = content {
            if (audioBytes != null) {
                inlineData(audioBytes, "audio/mp4")
            }
            text(promptText)
        }

        return try {
            onStatusUpdate("Routing to Hybrid Cloud (Gemini 4)…")
            val (jsonString, usedEngine) = runWithFallback(
                onFallback = { onStatusUpdate("Switching to fast Gemini Flash-Lite fallback…") }
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return RouterOutcome.Failure("AI model returned an empty response.")
            }

            val parsed = parseJsonStringToResult(
                rawJson = jsonString,
                fallbackTranscript = transcript,
                defaultCurrency = defaultCurrency,
                engineUsed = usedEngine
            ) ?: return RouterOutcome.Failure("Could not parse structured fields from AI response.")

            RouterOutcome.Success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Hybrid cloud extraction timed out after fallback", e)
            RouterOutcome.Failure("Request timed out. You can save the raw note locally and retry later.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Hybrid cloud extraction failed", e)
            RouterOutcome.Failure(e.localizedMessage ?: "Cloud AI extraction failed.")
        }
    }

    private suspend fun runWithFallback(
        onFallback: () -> Unit,
        block: suspend (GenerativeModel) -> String
    ): Pair<String, AiEngineUsed> {
        try {
            val primaryOutput = withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryCloudModel) }
            return primaryOutput to AiEngineUsed.CLOUD_HYDROGEN
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        onFallback()
        val fallbackOutput = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackCloudModel) }
        return fallbackOutput to AiEngineUsed.CLOUD_FLASH_LITE
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildCloudPrompt(transcript: String, mode: NoteMode, defaultCurrency: String): String {
        val guidance = if (mode == NoteMode.QUICK_LOG) {
            "Split the spoken memo into expenses, tasks/reminders, and calendar events, plus a brief overview."
        } else {
            "Summarize this meeting or brain dump with a title, executive overview, bulleted key takeaways, decisions, and follow-up tasks or events."
        }
        val sourceText = if (transcript.isNotBlank()) {
            "Transcript: $transcript"
        } else {
            "Transcribe the attached audio recording into the transcript field and extract all structured items."
        }
        return "Role: VoiceFlow structured notebook parser. $guidance Default currency: $defaultCurrency. Use empty arrays when a section has no items. $sourceText"
    }

    private fun buildOnDevicePrompt(transcript: String, mode: NoteMode, defaultCurrency: String): String {
        val focus = if (mode == NoteMode.QUICK_LOG) {
            "Extract expenses, tasks, and events."
        } else {
            "Summarize into title, overview, bullets, decisions, and tasks."
        }
        return "Return ONLY valid JSON with keys title, transcript, overview, bullets, decisions, tags, expenses (amount, currency, category, description), tasks (title, dueDateLabel, priority HIGH|NORMAL|LOW), events (title, dateTimeLabel, participants, notes). Default currency: $defaultCurrency. $focus Input: $transcript"
    }

    private fun extractBalancedJson(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw
    }

    private fun parseJsonStringToResult(
        rawJson: String,
        fallbackTranscript: String,
        defaultCurrency: String,
        engineUsed: AiEngineUsed
    ): ExtractionResult? {
        return runCatching {
            val json = JSONObject(rawJson)
            val title = json.optString("title").ifBlank { "Voice Note" }
            val transcript = json.optString("transcript").ifBlank { fallbackTranscript }
            val overview = json.optString("overview")
            val bullets = json.optJSONArray("bullets").toStringList()
            val decisions = json.optJSONArray("decisions").toStringList()
            val tags = json.optJSONArray("tags").toStringList()

            val expensesArr = json.optJSONArray("expenses") ?: JSONArray()
            val expenses = (0 until expensesArr.length()).mapNotNull { i ->
                val obj = expensesArr.optJSONObject(i) ?: return@mapNotNull null
                val amount = obj.optDouble("amount", Double.NaN)
                if (amount.isNaN() || amount <= 0.0) return@mapNotNull null
                DraftExpense(
                    amount = amount,
                    currency = obj.optString("currency").ifBlank { defaultCurrency },
                    category = obj.optString("category").ifBlank { "Other" },
                    merchantOrDescription = obj.optString("description").ifBlank { "Voice Expense" }
                )
            }

            val tasksArr = json.optJSONArray("tasks") ?: JSONArray()
            val tasks = (0 until tasksArr.length()).mapNotNull { i ->
                val obj = tasksArr.optJSONObject(i) ?: return@mapNotNull null
                val taskTitle = obj.optString("title").trim()
                if (taskTitle.isBlank()) return@mapNotNull null
                val priorityStr = obj.optString("priority").uppercase()
                val priority = TaskPriority.entries.firstOrNull { it.name == priorityStr }
                    ?: TaskPriority.NORMAL
                DraftTask(
                    title = taskTitle,
                    dueDateLabel = obj.optString("dueDateLabel").trim(),
                    priority = priority
                )
            }

            val eventsArr = json.optJSONArray("events") ?: JSONArray()
            val events = (0 until eventsArr.length()).mapNotNull { i ->
                val obj = eventsArr.optJSONObject(i) ?: return@mapNotNull null
                val eventTitle = obj.optString("title").trim()
                if (eventTitle.isBlank()) return@mapNotNull null
                DraftEvent(
                    title = eventTitle,
                    dateTimeLabel = obj.optString("dateTimeLabel").ifBlank { "Upcoming" },
                    participants = obj.optString("participants").trim(),
                    locationOrNotes = obj.optString("notes").trim()
                )
            }

            ExtractionResult(
                title = title,
                transcript = transcript,
                overview = overview,
                bullets = bullets,
                decisions = decisions,
                tags = tags,
                expenses = expenses,
                tasks = tasks,
                events = events,
                engineUsed = engineUsed
            )
        }.onFailure { e ->
            Log.e(TAG, "Failed to parse JSON result", e)
        }.getOrNull()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { index ->
            optString(index).trim().takeIf { it.isNotBlank() }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
