package org.example.app.api.notes.grpc

import okio.IOException

/**
 * gRPC-Web's framing (https://github.com/grpc/grpc/blob/master/doc/PROTOCOL-WEB.md): each message is a flag byte, its
 * length as 4 big-endian bytes, and its bytes. The call's status comes last, as HTTP/1 header lines in a frame whose
 * flag has [TRAILERS_FLAG] set.
 */
internal fun grpcWebFrame(message: ByteArray): ByteArray =
    byteArrayOf(0, *message.size.toBigEndianBytes()) + message

/** Splits a gRPC-Web response body, which can arrive in pieces of any size, into its messages and its status. */
internal class GrpcWebFrameReader {
    private var pending = ByteArray(0)

    /** Adds the next [bytes] of the body and returns the frames they complete, in order. */
    fun read(bytes: ByteArray): List<GrpcWebFrame> {
        pending += bytes
        val frames = mutableListOf<GrpcWebFrame>()
        while (pending.size >= HEADER_SIZE) {
            val end = HEADER_SIZE + pending.readBigEndianInt(1)
            if (pending.size < end) break
            val content = pending.copyOfRange(HEADER_SIZE, end)
            val isTrailers = pending[0].toInt() and TRAILERS_FLAG != 0
            frames += if (isTrailers) GrpcWebFrame.Status.parse(content.decodeToString()) else GrpcWebFrame.Message(content)
            pending = pending.copyOfRange(end, pending.size)
        }
        return frames
    }
}

internal sealed interface GrpcWebFrame {
    class Message(val bytes: ByteArray) : GrpcWebFrame

    class Status(val code: Int, val message: String?) : GrpcWebFrame {
        /** Throws unless the call succeeded. */
        fun check() {
            if (code != 0) throw GrpcWebException(code, message)
        }

        companion {
            /** Reads `grpc-status` and `grpc-message` from header lines, as trailers and trailers-only responses send them. */
            fun parse(headerLines: String): Status {
                val headers = headerLines.lineSequence()
                    .mapNotNull { line -> line.split(':', limit = 2).takeIf { it.size == 2 } }
                    .associate { [name, value] -> name.trim().lowercase() to value.trim() }
                return from(headers::get)
            }

            fun from(header: (String) -> String?) =
                Status(code = header("grpc-status")?.toIntOrNull() ?: UNKNOWN, message = header("grpc-message"))
        }
    }
}

/** A gRPC call that ended with a status other than OK, and the server's [serverMessage] when it sent one. */
class GrpcWebException(val code: Int, val serverMessage: String?) : IOException("gRPC status $code: $serverMessage")

private const val HEADER_SIZE = 5
private const val TRAILERS_FLAG = 0x80
private const val UNKNOWN = 2

private fun Int.toBigEndianBytes() = ByteArray(4) { index -> (this shr (8 * (3 - index))).toByte() }

private fun ByteArray.readBigEndianInt(offset: Int) =
    (0..3).fold(0) { value, index -> (value shl 8) or (this[offset + index].toInt() and 0xFF) }
