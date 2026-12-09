package org.example.app.server.notes

import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import org.example.app.api.notes.proto.HEARTBEAT_INTERVAL
import org.example.app.api.notes.proto.NOTES_PER_MESSAGE
import org.example.app.api.notes.proto.Note
import org.example.app.api.notes.proto.Notes
import org.example.app.api.notes.proto.NotesServiceServer
import org.example.app.api.notes.proto.PushRequest
import org.example.app.api.notes.proto.PushResponse
import org.example.app.api.notes.proto.SubscribeRequest
import org.example.app.api.notes.proto.toProto
import org.example.app.api.notes.proto.toRecord
import org.example.app.domain.note.NoteRecord
import org.example.app.server.notes.usecase.AcceptNotesUseCase

/** NotesService from notes.proto, over [store]. */
class NotesService(private val store: NoteStore, private val acceptNotes: AcceptNotesUseCase) : NotesServiceServer {
    override suspend fun Push(request: PushRequest): PushResponse =
        PushResponse(refused_ids = acceptNotes(request.notes.map(Note::toRecord)).toList())

    override suspend fun Subscribe(request: SubscribeRequest, response: SendChannel<Notes>) {
        merge(store.subscribe(), heartbeats()).collect { records ->
            val parts = records.map(NoteRecord::toProto).chunked(NOTES_PER_MESSAGE).ifEmpty { [emptyList()] }
            parts.forEachIndexed { index, part -> response.send(Notes(part, continued = index < parts.lastIndex)) }
        }
    }
}

private fun heartbeats() = flow {
    while (true) {
        delay(HEARTBEAT_INTERVAL)
        emit(emptyList<NoteRecord>())
    }
}
