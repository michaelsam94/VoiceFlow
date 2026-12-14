package com.michaelsam94.voiceflow.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class NoteMode {
    QUICK_LOG,
    MEETING_SUMMARY
}

enum class AiEngineUsed(val displayLabel: String) {
    ON_DEVICE_NANO("On-Device Gemini Nano"),
    CLOUD_HYDROGEN("Hybrid Cloud (Gemini)"),
    CLOUD_FLASH_LITE("Hybrid Cloud (Fast)"),
    UNPROCESSED("Raw Note (Unprocessed)")
}

enum class TaskPriority {
    HIGH,
    NORMAL,
    LOW
}

@Entity(tableName = "voice_notes")
data class VoiceNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: NoteMode,
    val transcript: String,
    val audioFilePath: String? = null,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val aiEngineUsed: AiEngineUsed = AiEngineUsed.UNPROCESSED,
    val summaryOverview: String = "",
    val summaryBulletsJson: String = "[]",
    val decisionsJson: String = "[]",
    val tagsJson: String = "[]"
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = VoiceNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long? = null,
    val amount: Double,
    val currency: String = "USD",
    val category: String = "Other",
    val merchantOrDescription: String,
    val incurredAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = VoiceNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long? = null,
    val title: String,
    val dueDateLabel: String = "",
    val priority: TaskPriority = TaskPriority.NORMAL,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "calendar_events",
    foreignKeys = [
        ForeignKey(
            entity = VoiceNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId")]
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long? = null,
    val title: String,
    val dateTimeLabel: String,
    val participants: String = "",
    val locationOrNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class VoiceNoteWithItems(
    @Embedded val note: VoiceNoteEntity,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val expenses: List<ExpenseEntity>,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val tasks: List<TaskEntity>,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val events: List<CalendarEventEntity>
)
