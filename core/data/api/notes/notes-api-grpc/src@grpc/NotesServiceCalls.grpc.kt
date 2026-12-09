package org.example.app.api.notes.grpc

import com.squareup.wire.ProtoAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.io.Buffer
import kotlinx.io.Source
import kotlinx.io.readByteArray
import kotlinx.rpc.grpc.GrpcStatusException
import kotlinx.rpc.grpc.annotations.Grpc
import kotlinx.rpc.grpc.client.GrpcClient
import kotlinx.rpc.grpc.description
import kotlinx.rpc.grpc.marshaller.GrpcMarshaller
import kotlinx.rpc.grpc.marshaller.GrpcMarshallerConfig
import kotlinx.rpc.grpc.marshaller.GrpcMarshallerResolver
import kotlinx.rpc.grpc.status
import kotlinx.rpc.grpc.statusCode
import kotlinx.rpc.internal.utils.ExperimentalRpcApi
import kotlinx.rpc.withService
import org.example.app.api.notes.proto.Notes
import org.example.app.api.notes.proto.PushRequest
import org.example.app.api.notes.proto.PushResponse
import org.example.app.api.notes.proto.SubscribeRequest
import org.example.app.domain.config.ServerAddress
import org.example.app.domain.error.CallFailure
import kotlin.reflect.KType

/** Calls the server over plain gRPC with kotlinx-rpc, sending Wire's generated messages. */
@OptIn(ExperimentalRpcApi::class)
internal actual fun notesServiceCalls(server: ServerAddress): NotesServiceCalls {
    val client = GrpcClient(server.host, server.port) {
        credentials = if (server.tls) tls {} else plaintext()
        messageMarshallerResolver = WireMessages
    }
    val service = client.withService<NotesService>()
    return object : NotesServiceCalls {
        override suspend fun push(request: PushRequest) = service.push(request)

        override fun subscribe(request: SubscribeRequest) = service.subscribe(request)
    }
}

/** NotesService from notes.proto, as kotlinx-rpc calls it. Its names must match the proto's. */
@Grpc(protoPackage = "notes.v1")
internal interface NotesService {
    @Grpc.Method(name = "Push")
    suspend fun push(request: PushRequest): PushResponse

    @Grpc.Method(name = "Subscribe")
    fun subscribe(request: SubscribeRequest): Flow<Notes>
}

/** Encodes the messages NotesService sends and receives with the adapters Wire generates for them. */
@OptIn(ExperimentalRpcApi::class)
private object WireMessages : GrpcMarshallerResolver {
    private val marshallers = [PushRequest.ADAPTER, PushResponse.ADAPTER, SubscribeRequest.ADAPTER, Notes.ADAPTER]
        .associate { it.type to WireMarshaller(it) }

    override fun resolveOrNull(kType: KType): GrpcMarshaller<*>? = marshallers[kType.classifier]
}

@OptIn(ExperimentalRpcApi::class)
private class WireMarshaller<T : Any>(private val adapter: ProtoAdapter<T>) : GrpcMarshaller<T> {
    override fun encode(value: T, config: GrpcMarshallerConfig?): Source = Buffer().apply { write(adapter.encode(value)) }

    override fun decode(source: Source, config: GrpcMarshallerConfig?): T = adapter.decode(source.readByteArray())
}

internal actual fun Exception.toCallFailure(): CallFailure =
    if (this is GrpcStatusException) callFailure(status.statusCode.value, status.description) else Unreachable
