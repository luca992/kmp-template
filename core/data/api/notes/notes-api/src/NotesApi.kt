package org.example.app.api.notes

/** The server's copy of the notes. A variant chooses its implementation by depending on its module. */
interface NotesApi {
    /** Sends [records] to the server, which keeps each one only if it is newer than its own copy. */
    suspend fun push(records: List<NoteRecord>)

    /** The records the server accepted after [cursor], and the cursor to pass next time. */
    suspend fun pull(cursor: Long): NoteChanges
}

/** A note as the server stores it. A deleted note stays as a record, so other devices learn of the deletion. */
data class NoteRecord(
    val id: String,
    val title: String,
    val body: String,
    val updatedAtEpochMillis: Long,
    val deleted: Boolean,
)

data class NoteChanges(val records: List<NoteRecord>, val cursor: Long)
