package org.example.app.data.note

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.example.app.domain.note.NoteSync
import org.example.app.domain.note.ServerConnection
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps a subscription to the server's notes open, and pushes local changes when asked and whenever the subscription
 * connects. While the server is unreachable both retry with a doubling delay, so changes made offline reach the server
 * once it is back. The subscription tells whether the server is reachable: it is online from the server's first list
 * until the subscription ends.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class BackgroundNoteSync(
    private val syncer: NoteSyncer,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : NoteSync {
    private val pushRequests = Channel<Unit>(Channel.CONFLATED)

    override val connection: StateFlow<ServerConnection>
        field = MutableStateFlow(Connecting)

    init {
        scope.launch { pushRequests.consumeEach { pushUntilItSucceeds() } }
        scope.launch { stayConnected() }
    }

    override fun requestSync() {
        pushRequests.trySend(Unit)
    }

    private suspend fun pushUntilItSucceeds() {
        val retryDelays = RetryDelays()
        while (!succeeds { withTimeout(PUSH_TIMEOUT) { syncer.push() } }) {
            // A new request ends the wait early: the subscription sends one when it connects.
            withTimeoutOrNull(retryDelays.next()) { pushRequests.receive() }
        }
    }

    /** The subscription ends when the connection does, so it is reopened for as long as the app runs. */
    private suspend fun stayConnected() {
        val retryDelays = RetryDelays()
        while (true) {
            succeeds {
                syncer.receive(onConnected = {
                    connection.value = Online
                    retryDelays.reset()
                    requestSync()
                })
            }
            connection.value = Offline
            delay(retryDelays.next())
        }
    }
}

private val PUSH_TIMEOUT = 30.seconds

/** Runs [attempt] and tells whether it succeeded. Rethrows only when sync itself is stopped. */
private suspend fun succeeds(attempt: suspend () -> Unit): Boolean = try {
    attempt()
    true
} catch (_: Exception) {
    currentCoroutineContext().ensureActive()
    false
}

/** Delays that double from a second to a minute. */
private class RetryDelays {
    private var next = FIRST_RETRY_DELAY

    fun next(): Duration = next.also { next = (it * 2).coerceAtMost(LAST_RETRY_DELAY) }

    fun reset() {
        next = FIRST_RETRY_DELAY
    }
}

private val FIRST_RETRY_DELAY = 1.seconds
private val LAST_RETRY_DELAY = 1.minutes
