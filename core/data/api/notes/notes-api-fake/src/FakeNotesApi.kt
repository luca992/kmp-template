package org.example.app.api.notes.fake

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.example.app.api.notes.ServerNotes
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NotesApi
import org.example.app.domain.note.NotesEvent
import org.example.app.domain.note.PushResult

/** A server held in memory for the life of the app, so syncing always succeeds without a network. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class FakeNotesApi : NotesApi {
    private val server = ServerNotes()

    override suspend fun push(records: List<NoteRecord>): PushResult = PushResult.Pushed(server.accept(records))

    override fun subscribe(): Flow<NotesEvent> = server.subscribe().map(NotesEvent::Notes)
}
