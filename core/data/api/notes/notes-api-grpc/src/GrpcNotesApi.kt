package org.example.app.api.notes.grpc

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.timeout
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.NotesApi
import org.example.app.api.notes.proto.HEARTBEAT_INTERVAL
import org.example.app.api.notes.proto.NOTES_PER_MESSAGE
import org.example.app.api.notes.proto.Note
import org.example.app.api.notes.proto.Notes
import org.example.app.api.notes.proto.PushRequest
import org.example.app.api.notes.proto.PushResponse
import org.example.app.api.notes.proto.SubscribeRequest
import org.example.app.api.notes.proto.toProto
import org.example.app.api.notes.proto.toRecord
import org.example.app.domain.config.AppConfig
import org.example.app.domain.config.ServerAddress

@BindingContainer
@ContributesTo(AppScope::class)
@Suppress("unused") // Used by Metro.
object GrpcNotesBindings {
    /** A NotesApi that calls the server [AppConfig.notesServer] names. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideNotesApi(config: AppConfig): NotesApi {
        val server = requireNotNull(config.notesServer) { "A variant that depends on core/data/api/notes/notes-api-grpc sets AppConfig.notesServer." }
        return GrpcNotesApi(notesServiceCalls(server))
    }
}

/** Calls NotesService with the gRPC transport the platform has. */
private class GrpcNotesApi(private val service: NotesServiceCalls) : NotesApi {
    override suspend fun push(records: List<NoteRecord>): Set<String> =
        records.chunked(NOTES_PER_MESSAGE).flatMapTo(mutableSetOf()) { chunk ->
            service.push(PushRequest(chunk.map(NoteRecord::toProto))).refused_ids
        }

    /** Joins each list the server split across messages, and treats a silence longer than its heartbeat as a lost connection. */
    @OptIn(FlowPreview::class)
    override fun subscribe(): Flow<List<NoteRecord>> = flow {
        val list = mutableListOf<NoteRecord>()
        service.subscribe(SubscribeRequest()).timeout(HEARTBEAT_INTERVAL * 3).collect { message ->
            list += message.notes.map(Note::toRecord)
            if (!message.continued) {
                emit(list.toList())
                list.clear()
            }
        }
    }
}

/** NotesService's calls, made with the platform's gRPC transport. */
internal interface NotesServiceCalls {
    suspend fun push(request: PushRequest): PushResponse

    fun subscribe(request: SubscribeRequest): Flow<Notes>
}

internal expect fun notesServiceCalls(server: ServerAddress): NotesServiceCalls
