package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.zacsweers.metro.Inject
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.NotesApi
import org.example.app.data.db.AppDatabase
import org.example.app.data.db.Note

/** Moves notes between this device's database and the server, one way at a time. */
@Inject
class NoteSyncer(private val database: AppDatabase, private val api: NotesApi) {
    private val notes = database.noteQueries

    /** Sends the notes the server has not seen. A note the server refuses stays unsynced, and goes with the next push. */
    suspend fun push() {
        val unsynced = notes.unsynced().awaitAsList()
        if (unsynced.isEmpty()) return
        val refused = api.push(unsynced.map(Note::toRecord))
        database.transaction {
            // Matching the time leaves a note changed during the push unsynced, so the next push sends that change.
            unsynced.filterNot { it.id in refused }
                .forEach { (val id, val updatedAt = updated_at_epoch_millis) -> notes.markSynced(id, updatedAt) }
            notes.removeSyncedDeletions()
        }
    }

    /**
     * Stores the server's notes as they arrive, until the connection ends. [onConnected] runs once the server's first
     * list is stored, which shows it is reachable.
     */
    suspend fun receive(onConnected: () -> Unit) {
        var connected = false
        api.subscribe().collect { records ->
            database.transaction {
                if (!connected) markNotesTheServerLacksUnsynced(records)
                store(records)
            }
            if (!connected) {
                connected = true
                onConnected()
            }
        }
    }

    /** The server keeps every note, deleted ones included, so a synced note missing from its list is one it lost. */
    private suspend fun markNotesTheServerLacksUnsynced(serverNotes: List<NoteRecord>) {
        val onServer = serverNotes.mapTo(HashSet(), NoteRecord::id)
        notes.syncedIds().awaitAsList().filterNot { it in onServer }.forEach { notes.markUnsynced(it) }
    }

    private suspend fun store(records: List<NoteRecord>) {
        records.forEach { (val id, val title, val body, val updatedAt = updatedAtEpochMillis, val deleted) ->
            if (deleted) {
                notes.applyServerDeletion(id, updatedAt)
            } else {
                notes.insertServerVersion(id, title, body, updatedAt)
                notes.applyServerVersion(title, body, updatedAt, id)
            }
        }
    }
}

private fun Note.toRecord() = NoteRecord(id, title, body, updated_at_epoch_millis, deleted = deleted == 1L)
