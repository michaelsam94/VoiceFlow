package com.michaelsam94.voiceflow.ui.screens

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.michaelsam94.voiceflow.data.local.CalendarEventEntity
import com.michaelsam94.voiceflow.data.local.ExpenseEntity
import com.michaelsam94.voiceflow.data.local.TaskEntity
import com.michaelsam94.voiceflow.data.local.TaskPriority
import com.michaelsam94.voiceflow.ui.components.RuledPaperCard
import com.michaelsam94.voiceflow.ui.theme.LocalInkVoiceColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LedgerTab(val label: String) {
    EXPENSES("Expenses"),
    TASKS("Tasks"),
    EVENTS("Events")
}

@Composable
fun LedgerScreen(
    expenses: List<ExpenseEntity>,
    tasks: List<TaskEntity>,
    events: List<CalendarEventEntity>,
    defaultCurrency: String,
    onToggleTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onAddTask: (String, String, TaskPriority) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onAddExpense: (Double, String, String, String) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onAddEvent: (String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(LedgerTab.EXPENSES) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Action Ledger", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Extracted expenses, tasks & schedule",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("ledger_manual_add_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LedgerTab.entries.forEachIndexed { index, tab ->
                val count = when (tab) {
                    LedgerTab.EXPENSES -> expenses.size
                    LedgerTab.TASKS -> tasks.count { !it.isCompleted }
                    LedgerTab.EVENTS -> events.size
                }
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = LedgerTab.entries.size
                    ),
                    modifier = Modifier.testTag("ledger_tab_${tab.name.lowercase()}")
                ) {
                    Text("${tab.label} ($count)", maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedTab) {
            LedgerTab.EXPENSES -> ExpensesLedgerList(
                expenses = expenses,
                defaultCurrency = defaultCurrency,
                onDelete = onDeleteExpense
            )
            LedgerTab.TASKS -> TasksLedgerList(
                tasks = tasks,
                onToggle = onToggleTask,
                onDelete = onDeleteTask
            )
            LedgerTab.EVENTS -> EventsLedgerList(
                events = events,
                onDelete = onDeleteEvent
            )
        }
    }

    if (showAddDialog) {
        ManualAddDialog(
            activeTab = selectedTab,
            defaultCurrency = defaultCurrency,
            onDismiss = { showAddDialog = false },
            onAddExpense = { amount, curr, cat, desc ->
                onAddExpense(amount, curr, cat, desc)
                showAddDialog = false
            },
            onAddTask = { title, due, prio ->
                onAddTask(title, due, prio)
                showAddDialog = false
            },
            onAddEvent = { title, dt, people, notes ->
                onAddEvent(title, dt, people, notes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ExpensesLedgerList(
    expenses: List<ExpenseEntity>,
    defaultCurrency: String,
    onDelete: (Long) -> Unit
) {
    val semantic = LocalInkVoiceColors.current
    val dateFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (expenses.isEmpty()) {
            item {
                LedgerEmptyState(
                    icon = Icons.Filled.AttachMoney,
                    title = "No expenses logged yet",
                    subtitle = "Say something like \"Spent 45 on cab to downtown\" to auto-log expenses."
                )
            }
        } else {
            item {
                val groupedByCurrency = expenses.groupBy { it.currency }
                val primaryCurrency = groupedByCurrency.maxByOrNull { it.value.size }?.key ?: defaultCurrency
                val totalPrimary = groupedByCurrency[primaryCurrency]?.sumOf { it.amount } ?: 0.0
                val categoryTotals = expenses
                    .filter { it.currency == primaryCurrency }
                    .groupBy { it.category }
                    .mapValues { entry -> entry.value.sumOf { it.amount } }
                    .entries
                    .sortedByDescending { it.value }

                RuledPaperCard(accentBarColor = semantic.ochreAccent) {
                    Text("TOTAL LOGGED ($primaryCurrency)", style = MaterialTheme.typography.labelSmall, color = semantic.ochreAccent)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$primaryCurrency ${String.format(Locale.US, "%.2f", totalPrimary)}",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (categoryTotals.isNotEmpty() && totalPrimary > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        categoryTotals.take(4).forEach { (cat, amt) ->
                            val ratio = (amt / totalPrimary).toFloat().coerceIn(0f, 1f)
                            Column(modifier = Modifier.padding(vertical = 3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cat, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        String.format(Locale.US, "%.2f", amt),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = semantic.ochreAccent,
                                    trackColor = semantic.ochreContainer,
                                    modifier = Modifier.fillMaxWidth().height(6.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(expenses, key = { it.id }) { item ->
                RuledPaperCard(modifier = Modifier.testTag("expense_card_${item.id}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.merchantOrDescription, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${item.category} • ${dateFmt.format(Date(item.incurredAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${item.currency} ${String.format(Locale.US, "%.2f", item.amount)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.ochreAccent
                        )
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete expense",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksLedgerList(
    tasks: List<TaskEntity>,
    onToggle: (TaskEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    val semantic = LocalInkVoiceColors.current
    LazyColumn(
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (tasks.isEmpty()) {
            item {
                LedgerEmptyState(
                    icon = Icons.Filled.CheckCircle,
                    title = "No action items yet",
                    subtitle = "Reminders from quick voice logs and meeting action items appear here."
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                RuledPaperCard(
                    accentBarColor = if (task.isCompleted) MaterialTheme.colorScheme.outline else semantic.sageAccent,
                    modifier = Modifier.testTag("task_card_${task.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = task.isCompleted,
                            onCheckedChange = { onToggle(task) },
                            modifier = Modifier.testTag("task_checkbox_${task.id}")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (task.dueDateLabel.isNotBlank()) {
                                    Text(
                                        text = task.dueDateLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.sageAccent
                                    )
                                }
                                if (task.priority == TaskPriority.HIGH) {
                                    Text(
                                        text = "HIGH PRIORITY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { onDelete(task.id) }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventsLedgerList(
    events: List<CalendarEventEntity>,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalInkVoiceColors.current

    LazyColumn(
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (events.isEmpty()) {
            item {
                LedgerEmptyState(
                    icon = Icons.Filled.Event,
                    title = "No scheduled events yet",
                    subtitle = "Mention meetings, lunches, or appointments in any voice note to extract them here."
                )
            }
        } else {
            items(events, key = { it.id }) { event ->
                RuledPaperCard(
                    accentBarColor = semantic.indigoAccent,
                    modifier = Modifier.testTag("event_card_${event.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(event.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                event.dateTimeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.indigoAccent
                            )
                            if (event.participants.isNotBlank()) {
                                Text(
                                    "With: ${event.participants}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onDelete(event.id) }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete event",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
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
                        }
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add to Device Calendar")
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    RuledPaperCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(14.dp).size(28.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ManualAddDialog(
    activeTab: LedgerTab,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onAddExpense: (Double, String, String, String) -> Unit,
    onAddTask: (String, String, TaskPriority) -> Unit,
    onAddEvent: (String, String, String, String) -> Unit
) {
    var field1 by remember { mutableStateOf("") }
    var field2 by remember { mutableStateOf("") }
    var field3 by remember { mutableStateOf(if (activeTab == LedgerTab.EXPENSES) "Other" else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (activeTab) {
                    LedgerTab.EXPENSES -> "Add Expense"
                    LedgerTab.TASKS -> "Add Task"
                    LedgerTab.EVENTS -> "Add Event"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (activeTab) {
                    LedgerTab.EXPENSES -> {
                        OutlinedTextField(
                            value = field1,
                            onValueChange = { field1 = it },
                            label = { Text("Description") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = field2,
                            onValueChange = { field2 = it },
                            label = { Text("Amount ($defaultCurrency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = field3,
                            onValueChange = { field3 = it },
                            label = { Text("Category") },
                            singleLine = true
                        )
                    }
                    LedgerTab.TASKS -> {
                        OutlinedTextField(
                            value = field1,
                            onValueChange = { field1 = it },
                            label = { Text("Task title") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = field2,
                            onValueChange = { field2 = it },
                            label = { Text("Due label (e.g. Tomorrow)") },
                            singleLine = true
                        )
                    }
                    LedgerTab.EVENTS -> {
                        OutlinedTextField(
                            value = field1,
                            onValueChange = { field1 = it },
                            label = { Text("Event title") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = field2,
                            onValueChange = { field2 = it },
                            label = { Text("Date & time") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = field3,
                            onValueChange = { field3 = it },
                            label = { Text("Participants (optional)") },
                            singleLine = true
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (activeTab) {
                        LedgerTab.EXPENSES -> {
                            val amt = field2.toDoubleOrNull() ?: 0.0
                            if (amt > 0 && field1.isNotBlank()) {
                                onAddExpense(amt, defaultCurrency, field3.ifBlank { "Other" }, field1)
                            }
                        }
                        LedgerTab.TASKS -> {
                            if (field1.isNotBlank()) onAddTask(field1, field2, TaskPriority.NORMAL)
                        }
                        LedgerTab.EVENTS -> {
                            if (field1.isNotBlank()) onAddEvent(field1, field2, field3, "")
                        }
                    }
                },
                modifier = Modifier.testTag("manual_add_confirm_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
