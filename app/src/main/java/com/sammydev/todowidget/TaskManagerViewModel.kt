package com.sammydev.todowidget

import android.app.Application
import android.widget.Toast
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
    val doneExpanded: Boolean = false
)

class TaskManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val todoRepo = TodoWidgetRepository(application)
    private val notesRepo = NotesRepository(application)

    private val _uiState = MutableStateFlow(TaskManagerUiState())
    val uiState: StateFlow<TaskManagerUiState> = _uiState.asStateFlow()

    init {
        observeTasks()
        observeNotes()
    }

    private fun observeTasks() = viewModelScope.launch {
        todoRepo.observeTasks().collectLatest { tasksList ->
            _uiState.update {
                it.copy(
                    tasks = tasksList,
                    isLoading = false
                )
            }
        }
    }

    private fun observeNotes() = viewModelScope.launch {
        notesRepo.observeAll().collectLatest { notesList ->
            _uiState.update { it.copy(notes = notesList) }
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
            val cal = Calendar.getInstance().apply {
                time = _uiState.value.selectedDate
                val now = Calendar.getInstance()
                set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, now.get(Calendar.MINUTE))
                set(Calendar.SECOND, now.get(Calendar.SECOND))
            }
            val added = todoRepo.addTask(txt, cal.timeInMillis)
            if (!added) {
                Toast.makeText(
                    getApplication(),
                    "Task limit reached (max ${TodoConstraints.MAX_TASKS} tasks)",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                TodoAppWidget.updateAll(getApplication())
            }
        }
    }

    fun toggleTaskCompletion(taskId: String) {
        viewModelScope.launch {
            todoRepo.toggleTaskCompletion(taskId)
            TodoAppWidget.updateAll(getApplication())
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            todoRepo.deleteTask(taskId)
            TodoAppWidget.updateAll(getApplication())
        }
    }

    fun clearCompleted() {
        viewModelScope.launch {
            todoRepo.clearCompleted()
            TodoAppWidget.updateAll(getApplication())
        }
    }

    fun updateLocalTasks(newOrderedTasks: List<TodoItem>) {
        // Update local state immediately for smooth UI during drag
        _uiState.update { it.copy(tasks = newOrderedTasks) }
    }

    fun saveTasksOrder() {
        // Persist to repository only on drag end
        viewModelScope.launch {
            val currentTasks = _uiState.value.tasks
            todoRepo.reorderTasks(currentTasks.map { it.id })
            TodoAppWidget.updateAll(getApplication())
        }
    }

    fun deleteNote(noteId: String, wasPinned: Boolean) {
        viewModelScope.launch {
            notesRepo.delete(noteId)
            if (wasPinned) NoteAppWidget.updateAll(getApplication())
        }
    }
}
