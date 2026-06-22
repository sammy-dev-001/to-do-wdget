package com.sammydev.todowidget.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * A single note stored in the Room database.
 *
 * @property id          Stable UUID primary key.
 * @property title       Optional short headline; can be empty.
 * @property bodyHtml    HTML string produced by richeditor-compose. Allows rich text round-tripping.
 * @property colorHex    One of the six design-system accent colours (hex string).
 * @property isPinned    When true, this note is displayed on the NoteAppWidget.
 *                       Only one note should be pinned at a time (enforced by NotesRepository).
 * @property createdAt   Unix epoch ms — used for stable default sort order.
 * @property updatedAt   Unix epoch ms — updated on every save; used for "recently edited" sort.
 */
@Entity(tableName = "notes")
data class NoteItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val bodyHtml: String = "",          // HTML from richeditor-compose
    val colorHex: String = NoteColor.DEFAULT.hex,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Six curated accent colours for note cards.
 * Each maps to a card background that matches the deep-navy design system.
 */
enum class NoteColor(val hex: String, val label: String) {
    DEFAULT ("#0E1A30", "Navy"),   // matches CardBg in TaskManagerActivity
    INDIGO  ("#1E1B4B", "Indigo"),
    TEAL    ("#0F2E2E", "Teal"),
    ROSE    ("#3B1020", "Rose"),
    AMBER   ("#2E1F00", "Amber"),
    PLUM    ("#2A1040", "Plum");

    companion object {
        /** Returns the enum matching [hex], or DEFAULT if not found. */
        fun fromHex(hex: String): NoteColor = entries.firstOrNull { it.hex == hex } ?: DEFAULT
    }
}
