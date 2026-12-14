package com.michaelsam94.voiceflow.ui.screens

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.michaelsam94.voiceflow.audio.AudioPlaybackState
import com.michaelsam94.voiceflow.data.local.CalendarEventEntity
import com.michaelsam94.voiceflow.data.local.NotebookRepository
import com.michaelsam94.voiceflow.data.local.TaskEntity
import com.michaelsam94.voiceflow.data.local.VoiceNoteEntity
import com.michaelsam94.voiceflow.data.local.VoiceNoteWithItems
import com.michaelsam94.voiceflow.ui.components.AudioPlaybackStrip
import com.michaelsam94.voiceflow.ui.components.EngineProvenanceBadge
import com.michaelsam94.voiceflow.ui.components.RuledPaperCard
import com.michaelsam94.voiceflow.ui.theme.LocalInkVoiceColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
    noteWithItems: VoiceNoteWithItems?,
    playbackState: AudioPlaybackState,
    isReprocessing: Boolean,
    onBack: () -> Unit,
    onToggleAudio: (String) -> Unit,
    onSeekAudio: (Int) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onReprocess: (Long) -> Unit,
    onDeleteNote: (VoiceNoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalInkVoiceColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Entry Folio", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to notebook"
                        )
                    }
                },
                actions = {
                    if (noteWithItems != null) {
                        IconButton(
                            onClick = { onReprocess(noteWithItems.note.id) },
                            enabled = !isReprocessing,
                            modifier = Modifier.testTag("detail_reprocess_button")
                        ) {
                            if (isReprocessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = "Re-structure with AI Router"
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val md = NotebookRepository.formatNoteAsMarkdown(noteWithItems)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, noteWithItems.note.title)
                                    putExtra(Intent.EXTRA_TEXT, md)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Note"))
                            },
                            modifier = Modifier.testTag("detail_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share note")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete note",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (noteWithItems == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Note not found.", style = MaterialTheme.typography.bodyLarge)
            }
            return@Scaffold
        }

        val note = noteWithItems.note
        val bullets = remember(note.summaryBulletsJson) {
            NotebookRepository.decodeStringList(note.summaryBulletsJson)
        }
        val decisions = remember(note.decisionsJson) {
            NotebookRepository.decodeStringList(note.decisionsJson)
        }
        val tags = remember(note.tagsJson) {
            NotebookRepository.decodeStringList(note.tagsJson)
        }
        val dateText = remember(note.createdAt) {
            SimpleDateFormat("EEE, MMM d, yyyy • HH:mm", Locale.getDefault())
                .format(Date(note.createdAt))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EngineProvenanceBadge(engine = note.aiEngineUsed)
                        tags.forEach { tag ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!note.audioFilePath.isNullOrBlank() && File(note.audioFilePath).exists()) {
                item {
                    AudioPlaybackStrip(
                        filePath = note.audioFilePath,
                        playbackState = playbackState,
                        onTogglePlay = onToggleAudio,
                        onSeek = onSeekAudio
                    )
                }
            }

            if (note.summaryOverview.isNotBlank() || bullets.isNotEmpty() || decisions.isNotEmpty()) {
                item {
                    RuledPaperCard(accentBarColor = MaterialTheme.colorScheme.primary) {
                        Text(
                            text = "SUMMARY & TAKEAWAYS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (note.summaryOverview.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = note.summaryOverview,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        if (bullets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            bullets.forEach { bullet ->
                                Row(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("•", color = MaterialTheme.colorScheme.primary)
                                    Text(bullet, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        if (decisions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "DECISIONS",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.indigoAccent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            decisions.forEach { decision ->
                                Text(
                                    text = "✓ $decision",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (noteWithItems.expenses.isNotEmpty()) {
                item {
                    RuledPaperCard(accentBarColor = semantic.ochreAccent) {
                        Text(
                            text = "EXTRACTED EXPENSES",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.ochreAccent
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        noteWithItems.expenses.forEach { expense ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.AttachMoney,
                                        contentDescription = null,
                                        tint = semantic.ochreAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            expense.merchantOrDescription,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            expense.category,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "${expense.currency} ${String.format(Locale.US, "%.2f", expense.amount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.ochreAccent
                                )
                            }
                        }
                    }
                }
            }

            if (noteWithItems.tasks.isNotEmpty()) {
                item {
                    RuledPaperCard(accentBarColor = semantic.sageAccent) {
                        Text(
                            text = "ACTION ITEMS",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.sageAccent
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        noteWithItems.tasks.forEach { task ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.isCompleted,
                                    onCheckedChange = { onToggleTask(task) },
                                    modifier = Modifier.testTag("detail_task_check_${task.id}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                                    )
                                    if (task.dueDateLabel.isNotBlank()) {
                                        Text(
                                            text = "Due: ${task.dueDateLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (noteWithItems.events.isNotEmpty()) {
                item {
                    RuledPaperCard(accentBarColor = semantic.indigoAccent) {
                        Text(
                            text = "SCHEDULED EVENTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.indigoAccent
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        noteWithItems.events.forEach { event ->
                            EventDetailRow(event = event)
                        }
                    }
                }
            }

            item {
                RuledPaperCard {
                    Text(
                        text = "VERBATIM TRANSCRIPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = note.transcript.ifBlank { "No text transcript captured for this recording." },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showDeleteConfirm && noteWithItems != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete voice note?") },
            text = { Text("This removes the transcript, local audio tape, and any linked items from your device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteNote(noteWithItems.note)
                    },
                    modifier = Modifier.testTag("confirm_delete_note_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EventDetailRow(event: CalendarEventEntity) {
    val context = LocalContext.current
    val semantic = LocalInkVoiceColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(event.title, style = MaterialTheme.typography.titleSmall)
        Text(
            text = event.dateTimeLabel,
            style = MaterialTheme.typography.labelMedium,
            color = semantic.indigoAccent
        )
        if (event.participants.isNotBlank()) {
            Text(
                text = "With: ${event.participants}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        OutlinedButton(
            onClick = {
                val calIntent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, event.title)
                    putExtra(
                        CalendarContract.Events.DESCRIPTION,
                        listOf(event.dateTimeLabel, event.participants, event.locationOrNotes)
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                    )
                }
                runCatching { context.startActivity(calIntent) }
            },
            modifier = Modifier.testTag("detail_add_calendar_${event.id}")
        ) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add to Calendar")
        }
    }
}
