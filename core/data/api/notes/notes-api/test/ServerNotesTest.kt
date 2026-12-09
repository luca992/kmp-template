package org.example.app.api.notes

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ServerNotesTest {
    private val notes = ServerNotes()

    @Test
    fun anOlderRecordDoesNotReplaceANewerOne() = runTest {
        notes.accept([record(updatedAt = 2, title = "Newer")])
        notes.accept([record(updatedAt = 1, title = "Older")])

        assertEquals(["Newer"], notes.changesAfter(0).records.map { it.title })
    }

    @Test
    fun aClientPullsOnlyWhatChangedAfterItsCursor() = runTest {
        notes.accept([record(id = "a", updatedAt = 1)])
        val cursor = notes.changesAfter(0).cursor
        notes.accept([record(id = "b", updatedAt = 1)])

        assertEquals(["b"], notes.changesAfter(cursor).records.map { it.id })
    }

    @Test
    fun aRejectedRecordSendsTheNewerOneBackToItsSender() = runTest {
        notes.accept([record(updatedAt = 2, title = "Newer")])
        val cursor = notes.changesAfter(0).cursor
        notes.accept([record(updatedAt = 1, title = "Older")])

        assertEquals(["Newer"], notes.changesAfter(cursor).records.map { it.title })
    }

    private fun record(id: String = "a", updatedAt: Long, title: String = "") =
        NoteRecord(id, title, body = "", updatedAtEpochMillis = updatedAt, deleted = false)
}
