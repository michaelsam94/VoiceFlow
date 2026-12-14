package com.michaelsam94.voiceflow.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.michaelsam94.voiceflow.audio.CaptureInputType
import com.michaelsam94.voiceflow.audio.VoiceCaptureState
import com.michaelsam94.voiceflow.data.local.NoteMode
import com.michaelsam94.voiceflow.ui.CapturePipelineUiState
import com.michaelsam94.voiceflow.ui.ReviewDraft
import com.michaelsam94.voiceflow.ui.components.EngineProvenanceBadge
import com.michaelsam94.voiceflow.ui.components.InkWaveformVisualizer
import com.michaelsam94.voiceflow.ui.components.RuledPaperCard
import com.michaelsam94.voiceflow.ui.components.formatDurationMs
import com.michaelsam94.voiceflow.ui.theme.LocalInkVoiceColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureBottomSheet(
    captureMode: NoteMode,
    inputType: CaptureInputType,
    captureState: VoiceCaptureState,
    pipelineState: CapturePipelineUiState,
    onDismiss: () -> Unit,
    onModeChange: (NoteMode) -> Unit,
    onInputTypeChange: (CaptureInputType) -> Unit,
    onStartCapture: () -> Unit,
    onStopCapture: () -> Unit,
    onTranscriptChange: (String) -> Unit,
    onProcess: () -> Unit,
    onUpdateDraft: ((ReviewDraft) -> ReviewDraft) -> Unit,
    onSaveDraft: () -> Unit,
    onSaveRaw: (String, String?, Long, NoteMode) -> Unit,
    onSwitchHybridAndRetry: () -> Unit,
    onDownloadNano: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var micPermissionDenied by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            onStartCapture()
        } else {
            micPermissionDenied = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (pipelineState) {
                        is CapturePipelineUiState.Review -> "Review Extracted Items"
                        is CapturePipelineUiState.Processing -> "Structuring Voice Note"
                        else -> "Capture Voice Note"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("capture_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close capture sheet")
                }
            }

            when (pipelineState) {
                is CapturePipelineUiState.Processing -> {
                    RuledPaperCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = pipelineState.statusMessage,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Parsing structured expenses, tasks, events & summary…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is CapturePipelineUiState.Review -> {
                    ReviewDraftContent(
                        draft = pipelineState.draft,
                        onUpdateDraft = onUpdateDraft,
                        onSaveDraft = onSaveDraft
                    )
                }

                is CapturePipelineUiState.BlockedOffline -> {
                    RuledPaperCard(accentBarColor = MaterialTheme.colorScheme.primary) {
                        Text("Strict Offline Shield Active", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(pipelineState.reason, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (pipelineState.canDownloadNano) {
                                Button(
                                    onClick = onDownloadNano,
                                    modifier = Modifier.fillMaxWidth().testTag("blocked_download_nano")
                                ) {
                                    Text("Download On-Device Gemini Nano")
                                }
                            }
                            FilledTonalButton(
                                onClick = onSwitchHybridAndRetry,
                                modifier = Modifier.fillMaxWidth().testTag("blocked_switch_hybrid")
                            ) {
                                Text("Use Smart Hybrid Cloud Fallback")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveRaw(
                                        pipelineState.transcript,
                                        pipelineState.audioFilePath,
                                        pipelineState.durationMs,
                                        pipelineState.mode
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("blocked_save_raw")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Raw Note Locally")
                            }
                        }
                    }
                }

                is CapturePipelineUiState.Error -> {
                    RuledPaperCard(accentBarColor = MaterialTheme.colorScheme.error) {
                        Text("Could Not Structure Yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(pipelineState.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onProcess,
                                modifier = Modifier.weight(1f).testTag("capture_retry_button")
                            ) {
                                Text("Retry")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveRaw(
                                        pipelineState.transcript,
                                        pipelineState.audioFilePath,
                                        pipelineState.durationMs,
                                        pipelineState.mode
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("capture_save_raw_button")
                            ) {
                                Text("Save Raw")
                            }
                        }
                    }
                }

                CapturePipelineUiState.Idle -> {
                    // Mode selector: Quick Log vs Meeting Summary
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        NoteMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = captureMode == mode,
                                onClick = { onModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = NoteMode.entries.size
                                ),
                                modifier = Modifier.testTag("capture_mode_${mode.name.lowercase()}")
                            ) {
                                Text(if (mode == NoteMode.QUICK_LOG) "Quick Log" else "Meeting / Dump")
                            }
                        }
                    }

                    // Input type switch: Live Dictation vs Local Audio Tape
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InputTypePill(
                            label = "Live Dictation",
                            icon = Icons.Filled.Mic,
                            selected = inputType == CaptureInputType.LIVE_DICTATION,
                            onClick = { onInputTypeChange(CaptureInputType.LIVE_DICTATION) },
                            modifier = Modifier.weight(1f).testTag("input_type_dictation")
                        )
                        InputTypePill(
                            label = "Audio Tape (.m4a)",
                            icon = Icons.Filled.GraphicEq,
                            selected = inputType == CaptureInputType.AUDIO_TAPE,
                            onClick = { onInputTypeChange(CaptureInputType.AUDIO_TAPE) },
                            modifier = Modifier.weight(1f).testTag("input_type_tape")
                        )
                    }

                    if (micPermissionDenied) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = "Microphone permission was denied. Grant mic access in system settings or type/paste your voice note below.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    RuledPaperCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = captureState.statusHint.ifBlank {
                                    if (inputType == CaptureInputType.LIVE_DICTATION) {
                                        "Tap record to dictate offline or edit text below"
                                    } else {
                                        "Records local .m4a audio tape on your device"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatDurationMs(captureState.elapsedMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (captureState.isRecording) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        InkWaveformVisualizer(
                            isRecording = captureState.isRecording,
                            amplitude = captureState.amplitude
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Button(
                                onClick = {
                                    if (captureState.isRecording) {
                                        onStopCapture()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            onStartCapture()
                                        } else {
                                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("capture_record_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (captureState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = if (captureState.isRecording) "Stop recording" else "Start recording"
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (captureState.isRecording) "Stop Recording" else "Start Recording")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = captureState.combinedTranscript,
                        onValueChange = onTranscriptChange,
                        label = { Text("Transcript / Voice Note Text") },
                        placeholder = {
                            Text("e.g. Spent 150 on lunch with Ahmed, remind me to send him the invoice tomorrow")
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capture_transcript_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveRaw(
                                    captureState.combinedTranscript,
                                    captureState.activeAudioPath,
                                    captureState.elapsedMs,
                                    captureMode
                                )
                            },
                            enabled = captureState.combinedTranscript.isNotBlank() ||
                                !captureState.activeAudioPath.isNullOrBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("capture_save_raw_direct_button")
                        ) {
                            Text("Save Raw")
                        }
                        Button(
                            onClick = onProcess,
                            enabled = captureState.combinedTranscript.isNotBlank() ||
                                !captureState.activeAudioPath.isNullOrBlank(),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(50.dp)
                                .testTag("capture_structure_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Structure Note")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun InputTypePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalInkVoiceColors.current
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else semantic.hairlineBorder
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReviewDraftContent(
    draft: ReviewDraft,
    onUpdateDraft: ((ReviewDraft) -> ReviewDraft) -> Unit,
    onSaveDraft: () -> Unit
) {
    val semantic = LocalInkVoiceColors.current

    EngineProvenanceBadge(engine = draft.engineUsed)

    OutlinedTextField(
        value = draft.title,
        onValueChange = { updated -> onUpdateDraft { it.copy(title = updated) } },
        label = { Text("Entry Title") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_title_input")
    )

    if (draft.overview.isNotBlank() || draft.bullets.isNotEmpty()) {
        RuledPaperCard(accentBarColor = MaterialTheme.colorScheme.primary) {
            Text("SUMMARY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            if (draft.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(draft.overview, style = MaterialTheme.typography.bodyMedium)
            }
            draft.bullets.forEach { bullet ->
                Text("• $bullet", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }

    if (draft.expenses.isNotEmpty()) {
        RuledPaperCard(accentBarColor = semantic.ochreAccent) {
            Text("EXPENSES (${draft.expenses.size})", style = MaterialTheme.typography.labelSmall, color = semantic.ochreAccent)
            Spacer(modifier = Modifier.height(6.dp))
            draft.expenses.forEachIndexed { idx, exp ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${exp.currency} ${String.format(Locale.US, "%.2f", exp.amount)} — ${exp.merchantOrDescription} (${exp.category})",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            onUpdateDraft { d ->
                                d.copy(expenses = d.expenses.filterIndexed { i, _ -> i != idx })
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove expense")
                    }
                }
            }
        }
    }

    if (draft.tasks.isNotEmpty()) {
        RuledPaperCard(accentBarColor = semantic.sageAccent) {
            Text("TASKS (${draft.tasks.size})", style = MaterialTheme.typography.labelSmall, color = semantic.sageAccent)
            Spacer(modifier = Modifier.height(6.dp))
            draft.tasks.forEachIndexed { idx, task ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.bodyMedium)
                        if (task.dueDateLabel.isNotBlank()) {
                            Text(
                                "Due: ${task.dueDateLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onUpdateDraft { d ->
                                d.copy(tasks = d.tasks.filterIndexed { i, _ -> i != idx })
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove task")
                    }
                }
            }
        }
    }

    if (draft.events.isNotEmpty()) {
        RuledPaperCard(accentBarColor = semantic.indigoAccent) {
            Text("EVENTS (${draft.events.size})", style = MaterialTheme.typography.labelSmall, color = semantic.indigoAccent)
            Spacer(modifier = Modifier.height(6.dp))
            draft.events.forEachIndexed { idx, ev ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            ev.dateTimeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.indigoAccent
                        )
                    }
                    IconButton(
                        onClick = {
                            onUpdateDraft { d ->
                                d.copy(events = d.events.filterIndexed { i, _ -> i != idx })
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove event")
                    }
                }
            }
        }
    }

    Button(
        onClick = onSaveDraft,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("save_reviewed_draft_button")
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Save to Notebook")
    }
}
