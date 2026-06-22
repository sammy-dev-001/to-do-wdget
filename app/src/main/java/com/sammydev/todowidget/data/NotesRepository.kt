package com.sammydev.todowidget.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Repository layer over [NoteDao].
 *
 * Callers (Activities, ViewModels, Glance widgets) never touch the DAO or database directly.
 * All pin operations are atomic: unpinAll() runs before pinning the new note so exactly
 * zero or one note is ever pinned at a time.
 */
class NotesRepository(context: Context) {

    private val dao: NoteDao = NoteDatabase.getInstance(context).noteDao()

    // ── Observe ───────────────────────────────────────────────────────────────

    /** Live list of all notes (pinned first, then newest). */
    fun observeAll(): Flow<List<NoteItem>> = dao.observeAll()

    /** Live pinned note — null if nothing is pinned. */
    fun observePinned(): Flow<NoteItem?> = dao.observePinned()

    // ── Read (one-shot) ───────────────────────────────────────────────────────

    /** Fetch a single note by id. Returns null if deleted. */
    suspend fun getById(id: String): NoteItem? = dao.getById(id)

    /** Fetch the pinned note synchronously (e.g. for the widget). */
    suspend fun getPinned(): NoteItem? = dao.getPinned()

    // ── Write ─────────────────────────────────────────────────────────────────

    /**
     * Save a note. Stamps [updatedAt] automatically so the caller doesn't have to.
     * If [note.id] already exists in the database it is replaced (upsert).
     */
    suspend fun save(note: NoteItem) {
        dao.upsert(note.copy(updatedAt = System.currentTimeMillis()))
    }

    /** Delete a note permanently. */
    suspend fun delete(id: String) = dao.deleteById(id)

    /**
     * Pin [id] as the widget note.
     * All other notes are unpinned first to maintain the single-pin invariant.
     * If [id] is null or the note is already pinned and [pin] = false, just unpins everything.
     */
    suspend fun setPin(id: String?, pin: Boolean) {
        dao.unpinAll()
        if (pin && id != null) {
            val note = dao.getById(id) ?: return
            dao.upsert(note.copy(isPinned = true, updatedAt = note.updatedAt)) // don't bump updatedAt for a pin
        }
    }
}
