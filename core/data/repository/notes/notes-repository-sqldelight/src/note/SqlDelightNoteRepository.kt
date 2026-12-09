package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import org.example.app.data.db.AppDatabase
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NoteRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.example.app.data.db.Note as NoteRow

/** Keeps the notes in the app's SQLite database. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SqlDelightNoteRepository(
    private val database: AppDatabase,
    private val clock: Clock = Clock.System,
) : NoteRepository {
    private val queries = database.noteQueries

    override val notes: Flow<List<Note>> = queries.newestFirst(::toNote).asFlow().mapToList(Dispatchers.Default)

    override fun note(id: String): Flow<Note?> = queries.byId(id, ::toNote).asFlow().mapToOneOrNull(Dispatchers.Default)

    override suspend fun count(): Long = queries.count().awaitAsOne()

    override suspend fun create(): Note {
        val note = Note(id = Uuid.random().toString(), title = "", body = "", updatedAt = clock.now(), synced = false)
        queries.insert(note.id, note.title, note.body, note.updatedAt.toEpochMilliseconds())
        return note
    }

    override suspend fun update(id: String, title: String, body: String) {
        queries.update(title, body, clock.now().toEpochMilliseconds(), id)
    }

    override suspend fun delete(id: String) {
        queries.markDeleted(clock.now().toEpochMilliseconds(), id)
    }

    override suspend fun unsynced(): List<NoteRecord> = queries.unsynced().awaitAsList().map(NoteRow::toRecord)

    override suspend fun markSynced(records: List<NoteRecord>) = database.transaction {
        // Matching the time leaves a note changed since it was read unsynced, so its next push sends that change.
        records.forEach { (val id, val updatedAtEpochMillis) -> queries.markSynced(id, updatedAtEpochMillis) }
        queries.removeSyncedDeletions()
    }

    override suspend fun syncedIds(): Set<String> = queries.syncedIds().awaitAsList().toSet()

    override suspend fun markUnsynced(ids: Collection<String>) = database.transaction {
        ids.forEach { queries.markUnsynced(it) }
    }

    override suspend fun saveServerVersions(records: List<NoteRecord>) = database.transaction {
        records.forEach { (val id, val title, val body, val updatedAt = updatedAtEpochMillis, val deleted) ->
            if (deleted) {
                queries.applyServerDeletion(id, updatedAt)
            } else {
                queries.insertServerVersion(id, title, body, updatedAt)
                queries.applyServerVersion(title, body, updatedAt, id)
            }
        }
    }
}

private fun toNote(id: String, title: String, body: String, updatedAtEpochMillis: Long, synced: Long) =
    Note(id, title, body, Instant.fromEpochMilliseconds(updatedAtEpochMillis), synced = synced == 1L)

private fun NoteRow.toRecord() = NoteRecord(id, title, body, updated_at_epoch_millis, deleted = deleted == 1L)
