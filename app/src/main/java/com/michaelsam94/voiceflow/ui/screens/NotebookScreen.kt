package com.michaelsam94.voiceflow.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.michaelsam94.voiceflow.R
import com.michaelsam94.voiceflow.ai.NanoCapabilityStatus
import com.michaelsam94.voiceflow.data.local.NoteMode
import com.michaelsam94.voiceflow.data.local.RouterSettings
import com.michaelsam94.voiceflow.data.local.RoutingMode
import com.michaelsam94.voiceflow.data.local.VoiceNoteWithItems
import com.michaelsam94.voiceflow.ui.NoteFilter
import com.michaelsam94.voiceflow.ui.components.EngineProvenanceBadge
import com.michaelsam94.voiceflow.ui.components.RuledPaperCard
import com.michaelsam94.voiceflow.ui.theme.LocalInkVoiceColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotebookScreen(
    notes: List<VoiceNoteWithItems>,
    searchQuery: String,
    activeFilter: NoteFilter,
    routerSettings: RouterSettings,
    nanoStatus: NanoCapabilityStatus,
    onSearchChange: (String) -> Unit,
    onFilterChange: (NoteFilter) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenEngineSettings: () -> Unit,
    onTrySample: (NoteMode, String) -> Unit,
    onOpenCapture: (NoteMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalInkVoiceColors.current
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "masthead") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "VoiceFlow",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Local Voice Notebook",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                EngineStatusPill(
                    routerSettings = routerSettings,
                    nanoStatus = nanoStatus,
                    onClick = onOpenEngineSettings
                )
            }
        }

        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search transcripts, expenses, tasks…") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = "Search notebook")
                },
                trailingIcon = {
                    AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("clear_search_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = semantic.hairlineBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notebook_search_input")
            )
        }

        item(key = "filter_row") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoteFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (notes.isEmpty()) {
            item(key = "empty_state") {
                EmptyNotebookCard(
                    hasQuery = searchQuery.isNotBlank(),
                    onTrySample = onTrySample,
                    onOpenCapture = onOpenCapture
                )
            }
        } else {
            items(notes, key = { it.note.id }) { item ->
                VoiceNoteEntryCard(
                    item = item,
                    formattedDate = dateFmt.format(Date(item.note.createdAt)),
                    onClick = { onOpenNote(item.note.id) }
                )
            }
        }
    }
}

@Composable
private fun EngineStatusPill(
    routerSettings: RouterSettings,
    nanoStatus: NanoCapabilityStatus,
    onClick: () -> Unit
) {
    val semantic = LocalInkVoiceColors.current
    val (label, bg, fg, icon) = when {
        routerSettings.routingMode == RoutingMode.STRICT_ON_DEVICE -> Quadruple(
            "Offline Shield",
            semantic.sageContainer,
            semantic.onSageContainer,
            Icons.Filled.Shield
        )
        nanoStatus is NanoCapabilityStatus.Available &&
            routerSettings.routingMode == RoutingMode.HYBRID_LOCAL_FIRST -> Quadruple(
            "Nano Ready",
            semantic.sageContainer,
            semantic.onSageContainer,
            Icons.Filled.Memory
        )
        else -> Quadruple(
            "Hybrid Router",
            semantic.ochreContainer,
            semantic.ochreAccent,
            Icons.Outlined.AutoAwesome
        )
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, semantic.hairlineBorder),
        modifier = Modifier.testTag("engine_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceNoteEntryCard(
    item: VoiceNoteWithItems,
    formattedDate: String,
    onClick: () -> Unit
) {
    val semantic = LocalInkVoiceColors.current
    val note = item.note
    val accentColor = if (note.mode == NoteMode.MEETING_SUMMARY) {
        semantic.indigoAccent
    } else {
        MaterialTheme.colorScheme.primary
    }

    RuledPaperCard(
        onClick = onClick,
        accentBarColor = accentColor,
        modifier = Modifier.testTag("note_card_${note.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (note.mode == NoteMode.MEETING_SUMMARY) "MEETING BRIEF" else "VOICE LOG",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = note.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val previewText = note.summaryOverview.ifBlank { note.transcript }
        if (previewText.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = previewText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EngineProvenanceBadge(engine = note.aiEngineUsed)

            if (item.expenses.isNotEmpty()) {
                CountChip(
                    icon = Icons.Filled.AttachMoney,
                    text = "${item.expenses.size} Expense${if (item.expenses.size > 1) "s" else ""}",
                    bg = semantic.ochreContainer,
                    fg = semantic.ochreAccent
                )
            }
            if (item.tasks.isNotEmpty()) {
                CountChip(
                    icon = Icons.Filled.CheckCircle,
                    text = "${item.tasks.size} Task${if (item.tasks.size > 1) "s" else ""}",
                    bg = semantic.sageContainer,
                    fg = semantic.onSageContainer
                )
            }
            if (item.events.isNotEmpty()) {
                CountChip(
                    icon = Icons.Filled.Event,
                    text = "${item.events.size} Event${if (item.events.size > 1) "s" else ""}",
                    bg = semantic.indigoContainer,
                    fg = semantic.onIndigoContainer
                )
            }
        }
    }
}

@Composable
private fun CountChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color
) {
    Surface(shape = CircleShape, color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyNotebookCard(
    hasQuery: Boolean,
    onTrySample: (NoteMode, String) -> Unit,
    onOpenCapture: (NoteMode) -> Unit
) {
    RuledPaperCard(modifier = Modifier.testTag("empty_notebook_card")) {
        Image(
            painter = painterResource(id = R.drawable.img_notebook_empty),
            contentDescription = "Open notebook with fountain pen and microphone illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(MaterialTheme.shapes.small)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (hasQuery) "No matching entries" else "Your ink notebook is ready",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasQuery) {
                "Try clearing your search or switching note filters."
            } else {
                "Speak naturally for 10 seconds to log expenses, reminders, and meetings—or record a full brain dump."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasQuery) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "QUICK-TRY PROMPTS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        onTrySample(
                            NoteMode.QUICK_LOG,
                            "Spent 150 on lunch with Ahmed, remind me to send him the invoice tomorrow at 10 AM."
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Lunch & Invoice Log") },
                    modifier = Modifier.testTag("sample_quick_log_chip")
                )
                AssistChip(
                    onClick = {
                        onTrySample(
                            NoteMode.MEETING_SUMMARY,
                            "Weekly product sync with Maya and Tariq. We decided to ship the offline mode first on Thursday. Maya will finalize the onboarding copy by Tuesday, and I need to review the budget of 420 dollars for cloud testing."
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Product Sync Brain Dump") },
                    modifier = Modifier.testTag("sample_meeting_chip")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { onOpenCapture(NoteMode.QUICK_LOG) },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("empty_start_quick_log")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Dictate Log",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Surface(
                    onClick = { onOpenCapture(NoteMode.MEETING_SUMMARY) },
                    shape = MaterialTheme.shapes.small,
                    color = LocalInkVoiceColors.current.indigoContainer,
                    modifier = Modifier.testTag("empty_start_meeting")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = LocalInkVoiceColors.current.onIndigoContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Record Meeting",
                            style = MaterialTheme.typography.labelLarge,
                            color = LocalInkVoiceColors.current.onIndigoContainer
                        )
                    }
                }
            }
        }
    }
}
