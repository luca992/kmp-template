package org.example.app.server.notes.usecase

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.example.app.domain.note.NoteLimits
import org.example.app.server.notes.NoteStore
import org.example.app.server.notes.record
import kotlin.test.Test
import kotlin.test.assertEquals

class AcceptNotesUseCaseTest {
    private val store = NoteStore()
    private val acceptNotes = AcceptNotesUseCase(store)

    @Test
    fun anOlderRecordDoesNotReplaceANewerOneAndTheNewerOneIsSentAgain() = runTest {
        store.transaction { put(record(updatedAt = 2, title = "Newer")) }
        val received = async { store.subscribe().take(2).toList() }
        yield()

        assertEquals(emptySet(), acceptNotes([record(updatedAt = 1, title = "Older")]))

        assertEquals([["Newer"], ["Newer"]], received.await().map { batch -> batch.map { it.title } })
    }

    @Test
    fun recordsBeyondTheLimitsAreRefused() = runTest {
        store.transaction { repeat(NoteLimits.MAX_NOTES) { put(record(id = "$it")) } }

        val refused = acceptNotes([
            record(id = "one too many"),
            record(id = "0", updatedAt = 2, title = "x".repeat(NoteLimits.MAX_TITLE_LENGTH + 1)),
        ])

        assertEquals(setOf("one too many", "0"), refused)
    }

    @Test
    fun aDeletionMakesRoomForANewNoteInTheSamePush() = runTest {
        store.transaction { repeat(NoteLimits.MAX_NOTES) { put(record(id = "$it")) } }

        val refused = acceptNotes([record(id = "new", updatedAt = 2), record(id = "0", updatedAt = 2, deleted = true)])

        assertEquals(emptySet(), refused)
    }
}
