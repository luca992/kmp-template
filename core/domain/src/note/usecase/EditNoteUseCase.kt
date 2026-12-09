package org.example.app.domain.note.usecase

import dev.zacsweers.metro.Inject
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.NoteSync

/** Saves the edit on this device, which works offline, then syncs it once the server is reachable. */
@Inject
class EditNoteUseCase(private val repository: NoteRepository, private val sync: NoteSync) {
    suspend operator fun invoke(noteId: String, title: String, body: String) {
        repository.update(noteId, title, body)
        sync.requestSync()
    }
}
