package org.example.app.server.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.example.app.api.notes.grpc.GrpcNotesBindings
import org.example.app.api.notes.proto.NOTES_PER_MESSAGE
import org.example.app.api.notes.proto.Notes
import org.example.app.api.notes.proto.PushRequest
import org.example.app.api.notes.proto.SubscribeRequest
import org.example.app.api.notes.proto.toProto
import org.example.app.domain.config.AppConfig
import org.example.app.domain.config.ServerAddress
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NotesEvent
import org.example.app.domain.note.PushResult
import java.io.DataInputStream
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.ByteBuffer
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Calls the server as the apps do: plain gRPC with kotlinx-rpc, and gRPC-Web over HTTP/1.1 as browsers send it. The
 * calls cross a real network, so the tests run in real time.
 */
class NotesServerTest {
    private val server = notesServer(port = 0).apply { start().join() }
    private val api = GrpcNotesBindings.provideNotesApi(
        AppConfig("Test", "test", notesServer = ServerAddress("localhost", server.activeLocalPort(), tls = false)),
    )
    private val http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()

    @AfterTest
    fun stop() {
        server.stop().join()
    }

    @Test
    fun aSubscriberReceivesEveryNoteThenEachChange() = runBlocking {
        push([note("a", "First")])

        val received = notes()
            .onEach { if (it.any { record -> record.id == "a" }) push([note("b", "Second")]) }
            .take(2)
            .toList()

        assertEquals([["First"], ["Second"]], received.map { batch -> batch.map { it.title } })
    }

    @Test
    fun aListLongerThanOneMessageArrivesWhole() = runBlocking {
        push(List(NOTES_PER_MESSAGE * 2 + 1) { note("$it", "Note $it") })

        assertEquals(NOTES_PER_MESSAGE * 2 + 1, notes().first().size)
    }

    @Test
    fun aWebAppCanPushOverGrpcWeb() = runBlocking {
        val body = withContext(Dispatchers.IO) {
            grpcWeb("Push", PushRequest.ADAPTER.encode(PushRequest([note("web", "From a browser").toProto()])))
                .use { it.readAllBytes() }
        }

        assertContains(body.decodeToString(), Regex("grpc-status: ?0"))
        assertEquals(["From a browser"], notes().first().map { it.title })
    }

    @Test
    fun aWebAppReceivesTheStreamOverGrpcWeb() = runBlocking {
        push([note("a", "Streamed")])

        val first = withContext(Dispatchers.IO) {
            DataInputStream(grpcWeb("Subscribe", SubscribeRequest.ADAPTER.encode(SubscribeRequest()))).use { body ->
                body.readByte()
                Notes.ADAPTER.decode(ByteArray(body.readInt()).also(body::readFully))
            }
        }

        assertEquals(["Streamed"], first.notes.map { it.title })
    }

    /** Pushes [records] through the apps' gRPC client, which the server must accept whole. */
    private suspend fun push(records: List<NoteRecord>) =
        assertEquals(PushResult.Pushed(refused = []), api.push(records))

    /** Each list of notes the apps' gRPC client receives. */
    private fun notes() = api.subscribe().map { assertIs<NotesEvent.Notes>(it).records }

    /** Calls [method] as a browser does, and returns the response body. */
    private fun grpcWeb(method: String, message: ByteArray): InputStream {
        val frame = byteArrayOf(0) + ByteBuffer.allocate(4).putInt(message.size).array() + message
        val request = HttpRequest.newBuilder(URI("http://localhost:${server.activeLocalPort()}/notes.v1.NotesService/$method"))
            .header("content-type", "application/grpc-web+proto")
            .POST(HttpRequest.BodyPublishers.ofByteArray(frame))
            .build()
        return http.send(request, HttpResponse.BodyHandlers.ofInputStream()).body()
    }

    private fun note(id: String, title: String) =
        NoteRecord(id, title, body = "", updatedAtEpochMillis = 1, deleted = false)
}
