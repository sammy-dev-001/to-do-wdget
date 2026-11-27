package com.sammydev.todowidget.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeTodoWidgetStorage : TodoWidgetStorage {
    private val tasksFlow = MutableStateFlow<List<TodoItem>>(emptyList())

    var tasks: List<TodoItem>
        get() = tasksFlow.value
        set(value) {
            tasksFlow.value = value
        }

    override fun observeTasks(): Flow<List<TodoItem>> = tasksFlow

    override suspend fun getTasks(): List<TodoItem> = tasksFlow.value

    override suspend fun updateTasks(updateBlock: (List<TodoItem>) -> List<TodoItem>) {
        tasksFlow.value = updateBlock(tasksFlow.value)
    }
}

class TodoWidgetRepositoryTest {

    private lateinit var storage: FakeTodoWidgetStorage
    private lateinit var repository: TodoWidgetRepository

    @Before
    fun setup() {
        storage = FakeTodoWidgetStorage()
        repository = TodoWidgetRepository(storage)
    }

    @Test
    fun `addTask adds task when below limit`() = runTest {
        val success = repository.addTask("Test Task")
        assertTrue(success)
        assertEquals(1, storage.tasks.size)
        assertEquals("Test Task", storage.tasks[0].text)
        assertFalse(storage.tasks[0].isCompleted)
    }

    @Test
    fun `addTask ignores blank text`() = runTest {
        val success = repository.addTask("   ")
        assertFalse(success)
        assertTrue(storage.tasks.isEmpty())
    }

    @Test
    fun `addTask fails when at limit`() = runTest {
        for (i in 1..TodoConstraints.MAX_TASKS) {
            storage.tasks = storage.tasks + TodoItem(i.toString(), "Task $i", false, 0L)
        }

        val success = repository.addTask("Overflow Task")
        assertFalse(success)
        assertEquals(TodoConstraints.MAX_TASKS, storage.tasks.size)
    }

    @Test
    fun `addTask truncates long text`() = runTest {
        val longText = "A".repeat(TodoConstraints.MAX_TEXT_LENGTH + 50)
        repository.addTask(longText)

        assertEquals(TodoConstraints.MAX_TEXT_LENGTH, storage.tasks[0].text.length)
    }

    @Test
    fun `toggleTaskCompletion toggles state`() = runTest {
        storage.tasks = listOf(TodoItem("1", "Task", false, 0L))

        repository.toggleTaskCompletion("1")
        assertTrue(storage.tasks[0].isCompleted)

        repository.toggleTaskCompletion("1")
        assertFalse(storage.tasks[0].isCompleted)
    }

    @Test
    fun `deleteTask removes specific task`() = runTest {
        storage.tasks = listOf(
            TodoItem("1", "Task 1", false, 0L),
            TodoItem("2", "Task 2", false, 0L)
        )

        repository.deleteTask("1")
        assertEquals(1, storage.tasks.size)
        assertEquals("2", storage.tasks[0].id)
    }

    @Test
    fun `clearCompleted removes only completed tasks`() = runTest {
        storage.tasks = listOf(
            TodoItem("1", "Task 1", true, 0L),
            TodoItem("2", "Task 2", false, 0L),
            TodoItem("3", "Task 3", true, 0L)
        )

        repository.clearCompleted()
        assertEquals(1, storage.tasks.size)
        assertEquals("2", storage.tasks[0].id)
    }

    @Test
    fun `reorderTasks changes list order and preserves unmentioned tasks`() = runTest {
        val t1 = TodoItem("1", "T1", false, 0L)
        val t2 = TodoItem("2", "T2", false, 0L)
        val t3 = TodoItem("3", "T3", false, 0L)
        storage.tasks = listOf(t1, t2, t3)

        repository.reorderTasks(listOf("3", "1"))

        assertEquals(listOf("3", "1", "2"), storage.tasks.map { it.id })
    }

    @Test
    fun `observeTasks emits updated tasks`() = runTest {
        repository.addTask("Task A")
        val observed = repository.observeTasks().first()
        assertEquals(1, observed.size)
        assertEquals("Task A", observed[0].text)
    }
}
