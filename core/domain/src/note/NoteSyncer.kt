package org.example.app.domain.note

import dev.zacsweers.metro.Inject

/** Moves notes between this device and the server, one way at a time. */
@MustUseReturnValues
@Inject
class NoteSyncer(private val repository: NoteRepository, private val api: NotesApi) {
    /** Sends the notes the server lacks. A note the server refuses stays unsynced, and goes with the next push. */
    suspend fun push(): PushResult {
        val unsynced = repository.unsynced()
        if (unsynced.isEmpty()) return PushResult.Pushed(refused = [])
        val result = api.push(unsynced)
        if (result is Pushed) repository.markSynced(unsynced.filterNot { it.id in result.refused })
        return result
    }

    /**
     * Stores the server's notes as they arrive, until the connection ends. [onConnected] runs once the server's first
     * list is stored, which shows it is reachable.
     */
    suspend fun receive(onConnected: () -> Unit) {
        var connected = false
        api.subscribe().collect { event ->
            when (event) {
                is Notes -> {
                    if (!connected) markNotesTheServerLacksUnsynced(event.records)
                    repository.saveServerVersions(event.records)
                    if (!connected) {
                        connected = true
                        onConnected()
                    }
                }
                // The caller reconnects, whatever the reason.
                is Failed -> Unit
            }
        }
    }

    /** The server keeps every note, deleted ones included, so a synced note missing from its list is one it lost. */
    private suspend fun markNotesTheServerLacksUnsynced(serverNotes: List<NoteRecord>) {
        repository.markUnsynced(repository.syncedIds() - serverNotes.mapTo(HashSet(), NoteRecord::id))
    }
}
