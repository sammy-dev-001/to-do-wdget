package com.sammydev.todowidget.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Repository layer over [NoteDao].
 *
 * Callers (Activities, ViewModels, Glance widgets) never touch the DAO or database directly.
 * All pin operations are atomic: unpinAll() runs before pinning the new note so exactly
 * zero or one note is ever pinned at a time.
 */
class NotesRepository(private val dao: NoteDao) {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    constructor(context: Context) : this(NoteDatabase.getInstance(context).noteDao())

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
        dao.saveAndPinTransactional(note.copy(updatedAt = System.currentTimeMillis()))
    }

    /** Fire-and-forget save utilizing the application scope. */
    fun saveAsync(note: NoteItem, onSaved: suspend () -> Unit = {}) {
        applicationScope.launch {
            save(note)
            onSaved()
        }
    }

    /** Delete a note permanently. */
    suspend fun delete(id: String) = dao.deleteById(id)

    /** Fire-and-forget delete utilizing the application scope. */
    fun deleteAsync(id: String, onDeleted: suspend () -> Unit = {}) {
        applicationScope.launch {
            delete(id)
            onDeleted()
        }
    }

    /**
     * Pin [id] as the widget note.
     * All other notes are unpinned first to maintain the single-pin invariant.
     * If [id] is null or the note is already pinned and [pin] = false, just unpins everything.
     */
    suspend fun setPin(id: String?, pin: Boolean) {
        dao.setPinTransactional(id, pin)
    }
}
