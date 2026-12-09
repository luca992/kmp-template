package org.example.app.server.notes

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.example.app.domain.note.NoteRecord
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteStoreTest {
    private val store = NoteStore()

    @Test
    fun aSubscriberReceivesEveryNoteThenEachChange() = runTest {
        store.transaction { put(record(id = "a")) }
        val received = async { store.subscribe().take(2).toList() }
        yield()

        store.transaction { put(record(id = "b")) }

        assertEquals([["a"], ["b"]], received.await().map { batch -> batch.map { it.id } })
    }

    @Test
    fun aSubscriberThatStopsReadingHoldsUpNoTransaction() = runTest {
        launch { store.subscribe().collect { awaitCancellation() } }
        yield()

        repeat(500) { store.transaction { put(record(id = "$it")) } }

        assertEquals(500, store.subscribe().first().size)
        coroutineContext.cancelChildren()
    }
}

internal fun record(id: String = "a", updatedAt: Long = 1, title: String = "", deleted: Boolean = false) =
    NoteRecord(id, title, body = "", updatedAtEpochMillis = updatedAt, deleted = deleted)
