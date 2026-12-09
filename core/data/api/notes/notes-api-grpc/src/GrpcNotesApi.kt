package org.example.app.api.notes.grpc

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.timeout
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
import org.example.app.domain.error.CallFailure
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NotesApi
import org.example.app.domain.note.NotesEvent
import org.example.app.domain.note.PushResult

@BindingContainer
@ContributesTo(AppScope::class)
@Suppress("unused") // Used by Metro.
object GrpcNotesBindings {
    /** A NotesApi that calls the server [AppConfig.notesServer] names. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideNotesApi(config: AppConfig): NotesApi {
        val server = requireNotNull(config.notesServer) {
            "A variant that depends on core/data/api/notes/notes-api-grpc sets AppConfig.notesServer."
        }
        return GrpcNotesApi(notesServiceCalls(server))
    }
}

/** Calls NotesService with the gRPC transport the platform has, and turns its failures into results. */
private class GrpcNotesApi(private val service: NotesServiceCalls) : NotesApi {
    override suspend fun push(records: List<NoteRecord>): PushResult = try {
        val refused = records.chunked(NOTES_PER_MESSAGE).flatMapTo(mutableSetOf()) { chunk ->
            service.push(PushRequest(chunk.map(NoteRecord::toProto))).refused_ids
        }
        PushResult.Pushed(refused)
    } catch (failure: Exception) {
        currentCoroutineContext().ensureActive()
        PushResult.Failed(failure.toCallFailure())
    }

    /**
     * Joins each list the server split across messages, and treats a silence longer than its heartbeat as a lost
     * connection.
     */
    @OptIn(FlowPreview::class)
    override fun subscribe(): Flow<NotesEvent> = flow {
        val list = mutableListOf<NoteRecord>()
        service.subscribe(SubscribeRequest()).timeout(HEARTBEAT_INTERVAL * 3).collect { message ->
            list += message.notes.map(Note::toRecord)
            if (!message.continued) {
                emit(NotesEvent.Notes(list.toList()))
                list.clear()
            }
        }
        // The subscription never ends on its own, so an end without a status is a lost connection.
        emit(NotesEvent.Failed(Unreachable))
    }.catch { failure ->
        if (failure !is Exception) throw failure
        emit(NotesEvent.Failed(failure.toCallFailure()))
    }
}

/** Unreachable when the server couldn't be reached or didn't answer in time; otherwise its explanation. */
internal fun callFailure(statusCode: Int, serverMessage: String?): CallFailure = when (statusCode) {
    DEADLINE_EXCEEDED, UNAVAILABLE -> Unreachable
    else -> CallFailure.Server(serverMessage)
}

/** Why a call failed: its gRPC status, or Unreachable when it ended without one. */
internal expect fun Exception.toCallFailure(): CallFailure

// https://grpc.io/docs/guides/status-codes/
private const val DEADLINE_EXCEEDED = 4
private const val UNAVAILABLE = 14

/** NotesService's calls, made with the platform's gRPC transport. */
internal interface NotesServiceCalls {
    suspend fun push(request: PushRequest): PushResponse

    fun subscribe(request: SubscribeRequest): Flow<Notes>
}

internal expect fun notesServiceCalls(server: ServerAddress): NotesServiceCalls
