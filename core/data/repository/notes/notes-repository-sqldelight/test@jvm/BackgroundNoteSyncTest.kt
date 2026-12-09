package org.example.app.data.note

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.ServerNotes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class BackgroundNoteSyncTest {
    private val database = inMemoryDatabase()
    private val repository = SqlDelightNoteRepository(database, SettableClock())
    private val server = ServerNotes()
    private val api = SwitchableNotesApi(server)

    @Test
    fun aChangeMadeOfflineIsSentOnceTheServerIsBackWithoutAnotherRequest() = runTest {
        api.online = false
        repository.create()
        BackgroundNoteSync(NoteSyncer(database, api), scope = backgroundScope)
        delay(0.5.seconds)

        api.online = true
        delay(1.seconds)

        assertEquals(1, server.subscribe().first().size)
    }

    @Test
    fun aChangeFromAnotherDeviceArrivesWithoutARequest() = runTest {
        BackgroundNoteSync(NoteSyncer(database, api), scope = backgroundScope)
        delay(0.5.seconds)

        server.accept([NoteRecord("other", "From another device", "", updatedAtEpochMillis = 2_000, deleted = false)])
        delay(0.5.seconds)

        assertEquals(["From another device"], repository.notes.first().map { it.title })
    }
}
