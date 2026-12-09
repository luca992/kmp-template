package org.example.app.server.notes.usecase

import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRecord
import org.example.app.server.notes.NoteStore

@MustUseReturnValues
class AcceptNotesUseCase(private val store: NoteStore) {
    /**
     * Stores the [records] a device pushed, in one transaction, and returns the ids of those refused for exceeding
     * [NoteLimits]. The most recently updated version of each note wins; an older record stores the server's version
     * again, so subscribers, the device that sent it among them, receive it.
     */
    suspend operator fun invoke(records: List<NoteRecord>): Set<String> = store.transaction {
        val refused = mutableSetOf<String>()
        // Records for notes the server has go first, so a deletion makes room for a new note in the same push.
        for (record in records.sortedBy { this[it.id] == null }) {
            val current = this[record.id]
            when {
                !record.fitsLimits() -> refused += record.id
                current != null && record.updatedAtEpochMillis <= current.updatedAtEpochMillis -> put(current)
                !record.deleted && current?.deleted != false && liveNotes >= NoteLimits.MAX_NOTES -> refused += record.id
                else -> put(record)
            }
        }
        refused
    }
}

private fun NoteRecord.fitsLimits() =
    title.length <= NoteLimits.MAX_TITLE_LENGTH && body.length <= NoteLimits.MAX_BODY_LENGTH
