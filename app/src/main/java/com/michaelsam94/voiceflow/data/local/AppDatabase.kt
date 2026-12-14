package com.michaelsam94.voiceflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class InkVoiceConverters {
    @TypeConverter
    fun fromNoteMode(value: NoteMode): String = value.name

    @TypeConverter
    fun toNoteMode(value: String): NoteMode =
        NoteMode.entries.firstOrNull { it.name == value } ?: NoteMode.QUICK_LOG

    @TypeConverter
    fun fromAiEngineUsed(value: AiEngineUsed): String = value.name

    @TypeConverter
    fun toAiEngineUsed(value: String): AiEngineUsed =
        AiEngineUsed.entries.firstOrNull { it.name == value } ?: AiEngineUsed.UNPROCESSED

    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority =
        TaskPriority.entries.firstOrNull { it.name == value } ?: TaskPriority.NORMAL
}

@Database(
    entities = [
        VoiceNoteEntity::class,
        ExpenseEntity::class,
        TaskEntity::class,
        CalendarEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(InkVoiceConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun inkVoiceDao(): InkVoiceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "inkvoice_notebook.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
