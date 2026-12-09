package org.example.app.api.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The notes as a server keeps them: the most recently updated version of each note wins, and
 * subscribers receive every note, then the changes in the order the server accepted them. An older record sends the
 * server's version to subscribers again, so the device that sent it catches up.
 */
class ServerNotes {
    private val mutex = Mutex()
    private val notes = mutableMapOf<String, Positioned>()

    /** The position of the latest change. Subscribers read the changes after their own position. */
    private val lastPosition = MutableStateFlow(0L)

    suspend fun accept(records: List<NoteRecord>) = mutex.withLock {
        var position = lastPosition.value
        for (record in records) {
            val current = notes[record.id]?.record
            val winner = if (current == null || record.updatedAtEpochMillis > current.updatedAtEpochMillis) record else current
            notes[record.id] = Positioned(winner, ++position)
        }
        lastPosition.value = position
    }

    /**
     * Every note, then each change. A subscriber reads changes by position rather than receiving them from [accept], so
     * one that stops reading holds up no one.
     */
    fun subscribe(): Flow<List<NoteRecord>> = flow {
        var seen = -1L
        lastPosition.collect {
            val [records, position] = mutex.withLock {
                val changes = notes.values.filter { it.position > seen }.sortedBy { it.position }.map { it.record }
                changes to lastPosition.value
            }
            if (seen < 0 || records.isNotEmpty()) emit(records)
            seen = position
        }
    }

    private class Positioned(val record: NoteRecord, val position: Long)
}
