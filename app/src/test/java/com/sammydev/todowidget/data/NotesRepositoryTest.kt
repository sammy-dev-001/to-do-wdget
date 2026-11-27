package com.sammydev.todowidget.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class NotesRepositoryTest {

    private lateinit var dao: NoteDao
    private lateinit var repository: NotesRepository

    @Before
    fun setup() {
        dao = mockk(relaxed = true)
        repository = NotesRepository(dao)
    }

    @Test
    fun `save delegates to saveAndPinTransactional with updated timestamp`() = runTest {
        val note = NoteItem("1", "title", "body", createdAt = 1000L, updatedAt = 1000L)
        repository.save(note)

        coVerify {
            dao.saveAndPinTransactional(
                match {
                    it.id == "1" && it.updatedAt > 1000L
                }
            )
        }
    }

    @Test
    fun `setPin delegates to setPinTransactional`() = runTest {
        repository.setPin("1", true)
        coVerify { dao.setPinTransactional("1", true) }

        repository.setPin(null, false)
        coVerify { dao.setPinTransactional(null, false) }
    }

    @Test
    fun `delete delegates to deleteById`() = runTest {
        repository.delete("123")
        coVerify { dao.deleteById("123") }
    }

    @Test
    fun `getById delegates to dao`() = runTest {
        val note = NoteItem("1", "title", "body")
        coEvery { dao.getById("1") } returns note

        val result = repository.getById("1")
        assertEquals(note, result)
    }

    @Test
    fun `observePinned delegates to dao`() = runTest {
        val pinned = NoteItem("2", "Pinned", "Body", isPinned = true)
        coEvery { dao.observePinned() } returns flowOf(pinned)

        assertEquals(pinned, repository.observePinned().first())
    }
}
