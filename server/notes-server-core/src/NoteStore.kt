package org.example.app.server.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.app.domain.note.NoteRecord

/**
 * The notes a server keeps, each at the position of its latest change. It only stores: what a server accepts is up to
 * the use cases that write to it.
 */
class NoteStore {
    private val mutex = Mutex()
    private val notes = mutableMapOf<String, Positioned>()
    private var liveNoteCount = 0

    /** The position of the latest change. Subscribers read the changes after their own position. */
    private val lastPosition = MutableStateFlow(0L)

    /** Runs [block] with no other transaction in between, and publishes its changes to subscribers when it ends. */
    suspend fun <T> transaction(block: Transaction.() -> T): T = mutex.withLock {
        val transaction = Transaction(lastPosition.value)
        transaction.block().also { lastPosition.value = transaction.position }
    }

    /**
     * Every note, then each change. A subscriber reads changes by position rather than receiving them from a
     * transaction, so one that stops reading holds up no one.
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

    inner class Transaction internal constructor(start: Long) {
        internal var position = start
            private set

        /** How many stored notes are not deleted. */
        val liveNotes: Int get() = liveNoteCount

        operator fun get(id: String): NoteRecord? = notes[id]?.record

        /** Stores [record] as the latest change, which subscribers receive even when the note already holds it. */
        fun put(record: NoteRecord) {
            liveNoteCount += record.isLive.count - (notes[record.id]?.record?.isLive ?: false).count
            notes[record.id] = Positioned(record, ++position)
        }
    }

    private class Positioned(val record: NoteRecord, val position: Long)
}

private val NoteRecord.isLive get() = !deleted

private val Boolean.count get() = if (this) 1 else 0
