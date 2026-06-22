package com.sammydev.todowidget.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Singleton Room database for notes.
 *
 * Version history:
 *   1 — initial schema (NoteItem table)
 *
 * Migrations are defined here as [MIGRATIONS] once breaking schema changes are needed.
 * For now, [fallbackToDestructiveMigration] is safe because notes are personal/local data
 * and the schema won't change during active development without explicit planning.
 */
@Database(
    entities = [NoteItem::class],
    version  = 1,
    exportSchema = true
)
abstract class NoteDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: NoteDatabase? = null

        fun getInstance(context: Context): NoteDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoteDatabase::class.java,
                    "notes.db"
                )
                .fallbackToDestructiveMigration()
                .build()
                .also { INSTANCE = it }
            }
    }
}
