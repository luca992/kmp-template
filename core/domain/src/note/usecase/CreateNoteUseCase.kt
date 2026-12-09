package org.example.app.domain.note.usecase

import dev.zacsweers.metro.Inject
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.NoteSync

/** Creates an empty note on this device, then syncs it. */
@Inject
class CreateNoteUseCase(private val repository: NoteRepository, private val sync: NoteSync) {
    suspend operator fun invoke(): Note = repository.create().also { sync.requestSync() }
}
