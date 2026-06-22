package com.sammydev.todowidget.data

import kotlinx.serialization.Serializable

/**
 * Represents a single task in the To-Do widget.
 *
 * Jetpack Glance requires us to serialize this model into a format (like JSON)
 * because standard compose `MutableState` is not persisted across widget re-compositions.
 *
 * @property id Unique identifier for the task, generated upon creation.
 * @property text The actual content/description of the to-do item.
 * @property isCompleted Whether the user has marked the task as done.
 * @property createdAt Unix epoch milliseconds; used for stable ordering.
 */
@Serializable
data class TodoItem(
    val id: String,
    val text: String,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

object TodoConstraints {
    /** Maximum number of tasks allowed in the widget at one time. */
    const val MAX_TASKS = 25

    /** Maximum character length for a single task's text. */
    const val MAX_TEXT_LENGTH = 120
}
