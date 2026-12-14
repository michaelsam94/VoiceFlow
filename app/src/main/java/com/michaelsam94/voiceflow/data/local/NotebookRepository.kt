package com.michaelsam94.voiceflow.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotebookRepository(private val dao: InkVoiceDao) {

    val allNotesWithItems: Flow<List<VoiceNoteWithItems>> = dao.getAllNotesWithItems()
    val allExpenses: Flow<List<ExpenseEntity>> = dao.getAllExpenses()
    val allTasks: Flow<List<TaskEntity>> = dao.getAllTasks()
    val allEvents: Flow<List<CalendarEventEntity>> = dao.getAllEvents()

    fun getNoteWithItems(noteId: Long): Flow<VoiceNoteWithItems?> = dao.getNoteWithItems(noteId)

    suspend fun getNoteWithItemsOnce(noteId: Long): VoiceNoteWithItems? =
        dao.getNoteWithItemsOnce(noteId)

    suspend fun saveNoteWithItems(
        note: VoiceNoteEntity,
        expenses: List<ExpenseEntity>,
        tasks: List<TaskEntity>,
        events: List<CalendarEventEntity>
    ): Long = dao.saveNoteAndItems(note, expenses, tasks, events)

    suspend fun replaceNoteExtraction(
        note: VoiceNoteEntity,
        expenses: List<ExpenseEntity>,
        tasks: List<TaskEntity>,
        events: List<CalendarEventEntity>
    ) = dao.replaceNoteExtraction(note, expenses, tasks, events)

    suspend fun updateNote(note: VoiceNoteEntity) = dao.updateNote(note)

    suspend fun deleteNote(note: VoiceNoteEntity) {
        dao.deleteNoteById(note.id)
        val path = note.audioFilePath
        if (!path.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { File(path).delete() }
            }
        }
    }

    suspend fun addExpense(expense: ExpenseEntity): Long = dao.insertExpense(expense)
    suspend fun deleteExpense(id: Long) = dao.deleteExpenseById(id)

    suspend fun addTask(task: TaskEntity): Long = dao.insertTask(task)
    suspend fun toggleTask(taskId: Long, completed: Boolean) = dao.setTaskCompleted(taskId, completed)
    suspend fun deleteTask(id: Long) = dao.deleteTaskById(id)

    suspend fun addEvent(event: CalendarEventEntity): Long = dao.insertEvent(event)
    suspend fun deleteEvent(id: Long) = dao.deleteEventById(id)

    companion object {
        fun encodeStringList(items: List<String>): String {
            val array = JSONArray()
            items.forEach { array.put(it) }
            return array.toString()
        }

        fun decodeStringList(json: String): List<String> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(json)
                List(array.length()) { index -> array.optString(index) }
                    .filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
        }

        fun formatNoteAsMarkdown(item: VoiceNoteWithItems): String {
            val note = item.note
            val dateFmt = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault())
            val sb = StringBuilder()
            sb.appendLine("# ${note.title}")
            sb.appendLine("_${dateFmt.format(Date(note.createdAt))} • ${note.aiEngineUsed.displayLabel}_")
            sb.appendLine()
            if (note.summaryOverview.isNotBlank()) {
                sb.appendLine("## Summary")
                sb.appendLine(note.summaryOverview)
                sb.appendLine()
            }
            val bullets = decodeStringList(note.summaryBulletsJson)
            if (bullets.isNotEmpty()) {
                sb.appendLine("## Key Points")
                bullets.forEach { sb.appendLine("- $it") }
                sb.appendLine()
            }
            val decisions = decodeStringList(note.decisionsJson)
            if (decisions.isNotEmpty()) {
                sb.appendLine("## Decisions")
                decisions.forEach { sb.appendLine("- $it") }
                sb.appendLine()
            }
            if (item.expenses.isNotEmpty()) {
                sb.appendLine("## Expenses")
                item.expenses.forEach {
                    sb.appendLine("- ${it.currency} ${"%.2f".format(it.amount)} — ${it.merchantOrDescription} (${it.category})")
                }
                sb.appendLine()
            }
            if (item.tasks.isNotEmpty()) {
                sb.appendLine("## Action Items")
                item.tasks.forEach {
                    val mark = if (it.isCompleted) "x" else " "
                    val due = if (it.dueDateLabel.isNotBlank()) " (${it.dueDateLabel})" else ""
                    sb.appendLine("- [$mark] ${it.title}$due")
                }
                sb.appendLine()
            }
            if (item.events.isNotEmpty()) {
                sb.appendLine("## Events")
                item.events.forEach {
                    sb.appendLine("- ${it.title} — ${it.dateTimeLabel}")
                }
                sb.appendLine()
            }
            sb.appendLine("## Transcript")
            sb.appendLine(note.transcript)
            return sb.toString().trim()
        }
    }
}
