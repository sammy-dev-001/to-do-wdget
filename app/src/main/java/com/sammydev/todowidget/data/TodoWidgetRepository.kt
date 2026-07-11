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

interface TodoWidgetStorage {
    fun getTodoList(prefs: Preferences): List<TodoItem>
    suspend fun getTasksDirect(glanceId: GlanceId): List<TodoItem>
    suspend fun updateTasks(glanceId: GlanceId, updateBlock: (List<TodoItem>) -> List<TodoItem>)
}

class GlanceTodoWidgetStorage(private val context: Context) : TodoWidgetStorage {
    companion object {
        val TODO_LIST_KEY = stringPreferencesKey("todo_list")
        private val json = Json { ignoreUnknownKeys = true }
    }

    override fun getTodoList(prefs: Preferences): List<TodoItem> {
        val serializedList = prefs[TODO_LIST_KEY] ?: return emptyList()
        return try {
            json.decodeFromString<List<TodoItem>>(serializedList)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    override suspend fun getTasksDirect(glanceId: GlanceId): List<TodoItem> {
        return try {
            val prefs = androidx.glance.appwidget.state.getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
            getTodoList(prefs)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    override suspend fun updateTasks(glanceId: GlanceId, updateBlock: (List<TodoItem>) -> List<TodoItem>) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val currentList = getTodoList(prefs)
            val newList = updateBlock(currentList)
            prefs.toMutablePreferences().apply {
                this[TODO_LIST_KEY] = json.encodeToString(newList)
            }
        }
    }
}

class TodoWidgetRepository(private val storage: TodoWidgetStorage) {

    constructor(context: Context) : this(GlanceTodoWidgetStorage(context))

    suspend fun getTasksDirect(glanceId: GlanceId): List<TodoItem> = storage.getTasksDirect(glanceId)
    
    fun getTodoList(prefs: Preferences): List<TodoItem> = storage.getTodoList(prefs)

    suspend fun addTask(
        glanceId: GlanceId,
        text: String,
        createdAt: Long = System.currentTimeMillis()
    ): Boolean {
        val trimmed = text.trim().take(TodoConstraints.MAX_TEXT_LENGTH)
        if (trimmed.isBlank()) return false
        var added = false
        storage.updateTasks(glanceId) { currentList ->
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

    suspend fun toggleTaskCompletion(glanceId: GlanceId, taskId: String) {
        storage.updateTasks(glanceId) { currentList ->
            currentList.map { if (it.id == taskId) it.copy(isCompleted = !it.isCompleted) else it }
        }
    }

    suspend fun deleteTask(glanceId: GlanceId, taskId: String) {
        storage.updateTasks(glanceId) { it.filter { item -> item.id != taskId } }
    }

    suspend fun clearCompleted(glanceId: GlanceId) {
        storage.updateTasks(glanceId) { it.filter { item -> !item.isCompleted } }
    }

    suspend fun reorderTasks(glanceId: GlanceId, orderedIds: List<String>) {
        storage.updateTasks(glanceId) { currentList ->
            val taskMap = currentList.associateBy { it.id }
            orderedIds.mapNotNull { taskMap[it] }
        }
    }
}
