package org.example.app.api.notes

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The notes as a server keeps them: the most recently updated version of each note wins, and every record it receives
 * gives the winner the next position in a log that clients pull from. A rejected record so sends the winner back to
 * the device that is out of date.
 */
class ServerNotes {
    private val mutex = Mutex()
    private val accepted = mutableMapOf<String, Accepted>()
    private var lastPosition = 0L

    suspend fun accept(records: List<NoteRecord>) = mutex.withLock {
        records.forEach { record ->
            val current = accepted[record.id]?.record
            val winner = if (current == null || record.updatedAtEpochMillis > current.updatedAtEpochMillis) record else current
            accepted[record.id] = Accepted(winner, ++lastPosition)
        }
    }

    suspend fun changesAfter(cursor: Long): NoteChanges = mutex.withLock {
        val records = accepted.values.filter { it.position > cursor }.sortedBy { it.position }.map { it.record }
        NoteChanges(records, cursor = lastPosition)
    }

    private class Accepted(val record: NoteRecord, val position: Long)
}
