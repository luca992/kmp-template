package org.example.app.data.note

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.example.app.domain.note.BackgroundNoteSync
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NoteSyncer
import org.example.app.domain.note.ServerConnection.Connecting
import org.example.app.domain.note.ServerConnection.Offline
import org.example.app.domain.note.ServerConnection.Online
import org.example.app.server.notes.NoteStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class BackgroundNoteSyncTest {
    private val repository = SqlDelightNoteRepository(inMemoryDatabase(), SettableClock())
    private val store = NoteStore()
    private val api = SwitchableNotesApi(store)

    @Test
    fun aChangeMadeOfflineIsSentOnceTheServerIsBackWithoutAnotherRequest() = runTest {
        api.online = false
        repository.create()
        BackgroundNoteSync(NoteSyncer(repository, api), scope = backgroundScope)
        delay(0.5.seconds)

        api.online = true
        delay(1.seconds)

        assertEquals(1, store.subscribe().first().size)
    }

    @Test
    fun theConnectionIsOfflineUntilTheServerIsBack() = runTest {
        api.online = false
        val sync = BackgroundNoteSync(NoteSyncer(repository, api), scope = backgroundScope)

        assertEquals(Offline, sync.connection.first { it != Connecting })

        api.online = true

        assertEquals(Online, sync.connection.first { it != Offline })
    }

    @Test
    fun aChangeFromAnotherDeviceArrivesWithoutARequest() = runTest {
        BackgroundNoteSync(NoteSyncer(repository, api), scope = backgroundScope)
        delay(0.5.seconds)

        store.pushFromAnotherDevice(
            NoteRecord("other", "From another device", "", updatedAtEpochMillis = 2_000, deleted = false),
        )
        delay(0.5.seconds)

        assertEquals(["From another device"], repository.notes.first().map { it.title })
    }
}
