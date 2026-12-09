package org.example.app.api.notes.fake

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import org.example.app.api.notes.NoteChanges
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.NotesApi
import org.example.app.api.notes.ServerNotes

/** A server held in memory for the life of the app, so syncing always succeeds without a network. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class FakeNotesApi : NotesApi {
    private val server = ServerNotes()

    override suspend fun push(records: List<NoteRecord>) = server.accept(records)

    override suspend fun pull(cursor: Long): NoteChanges = server.changesAfter(cursor)
}
