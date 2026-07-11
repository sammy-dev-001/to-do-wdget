package com.sammydev.todowidget

import android.app.Application
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sammydev.todowidget.data.NoteItem
import com.sammydev.todowidget.data.NotesRepository
import com.sammydev.todowidget.data.TodoConstraints
import com.sammydev.todowidget.data.TodoItem
import com.sammydev.todowidget.data.TodoWidgetRepository
import com.sammydev.todowidget.widget.NoteAppWidget
import com.sammydev.todowidget.widget.TodoAppWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

enum class ManagerTab { TASKS, NOTES }

data class TaskManagerUiState(
    val tasks: List<TodoItem> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val isLoading: Boolean = true,
    val activeTab: ManagerTab = ManagerTab.TASKS,
    val selectedDate: Date = Date(),
    val doneExpanded: Boolean = false,
    val glanceIds: List<GlanceId> = emptyList()
)

class TaskManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val todoRepo = TodoWidgetRepository(application)
    private val notesRepo = NotesRepository(application)
    private val glanceManager = GlanceAppWidgetManager(application)

    private val _uiState = MutableStateFlow(TaskManagerUiState())
    val uiState: StateFlow<TaskManagerUiState> = _uiState.asStateFlow()

    init {
        loadData()
        observeNotes()
    }

    private fun loadData() = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true) }
        val ids = glanceManager.getGlanceIds(TodoAppWidget::class.java)
        val currentTasks = if (ids.isNotEmpty()) todoRepo.getTasksDirect(ids.first()) else emptyList()
        _uiState.update { 
            it.copy(
                glanceIds = ids,
                tasks = currentTasks,
                isLoading = false
            )
        }
    }

    private fun observeNotes() = viewModelScope.launch {
        notesRepo.observeAll().collectLatest { notesList ->
            _uiState.update { it.copy(notes = notesList) }
        }
    }

    fun reloadTasks() = viewModelScope.launch {
        val ids = _uiState.value.glanceIds
        if (ids.isNotEmpty()) {
            val updatedTasks = todoRepo.getTasksDirect(ids.first())
            _uiState.update { it.copy(tasks = updatedTasks) }
            ids.forEach { TodoAppWidget().update(getApplication(), it) }
        }
    }

    fun setActiveTab(tab: ManagerTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setSelectedDate(date: Date) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun toggleDoneExpanded() {
        _uiState.update { it.copy(doneExpanded = !it.doneExpanded) }
    }

    fun addTask(text: String) {
        val txt = text.trim()
        if (txt.isBlank()) return

        viewModelScope.launch {
            var atCap = false
            val cal = Calendar.getInstance().apply {
                time = _uiState.value.selectedDate
                val now = Calendar.getInstance()
                set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, now.get(Calendar.MINUTE))
                set(Calendar.SECOND, now.get(Calendar.SECOND))
            }
            val taskTime = cal.timeInMillis
            
            _uiState.value.glanceIds.forEach { id ->
                if (!todoRepo.addTask(id, txt, taskTime)) atCap = true
            }
            if (atCap) {
                Toast.makeText(
                    getApplication(),
                    "Widget full (max ${TodoConstraints.MAX_TASKS} tasks)",
                    Toast.LENGTH_SHORT
                ).show()
            }
            reloadTasks()
        }
    }

    fun toggleTaskCompletion(taskId: String) {
        viewModelScope.launch {
            _uiState.value.glanceIds.forEach { todoRepo.toggleTaskCompletion(it, taskId) }
            reloadTasks()
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            _uiState.value.glanceIds.forEach { todoRepo.deleteTask(it, taskId) }
            reloadTasks()
        }
    }

    fun clearCompleted() {
        viewModelScope.launch {
            _uiState.value.glanceIds.forEach { todoRepo.clearCompleted(it) }
            reloadTasks()
        }
    }

    fun updateLocalTasks(newOrderedTasks: List<TodoItem>) {
        // Update local state immediately for smooth UI during drag
        _uiState.update { it.copy(tasks = newOrderedTasks) }
    }

    fun saveTasksOrder() {
        // Persist to widget state only on drag end
        viewModelScope.launch {
            val currentTasks = _uiState.value.tasks
            _uiState.value.glanceIds.forEach { id ->
                todoRepo.reorderTasks(id, currentTasks.map { it.id })
            }
            _uiState.value.glanceIds.forEach { TodoAppWidget().update(getApplication(), it) }
        }
    }

    fun deleteNote(noteId: String, wasPinned: Boolean) {
        viewModelScope.launch {
            notesRepo.delete(noteId)
            if (wasPinned) NoteAppWidget.updateAll(getApplication())
        }
    }
}
