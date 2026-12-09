package org.example.app.server.notes

import com.linecorp.armeria.common.HttpMethod
import com.linecorp.armeria.common.grpc.GrpcSerializationFormats
import com.linecorp.armeria.server.Server
import com.linecorp.armeria.server.cors.CorsService
import com.linecorp.armeria.server.grpc.GrpcService
import org.example.app.server.notes.usecase.AcceptNotesUseCase

/** Serves NotesService on [port]: plain gRPC to the Android, iOS and desktop apps, gRPC-Web to the web apps. */
fun notesServer(port: Int, store: NoteStore = NoteStore()): Server =
    Server.builder()
        .http(port)
        .service(
            GrpcService.builder()
                .addService(notesServiceDefinition(NotesService(store, AcceptNotesUseCase(store))))
                // Wire encodes the messages, so Armeria's protobuf JSON formats do not apply.
                .supportedSerializationFormats(GrpcSerializationFormats.PROTO, GrpcSerializationFormats.PROTO_WEB)
                .build(),
            // Web apps are served from other origins.
            CorsService.builderForAnyOrigin()
                .allowRequestMethods(HttpMethod.POST)
                .allowRequestHeaders("content-type", "x-grpc-web", "x-user-agent", "grpc-timeout")
                .exposeHeaders("grpc-status", "grpc-message")
                .newDecorator(),
        )
        .build()
