package org.example.app.api.notes.fake

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NotesApi
import org.example.app.domain.note.NotesEvent
import org.example.app.domain.note.PushResult
import org.example.app.server.notes.NoteStore
import org.example.app.server.notes.usecase.AcceptNotesUseCase

/** A server held in memory for the life of the app, so syncing always succeeds without a network. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class FakeNotesApi : NotesApi {
    private val store = NoteStore()
    private val acceptNotes = AcceptNotesUseCase(store)

    override suspend fun push(records: List<NoteRecord>): PushResult = PushResult.Pushed(acceptNotes(records))

    override fun subscribe(): Flow<NotesEvent> = store.subscribe().map(NotesEvent::Notes)
}
