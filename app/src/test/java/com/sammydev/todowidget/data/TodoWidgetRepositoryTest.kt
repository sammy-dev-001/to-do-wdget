package com.sammydev.todowidget.data

import androidx.glance.GlanceId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeTodoWidgetStorage : TodoWidgetStorage {
    var tasks = listOf<TodoItem>()

    override suspend fun getTasksDirect(glanceId: GlanceId): List<TodoItem> = tasks

    override suspend fun updateTasks(glanceId: GlanceId, updateBlock: (List<TodoItem>) -> List<TodoItem>) {
        tasks = updateBlock(tasks)
    }
}

class FakeGlanceId : GlanceId

class TodoWidgetRepositoryTest {

    private lateinit var storage: FakeTodoWidgetStorage
    private lateinit var repository: TodoWidgetRepository
    private val dummyGlanceId = FakeGlanceId()

    @Before
    fun setup() {
        storage = FakeTodoWidgetStorage()
        repository = TodoWidgetRepository(storage)
    }

    @Test
    fun `addTask adds task when below limit`() = runTest {
        val success = repository.addTask(dummyGlanceId, "Test Task")
        assertTrue(success)
        assertEquals(1, storage.tasks.size)
        assertEquals("Test Task", storage.tasks[0].text)
        assertFalse(storage.tasks[0].isCompleted)
    }

    @Test
    fun `addTask fails when at limit`() = runTest {
        for (i in 1..TodoConstraints.MAX_TASKS) {
            storage.tasks = storage.tasks + TodoItem(i.toString(), "Task $i", false, 0L)
        }
        
        val success = repository.addTask(dummyGlanceId, "Overflow Task")
        assertFalse(success)
        assertEquals(TodoConstraints.MAX_TASKS, storage.tasks.size)
    }

    @Test
    fun `addTask truncates long text`() = runTest {
        val longText = "A".repeat(TodoConstraints.MAX_TEXT_LENGTH + 50)
        repository.addTask(dummyGlanceId, longText)
        
        assertEquals(TodoConstraints.MAX_TEXT_LENGTH, storage.tasks[0].text.length)
    }

    @Test
    fun `toggleTaskCompletion toggles state`() = runTest {
        storage.tasks = listOf(TodoItem("1", "Task", false, 0L))
        
        repository.toggleTaskCompletion(dummyGlanceId, "1")
        assertTrue(storage.tasks[0].isCompleted)
        
        repository.toggleTaskCompletion(dummyGlanceId, "1")
        assertFalse(storage.tasks[0].isCompleted)
    }

    @Test
    fun `deleteTask removes specific task`() = runTest {
        storage.tasks = listOf(
            TodoItem("1", "Task 1", false, 0L),
            TodoItem("2", "Task 2", false, 0L)
        )
        
        repository.deleteTask(dummyGlanceId, "1")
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
        
        repository.clearCompleted(dummyGlanceId)
        assertEquals(1, storage.tasks.size)
        assertEquals("2", storage.tasks[0].id)
    }

    @Test
    fun `reorderTasks changes list order based on ids`() = runTest {
        val t1 = TodoItem("1", "T1", false, 0L)
        val t2 = TodoItem("2", "T2", false, 0L)
        val t3 = TodoItem("3", "T3", false, 0L)
        storage.tasks = listOf(t1, t2, t3)
        
        repository.reorderTasks(dummyGlanceId, listOf("3", "1", "2"))
        
        assertEquals("3", storage.tasks[0].id)
        assertEquals("1", storage.tasks[1].id)
        assertEquals("2", storage.tasks[2].id)
    }
}
