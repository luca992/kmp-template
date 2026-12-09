@file:OptIn(ExperimentalWasmJsInterop::class)

package org.example.app.api.notes.grpc

import com.squareup.wire.GrpcCall
import com.squareup.wire.GrpcClient
import com.squareup.wire.GrpcClientStreamingCall
import com.squareup.wire.GrpcMethod
import com.squareup.wire.GrpcServerStreamingCall
import com.squareup.wire.GrpcStreamingCall
import com.squareup.wire.MessageSource
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import okio.IOException
import okio.Timeout
import org.khronos.webgl.Uint8Array
import org.khronos.webgl.get
import org.khronos.webgl.set
import org.w3c.fetch.Headers
import org.w3c.fetch.RequestInit
import org.w3c.fetch.Response
import kotlin.js.Promise

/**
 * Wire's GrpcClient over gRPC-Web, with fetch, reading each response as it streams in. Browsers cannot stream a
 * request body, so it makes unary and server-streaming calls only.
 */
internal class GrpcWebClient(private val baseUrl: String) : GrpcClient() {
    override fun <S : Any, R : Any> newCall(method: GrpcMethod<S, R>): GrpcCall<S, R> = UnaryCall(method)

    override fun <S : Any, R : Any> newServerStreamingCall(method: GrpcMethod<S, R>): GrpcServerStreamingCall<S, R> =
        ServerStreamingCall(method)

    override fun <S : Any, R : Any> newStreamingCall(method: GrpcMethod<S, R>): GrpcStreamingCall<S, R> =
        throw UnsupportedOperationException(NO_REQUEST_STREAMING)

    override fun <S : Any, R : Any> newClientStreamingCall(method: GrpcMethod<S, R>): GrpcClientStreamingCall<S, R> =
        throw UnsupportedOperationException(NO_REQUEST_STREAMING)

    /** Sends [request] and passes each response message to [onMessage]. Throws unless the call ends with OK. */
    private suspend fun <S : Any, R : Any> call(
        method: GrpcMethod<S, R>,
        request: S,
        metadata: Map<String, String>,
        onMessage: suspend (R) -> Unit,
    ) {
        val headers = Headers().apply {
            append("content-type", "application/grpc-web+proto")
            append("x-grpc-web", "1")
            metadata.forEach { [name, value] -> append(name, value) }
        }
        val body = grpcWebFrame(method.requestAdapter.encode(request)).toUint8Array()
        val abort = AbortController()
        try {
            val response: Response = window.fetch(baseUrl + method.path, postRequest(headers, body, abort.signal)).await()
            if (!response.ok) throw IOException("HTTP ${response.status} from ${method.path}")
            // A call that ends before sending a message can put its status in the headers instead of a trailers frame.
            if (response.headers.has("grpc-status")) return GrpcWebFrame.Status.from(response.headers::get).check()

            val reader = bodyReader(response)
            val frames = GrpcWebFrameReader()
            while (true) {
                val chunk = reader.read().await()
                if (chunk.done) throw IOException("The connection closed before ${method.path} ended")
                for (frame in frames.read(chunk.value?.toByteArray() ?: continue)) {
                    when (frame) {
                        is GrpcWebFrame.Message -> onMessage(method.responseAdapter.decode(frame.bytes))
                        is GrpcWebFrame.Status -> return frame.check()
                    }
                }
            }
        } finally {
            // Ends the request when the call stops early; a finished request ignores it.
            abort.abort()
        }
    }

    private inner class UnaryCall<S : Any, R : Any>(override val method: GrpcMethod<S, R>) : GrpcCall<S, R> {
        override val timeout: Timeout = Timeout.NONE
        override var requestMetadata: Map<String, String> = emptyMap()
        override val responseMetadata: Map<String, String>? = null
        private var job: Job? = null
        private var canceled = false

        /** Runs in its own scope, so [cancel] stops this call and not the coroutine that made it. */
        override suspend fun execute(request: S): R = coroutineScope {
            job = coroutineContext.job
            var response: R? = null
            call(method, request, requestMetadata) { response = it }
            response ?: throw IOException("${method.path} ended without a response")
        }

        override fun executeBlocking(request: S): R = throw UnsupportedOperationException(NO_BLOCKING)

        override fun enqueue(request: S, callback: GrpcCall.Callback<S, R>) =
            throw UnsupportedOperationException(NO_BLOCKING)

        override fun cancel() {
            canceled = true
            job?.cancel()
        }

        override fun isCanceled() = canceled

        override fun isExecuted() = job != null

        override fun clone(): GrpcCall<S, R> = UnaryCall(method).also { it.requestMetadata = requestMetadata }
    }

    private inner class ServerStreamingCall<S : Any, R : Any>(
        override val method: GrpcMethod<S, R>,
    ) : GrpcServerStreamingCall<S, R> {
        override val timeout: Timeout = Timeout.NONE
        override var requestMetadata: Map<String, String> = emptyMap()
        override val responseMetadata: Map<String, String>? = null
        private var job: Job? = null
        private var canceled = false

        override suspend fun executeIn(scope: CoroutineScope, request: S): ReceiveChannel<R> {
            val responses = Channel<R>()
            job = scope.launch {
                val failure = runCatching { call(method, request, requestMetadata) { responses.send(it) } }.exceptionOrNull()
                responses.close(failure)
            }
            return responses
        }

        override fun executeBlocking(request: S): MessageSource<R> = throw UnsupportedOperationException(NO_BLOCKING)

        override fun cancel() {
            canceled = true
            job?.cancel()
        }

        override fun isCanceled() = canceled

        override fun isExecuted() = job != null

        override fun clone(): GrpcServerStreamingCall<S, R> =
            ServerStreamingCall(method).also { it.requestMetadata = requestMetadata }
    }
}

private const val NO_REQUEST_STREAMING = "Browsers cannot stream a request body."
private const val NO_BLOCKING = "Browsers cannot block; call execute from a coroutine."

/** A fetch response body's reader: https://streams.spec.whatwg.org/#default-reader-class */
private external interface BodyReader : JsAny {
    fun read(): Promise<BodyChunk>
}

/** Ends a fetch: https://dom.spec.whatwg.org/#interface-abortcontroller */
private external class AbortController : JsAny {
    val signal: JsAny

    fun abort()
}

private external interface BodyChunk : JsAny {
    val done: Boolean
    val value: Uint8Array?
}

@Suppress("unused") // The JavaScript code reads the parameters.
private fun bodyReader(response: Response): BodyReader = js("response.body.getReader()")

/** A POST's options. kotlinx-browser's RequestInit() sets every option it is not given to null, which fetch rejects. */
@Suppress("unused") // The JavaScript code reads the parameters.
private fun postRequest(headers: Headers, body: Uint8Array, signal: JsAny): RequestInit =
    js("({ method: 'POST', headers, body, signal })")

private fun ByteArray.toUint8Array() = Uint8Array(size).also { array -> forEachIndexed { index, byte -> array[index] = byte } }

private fun Uint8Array.toByteArray() = ByteArray(length) { this[it] }
