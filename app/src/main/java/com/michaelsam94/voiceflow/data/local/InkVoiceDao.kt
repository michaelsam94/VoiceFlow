package com.michaelsam94.voiceflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface InkVoiceDao {

    @Transaction
    @Query("SELECT * FROM voice_notes ORDER BY createdAt DESC")
    fun getAllNotesWithItems(): Flow<List<VoiceNoteWithItems>>

    @Transaction
    @Query("SELECT * FROM voice_notes WHERE id = :noteId")
    fun getNoteWithItems(noteId: Long): Flow<VoiceNoteWithItems?>

    @Transaction
    @Query("SELECT * FROM voice_notes WHERE id = :noteId")
    suspend fun getNoteWithItemsOnce(noteId: Long): VoiceNoteWithItems?

    @Query("SELECT * FROM expenses ORDER BY incurredAt DESC")
    fun getAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, createdAt DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM calendar_events ORDER BY createdAt DESC")
    fun getAllEvents(): Flow<List<CalendarEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: VoiceNoteEntity): Long

    @Update
    suspend fun updateNote(note: VoiceNoteEntity)

    @Query("DELETE FROM voice_notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("DELETE FROM expenses WHERE noteId = :noteId")
    suspend fun deleteExpensesForNote(noteId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Query("UPDATE tasks SET isCompleted = :completed WHERE id = :taskId")
    suspend fun setTaskCompleted(taskId: Long, completed: Boolean)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE noteId = :noteId")
    suspend fun deleteTasksForNote(noteId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CalendarEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<CalendarEventEntity>)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteEventById(id: Long)

    @Query("DELETE FROM calendar_events WHERE noteId = :noteId")
    suspend fun deleteEventsForNote(noteId: Long)

    @Transaction
    suspend fun saveNoteAndItems(
        note: VoiceNoteEntity,
        expenses: List<ExpenseEntity>,
        tasks: List<TaskEntity>,
        events: List<CalendarEventEntity>
    ): Long {
        val noteId = insertNote(note)
        if (expenses.isNotEmpty()) {
            insertExpenses(expenses.map { it.copy(noteId = noteId) })
        }
        if (tasks.isNotEmpty()) {
            insertTasks(tasks.map { it.copy(noteId = noteId) })
        }
        if (events.isNotEmpty()) {
            insertEvents(events.map { it.copy(noteId = noteId) })
        }
        return noteId
    }

    @Transaction
    suspend fun replaceNoteExtraction(
        note: VoiceNoteEntity,
        expenses: List<ExpenseEntity>,
        tasks: List<TaskEntity>,
        events: List<CalendarEventEntity>
    ) {
        updateNote(note)
        deleteExpensesForNote(note.id)
        deleteTasksForNote(note.id)
        deleteEventsForNote(note.id)
        if (expenses.isNotEmpty()) {
            insertExpenses(expenses.map { it.copy(noteId = note.id) })
        }
        if (tasks.isNotEmpty()) {
            insertTasks(tasks.map { it.copy(noteId = note.id) })
        }
        if (events.isNotEmpty()) {
            insertEvents(events.map { it.copy(noteId = note.id) })
        }
    }
}
