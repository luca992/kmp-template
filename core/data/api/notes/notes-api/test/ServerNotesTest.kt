package org.example.app.api.notes

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals

class ServerNotesTest {
    private val notes = ServerNotes()

    @Test
    fun aSubscriberReceivesEveryNoteThenEachChange() = runTest {
        notes.accept([record(id = "a", updatedAt = 1)])
        val received = async { notes.subscribe().take(2).toList() }
        yield()

        notes.accept([record(id = "b", updatedAt = 1)])

        assertEquals([["a"], ["b"]], received.await().map { batch -> batch.map { it.id } })
    }

    @Test
    fun anOlderRecordDoesNotReplaceANewerOneAndTheNewerOneIsSentAgain() = runTest {
        notes.accept([record(updatedAt = 2, title = "Newer")])
        val received = async { notes.subscribe().take(2).toList() }
        yield()

        notes.accept([record(updatedAt = 1, title = "Older")])

        assertEquals([["Newer"], ["Newer"]], received.await().map { batch -> batch.map { it.title } })
    }

    @Test
    fun aSubscriberThatStopsReadingHoldsUpNoPush() = runTest {
        launch { notes.subscribe().collect { awaitCancellation() } }
        yield()

        repeat(500) { notes.accept([record(id = "$it", updatedAt = 1)]) }

        assertEquals(500, notes.subscribe().first().size)
        coroutineContext.cancelChildren()
    }


    private fun record(id: String = "a", updatedAt: Long, title: String = "") =
        NoteRecord(id, title, body = "", updatedAtEpochMillis = updatedAt, deleted = false)
}
