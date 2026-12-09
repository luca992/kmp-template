package org.example.app.domain.note.usecase

import dev.zacsweers.metro.Inject
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.NoteSync

/** Deletes the note on this device, then syncs the deletion. */
@Inject
class DeleteNoteUseCase(private val repository: NoteRepository, private val sync: NoteSync) {
    suspend operator fun invoke(noteId: String) {
        repository.delete(noteId)
        sync.requestSync()
    }
}
