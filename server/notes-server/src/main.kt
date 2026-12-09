package org.example.app.server.notes

fun main() {
    val server = notesServer(port = 50051)
    server.closeOnJvmShutdown()
    server.start().join()
    println("Serving NotesService over gRPC and gRPC-Web on port ${server.activeLocalPort()}")
}
