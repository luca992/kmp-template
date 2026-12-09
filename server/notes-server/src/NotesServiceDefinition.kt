package org.example.app.server.notes

import com.squareup.wire.ProtoAdapter
import com.squareup.wire.WireRpc
import io.grpc.MethodDescriptor
import io.grpc.MethodDescriptor.MethodType
import io.grpc.ServerServiceDefinition
import io.grpc.kotlin.ServerCalls
import kotlinx.coroutines.flow.channelFlow
import org.example.app.api.notes.proto.Notes
import org.example.app.api.notes.proto.NotesServiceServer
import org.example.app.api.notes.proto.PushRequest
import org.example.app.api.notes.proto.PushResponse
import org.example.app.api.notes.proto.SubscribeRequest
import java.io.InputStream
import kotlin.coroutines.EmptyCoroutineContext

/** [service] as a grpc-java service, which Armeria serves, at the paths notes.proto gives its methods. */
fun notesServiceDefinition(service: NotesServiceServer): ServerServiceDefinition {
    val push = method(NotesServiceServer::Push.name, MethodType.UNARY, PushRequest.ADAPTER, PushResponse.ADAPTER)
    val subscribe =
        method(NotesServiceServer::Subscribe.name, MethodType.SERVER_STREAMING, SubscribeRequest.ADAPTER, Notes.ADAPTER)
    return ServerServiceDefinition.builder(push.serviceName)
        .addMethod(ServerCalls.unaryServerMethodDefinition(EmptyCoroutineContext, push, service::Push))
        .addMethod(
            ServerCalls.serverStreamingServerMethodDefinition(EmptyCoroutineContext, subscribe) { request ->
                channelFlow { service.Subscribe(request, channel) }
            },
        )
        .build()
}

/** A method of NotesServiceServer at the path Wire recorded from notes.proto, sending Wire's messages. */
private fun <S : Any, R : Any> method(
    name: String,
    type: MethodType,
    request: ProtoAdapter<S>,
    response: ProtoAdapter<R>,
): MethodDescriptor<S, R> {
    val path = NotesServiceServer::class.java.methods.single { it.name == name }.getAnnotation(WireRpc::class.java).path
    return MethodDescriptor.newBuilder(WireMarshaller(request), WireMarshaller(response))
        .setType(type)
        .setFullMethodName(path.removePrefix("/"))
        .build()
}

/** Encodes a Wire-generated message for grpc-java. */
private class WireMarshaller<T : Any>(private val adapter: ProtoAdapter<T>) : MethodDescriptor.Marshaller<T> {
    override fun stream(value: T): InputStream = adapter.encode(value).inputStream()

    override fun parse(stream: InputStream): T = adapter.decode(stream)
}
