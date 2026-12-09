package org.example.app.data.note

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
import org.example.app.domain.note.NoteRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SqlDelightNoteRepository(
    database: AppDatabase,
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

    /** Keeps the note as a record marked deleted until the deletion is pushed. */
    override suspend fun delete(id: String) {
        queries.markDeleted(clock.now().toEpochMilliseconds(), id)
    }
}

private fun toNote(id: String, title: String, body: String, updatedAtEpochMillis: Long, synced: Long) =
    Note(id, title, body, Instant.fromEpochMilliseconds(updatedAtEpochMillis), synced = synced == 1L)
