package com.sammydev.todowidget.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.todoDataStore: DataStore<Preferences> by preferencesDataStore(name = "todo_tasks")

interface TodoWidgetStorage {
    fun observeTasks(): Flow<List<TodoItem>>
    suspend fun getTasks(): List<TodoItem>
    suspend fun updateTasks(updateBlock: (List<TodoItem>) -> List<TodoItem>)
}

class DataStoreTodoWidgetStorage(private val context: Context) : TodoWidgetStorage {
    companion object {
        val TODO_LIST_KEY = stringPreferencesKey("todo_list")
        private val json = Json { ignoreUnknownKeys = true }
    }

    private fun decodeTodoList(prefs: Preferences): List<TodoItem> {
        val serializedList = prefs[TODO_LIST_KEY] ?: return emptyList()
        return try {
            json.decodeFromString<List<TodoItem>>(serializedList)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    override fun observeTasks(): Flow<List<TodoItem>> {
        return context.todoDataStore.data.map { prefs -> decodeTodoList(prefs) }
    }

    override suspend fun getTasks(): List<TodoItem> {
        return try {
            decodeTodoList(context.todoDataStore.data.first())
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    override suspend fun updateTasks(updateBlock: (List<TodoItem>) -> List<TodoItem>) {
        context.todoDataStore.edit { prefs ->
            val currentList = decodeTodoList(prefs)
            val newList = updateBlock(currentList)
            prefs[TODO_LIST_KEY] = json.encodeToString(newList)
        }
    }
}

class TodoWidgetRepository(private val storage: TodoWidgetStorage) {

    constructor(context: Context) : this(DataStoreTodoWidgetStorage(context.applicationContext))

    fun observeTasks(): Flow<List<TodoItem>> = storage.observeTasks()

    suspend fun getTasks(): List<TodoItem> = storage.getTasks()

    suspend fun addTask(
        text: String,
        createdAt: Long = System.currentTimeMillis()
    ): Boolean {
        val trimmed = text.trim().take(TodoConstraints.MAX_TEXT_LENGTH)
        if (trimmed.isBlank()) return false
        var added = false
        storage.updateTasks { currentList ->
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

    suspend fun toggleTaskCompletion(taskId: String) {
        storage.updateTasks { currentList ->
            currentList.map { if (it.id == taskId) it.copy(isCompleted = !it.isCompleted) else it }
        }
    }

    suspend fun deleteTask(taskId: String) {
        storage.updateTasks { it.filter { item -> item.id != taskId } }
    }

    suspend fun clearCompleted() {
        storage.updateTasks { it.filter { item -> !item.isCompleted } }
    }

    suspend fun reorderTasks(orderedIds: List<String>) {
        storage.updateTasks { currentList ->
            val taskMap = currentList.associateBy { it.id }
            val orderedSet = orderedIds.toHashSet()
            val reordered = orderedIds.mapNotNull { taskMap[it] }
            val remaining = currentList.filter { it.id !in orderedSet }
            reordered + remaining
        }
    }
}
