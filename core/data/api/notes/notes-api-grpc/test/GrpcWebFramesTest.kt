package org.example.app.api.notes.grpc

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class GrpcWebFramesTest {
    @Test
    fun aResponseArrivingInPiecesGivesEachMessageThenTheStatus() {
        val body = grpcWebFrame(byteArrayOf(1, 2)) + grpcWebFrame(byteArrayOf(3)) + trailers("grpc-status: 0\r\n")
        val reader = GrpcWebFrameReader()

        val frames = body.toList().chunked(3).flatMap { reader.read(it.toByteArray()) }

        assertContentEquals(byteArrayOf(1, 2), assertIs<GrpcWebFrame.Message>(frames[0]).bytes)
        assertContentEquals(byteArrayOf(3), assertIs<GrpcWebFrame.Message>(frames[1]).bytes)
        assertEquals(0, assertIs<GrpcWebFrame.Status>(frames[2]).code)
    }

    @Test
    fun aStatusOtherThanOkFailsTheCall() {
        val status = GrpcWebFrameReader().read(trailers("grpc-status:14\r\ngrpc-message:unavailable\r\n")).single()

        val failure = assertFailsWith<GrpcWebException> { assertIs<GrpcWebFrame.Status>(status).check() }

        assertEquals(14, failure.code)
    }

    private fun trailers(lines: String): ByteArray {
        val content = lines.encodeToByteArray()
        return byteArrayOf(0x80.toByte(), 0, 0, 0, content.size.toByte()) + content
    }
}
