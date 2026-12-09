package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.Inject
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.NotesApi
import org.example.app.data.db.AppDatabase
import org.example.app.data.db.Note

/** One exchange with the server: sends the notes it has not seen, then stores its changes that are newer. */
@Inject
class NoteSyncer(database: AppDatabase, private val api: NotesApi) {
    private val notes = database.noteQueries
    private val syncState = database.syncStateQueries

    suspend fun sync() {
        push()
        pull()
    }

    private suspend fun push() {
        val unsynced = notes.unsynced().awaitAsList()
        if (unsynced.isEmpty()) return
        api.push(unsynced.map(Note::toRecord))
        // Matching the time leaves a note changed during the push unsynced, so the next sync sends that change.
        unsynced.forEach { (val id, val updatedAt = updated_at_epoch_millis) -> notes.markSynced(id, updatedAt) }
        notes.removeSyncedDeletions()
    }

    private suspend fun pull() {
        val (records, cursor) = api.pull(cursor = syncState.serverCursor().awaitAsOneOrNull() ?: 0)
        records.forEach { (val id, val title, val body, val updatedAt = updatedAtEpochMillis, val deleted) ->
            if (deleted) {
                notes.applyServerDeletion(id, updatedAt)
            } else {
                notes.insertServerVersion(id, title, body, updatedAt)
                notes.applyServerVersion(title, body, updatedAt, id)
            }
        }
        // Stored last: a pull that stops part way is repeated, and storing a record twice changes nothing.
        syncState.setServerCursor(cursor)
    }
}

private fun Note.toRecord() = NoteRecord(id, title, body, updated_at_epoch_millis, deleted = deleted == 1L)
