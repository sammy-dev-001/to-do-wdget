package com.sammydev.todowidget.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [NoteItem].
 *
 * All queries are suspend funs or return Flow for coroutine / Compose integration.
 */
@Dao
interface NoteDao {

    /** Observe all notes, pinned first, then by most-recently-updated. */
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteItem>>

    /** One-shot read for a single note by id. Returns null if not found. */
    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NoteItem?

    /** Returns the currently pinned note, or null if none. */
    @Query("SELECT * FROM notes WHERE isPinned = 1 LIMIT 1")
    suspend fun getPinned(): NoteItem?

    /** Returns the currently pinned note as a live observable. */
    @Query("SELECT * FROM notes WHERE isPinned = 1 LIMIT 1")
    fun observePinned(): Flow<NoteItem?>

    /** Insert or replace a note (upsert). */
    @Upsert
    suspend fun upsert(note: NoteItem)

    /** Delete a note by id. */
    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Unpin all notes — called before pinning a new one so only one is ever pinned. */
    @Query("UPDATE notes SET isPinned = 0")
    suspend fun unpinAll()

    /** Atomically unpin all and pin the target note. */
    @Transaction
    suspend fun setPinTransactional(id: String?, pin: Boolean) {
        unpinAll()
        if (pin && id != null) {
            val note = getById(id) ?: return
            upsert(note.copy(isPinned = true, updatedAt = note.updatedAt))
        }
    }

    /** Atomically unpin all and upsert the note if it is pinned. */
    @Transaction
    suspend fun saveAndPinTransactional(note: NoteItem) {
        if (note.isPinned) {
            unpinAll()
        }
        upsert(note)
    }
}
