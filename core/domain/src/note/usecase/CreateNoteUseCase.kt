package org.example.app.domain.note.usecase

import dev.zacsweers.metro.Inject
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.NoteSync

@MustUseReturnValues
@Inject
class CreateNoteUseCase(private val repository: NoteRepository, private val sync: NoteSync) {
    /** Creates an empty note on this device, then syncs it, unless [NoteLimits.MAX_NOTES] notes exist. */
    suspend operator fun invoke(): CreateNoteResult {
        if (repository.count() >= NoteLimits.MAX_NOTES) return TooManyNotes
        return CreateNoteResult.Created(repository.create().also { sync.requestSync() })
    }
}

/** How [CreateNoteUseCase] ends. */
sealed interface CreateNoteResult {
    data class Created(val note: Note) : CreateNoteResult

    /** [NoteLimits.MAX_NOTES] notes exist already. */
    data object TooManyNotes : CreateNoteResult
}
