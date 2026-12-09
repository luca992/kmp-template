package org.example.app.domain.note

import kotlinx.coroutines.flow.Flow

/**
 * The server's copy of the notes. Each call returns how it ended, which callers must handle; only bugs and
 * cancellation throw. A variant chooses its implementation by depending on its module.
 */
@MustUseReturnValues
interface NotesApi {
    /** Sends [records] to the server, which keeps each one only if it is newer than its own copy. */
    suspend fun push(records: List<NoteRecord>): PushResult

    /**
     * Every note the server has, deleted ones included, as the first event, then each change as the server accepts
     * it. When the connection ends, the last event says why.
     */
    fun subscribe(): Flow<NotesEvent>
}

/** A note as the server stores it. A deleted note stays as a record, so other devices learn of the deletion. */
data class NoteRecord(
    val id: String,
    val title: String,
    val body: String,
    val updatedAtEpochMillis: Long,
    val deleted: Boolean,
)
