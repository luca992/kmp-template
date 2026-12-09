package org.example.app.api.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRecord

/**
 * The notes as a server keeps them, within [NoteLimits]: the most recently updated version of each note wins, and
 * subscribers receive every note, then the changes in the order the server accepted them. An older record sends the
 * server's version to subscribers again, so the device that sent it catches up.
 */
class ServerNotes {
    private val mutex = Mutex()
    private val notes = mutableMapOf<String, Positioned>()
    private var liveNotes = 0

    /** The position of the latest change. Subscribers read the changes after their own position. */
    private val lastPosition = MutableStateFlow(0L)

    /** Returns the ids of the records it refused for exceeding [NoteLimits]. */
    suspend fun accept(records: List<NoteRecord>): Set<String> = mutex.withLock {
        val refused = mutableSetOf<String>()
        var position = lastPosition.value
        // Records for notes the server has go first, so a deletion makes room for a new note in the same push.
        for (record in records.sortedBy { it.id !in notes }) {
            val current = notes[record.id]?.record
            when {
                !record.fitsLimits() -> refused += record.id
                current != null && record.updatedAtEpochMillis <= current.updatedAtEpochMillis ->
                    notes[record.id] = Positioned(current, ++position)
                record.isLive && current?.isLive != true && liveNotes >= NoteLimits.MAX_NOTES -> refused += record.id
                else -> {
                    liveNotes += record.isLive.count - (current?.isLive ?: false).count
                    notes[record.id] = Positioned(record, ++position)
                }
            }
        }
        lastPosition.value = position
        refused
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

private val NoteRecord.isLive get() = !deleted

private val Boolean.count get() = if (this) 1 else 0

private fun NoteRecord.fitsLimits() =
    title.length <= NoteLimits.MAX_TITLE_LENGTH && body.length <= NoteLimits.MAX_BODY_LENGTH
