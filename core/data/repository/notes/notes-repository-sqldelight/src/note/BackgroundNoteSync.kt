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
import kotlinx.coroutines.launch
import org.example.app.domain.note.NoteSync
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Syncs when asked and every [periodicSync], to fetch other devices' changes. While the server is unreachable it
 * retries with a doubling delay, so changes made offline reach the server once it is back.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class BackgroundNoteSync(
    private val syncer: NoteSyncer,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val periodicSync: Duration = 30.seconds,
) : NoteSync {
    private val requests = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch { requests.consumeEach { syncUntilItSucceeds() } }
        scope.launch {
            while (true) {
                requestSync()
                delay(periodicSync)
            }
        }
    }

    override fun requestSync() {
        requests.trySend(Unit)
    }

    private suspend fun syncUntilItSucceeds() {
        var retryDelay = 1.seconds
        while (true) {
            try {
                syncer.sync()
                return
            } catch (_: Exception) {
                // Stops when sync itself is stopped; any other failure, a timeout included, is retried.
                currentCoroutineContext().ensureActive()
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(1.minutes)
            }
        }
    }
}
