package org.example.app.api.notes

import kotlinx.coroutines.flow.Flow

/** The server's copy of the notes. A variant chooses its implementation by depending on its module. */
interface NotesApi {
    /**
     * Sends [records] to the server, which keeps each one only if it is newer than its own copy. Returns the ids of the
     * records it refused for exceeding `NoteLimits`.
     */
    suspend fun push(records: List<NoteRecord>): Set<String>

    /**
     * Every note the server has, deleted ones included, as the first list, then each change as the server accepts it.
     * Throws or completes when the connection to the server ends.
     */
    fun subscribe(): Flow<List<NoteRecord>>
}

/** A note as the server stores it. A deleted note stays as a record, so other devices learn of the deletion. */
data class NoteRecord(
    val id: String,
    val title: String,
    val body: String,
    val updatedAtEpochMillis: Long,
    val deleted: Boolean,
)
