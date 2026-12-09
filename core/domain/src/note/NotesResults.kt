package org.example.app.domain.note

import org.example.app.domain.error.CallFailure

/** How [NotesApi.push] ends. */
sealed interface PushResult {
    /** The server has the records, except [refused]: the ids of those that exceed [NoteLimits]. */
    data class Pushed(val refused: Set<String>) : PushResult

    data class Failed(val failure: CallFailure) : PushResult
}

/** What [NotesApi.subscribe] sends. */
sealed interface NotesEvent {
    data class Notes(val records: List<NoteRecord>) : NotesEvent

    /** The connection ended. */
    data class Failed(val failure: CallFailure) : NotesEvent
}
