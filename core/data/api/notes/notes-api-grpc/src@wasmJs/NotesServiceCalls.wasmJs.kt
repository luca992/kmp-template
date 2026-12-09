package org.example.app.api.notes.grpc

import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import org.example.app.api.notes.proto.GrpcNotesServiceClient
import org.example.app.api.notes.proto.Notes
import org.example.app.api.notes.proto.PushRequest
import org.example.app.api.notes.proto.SubscribeRequest
import org.example.app.domain.config.ServerAddress
import org.example.app.domain.error.CallFailure

/** Calls the server over gRPC-Web, which browsers can send, through the client Wire generates. */
internal actual fun notesServiceCalls(server: ServerAddress): NotesServiceCalls {
    val scheme = if (server.tls) "https" else "http"
    val service = GrpcNotesServiceClient(GrpcWebClient(baseUrl = "$scheme://${server.host}:${server.port}"))
    return object : NotesServiceCalls {
        override suspend fun push(request: PushRequest) = service.Push().execute(request)

        override fun subscribe(request: SubscribeRequest): Flow<Notes> = channelFlow {
            service.Subscribe().executeIn(this, request).consumeEach { send(it) }
        }
    }
}

internal actual fun Exception.toCallFailure(): CallFailure =
    if (this is GrpcWebException) callFailure(code, serverMessage) else Unreachable
