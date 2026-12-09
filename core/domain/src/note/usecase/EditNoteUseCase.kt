package org.example.app.domain.note.usecase

import dev.zacsweers.metro.Inject
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.NoteSync

/**
 * Saves the edit on this device, which works offline, then syncs it once the server is reachable. Text past
 * [NoteLimits] is cut off.
 */
@Inject
class EditNoteUseCase(private val repository: NoteRepository, private val sync: NoteSync) {
    suspend operator fun invoke(noteId: String, title: String, body: String) {
        repository.update(noteId, title.take(NoteLimits.MAX_TITLE_LENGTH), body.take(NoteLimits.MAX_BODY_LENGTH))
        sync.requestSync()
    }
}
