package com.sammydev.todowidget.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Repository responsible for managing the local storage of To-Do items for the Glance widget.
 *
 * Jetpack Glance manages widget state per `GlanceId`. Because `mutableStateOf` is not persisted
 * across process deaths or widget updates, we must use `Preferences DataStore`.
 * This repository wraps `updateAppWidgetState` and handles serializing/deserializing our
 * list of tasks into a JSON string using `kotlinx.serialization`.
 */
class TodoWidgetRepository(private val context: Context) {

    companion object {
        val TODO_LIST_KEY = stringPreferencesKey("todo_list")
        private val json = Json { ignoreUnknownKeys = true }
    }

    /**
     * Reads and deserializes the current list of tasks from the provided Preferences.
     * Returns tasks in SAVED order (no sorting) so drag-to-reorder is respected.
     */
    fun getTodoList(prefs: Preferences): List<TodoItem> {
        val serializedList = prefs[TODO_LIST_KEY] ?: return emptyList()
        return try {
            json.decodeFromString<List<TodoItem>>(serializedList)
            // NOTE: No sort — the saved order IS the user's chosen order.
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * Reads the task list directly from Glance's DataStore.
     * Used by Activities (TaskManagerActivity) that don't have Glance's currentState().
     */
    suspend fun getTasksDirect(glanceId: GlanceId): List<TodoItem> {
        return try {
            val prefs = androidx.glance.appwidget.state.getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
            getTodoList(prefs)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * A helper function to safely mutate the list of tasks for a specific widget instance.
     */
    private suspend fun updateTasks(
        glanceId: GlanceId,
        updateBlock: (List<TodoItem>) -> List<TodoItem>
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val currentList = getTodoList(prefs)
            val newList = updateBlock(currentList)
            prefs.toMutablePreferences().apply {
                this[TODO_LIST_KEY] = json.encodeToString(newList)
            }
        }
    }

    /**
     * Adds a new task. Enforces MAX_TASKS and MAX_TEXT_LENGTH.
     * @return true if added, false if at capacity.
     */
    suspend fun addTask(
        glanceId: GlanceId,
        text: String,
        createdAt: Long = System.currentTimeMillis()
    ): Boolean {
        val trimmed = text.trim().take(TodoConstraints.MAX_TEXT_LENGTH)
        if (trimmed.isBlank()) return false
        var added = false
        updateTasks(glanceId) { currentList ->
            if (currentList.size >= TodoConstraints.MAX_TASKS) {
                currentList
            } else {
                added = true
                currentList + TodoItem(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    isCompleted = false,
                    createdAt = createdAt
                )
            }
        }
        return added
    }

    /** Toggles the completion status of a task. */
    suspend fun toggleTaskCompletion(glanceId: GlanceId, taskId: String) {
        updateTasks(glanceId) { currentList ->
            currentList.map { if (it.id == taskId) it.copy(isCompleted = !it.isCompleted) else it }
        }
    }

    /** Deletes a specific task. */
    suspend fun deleteTask(glanceId: GlanceId, taskId: String) {
        updateTasks(glanceId) { it.filter { item -> item.id != taskId } }
    }

    /** Removes all completed tasks. */
    suspend fun clearCompleted(glanceId: GlanceId) {
        updateTasks(glanceId) { it.filter { item -> !item.isCompleted } }
    }

    /**
     * Saves a user-specified ordering of tasks.
     * Called after drag-to-reorder in TaskManagerActivity.
     *
     * @param orderedIds The task IDs in the new desired order.
     */
    suspend fun reorderTasks(glanceId: GlanceId, orderedIds: List<String>) {
        updateTasks(glanceId) { currentList ->
            val taskMap = currentList.associateBy { it.id }
            orderedIds.mapNotNull { taskMap[it] }
        }
    }
}
