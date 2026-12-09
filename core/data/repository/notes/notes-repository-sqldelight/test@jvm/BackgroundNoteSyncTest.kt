package org.example.app.data.note

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.example.app.api.notes.ServerNotes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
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
        BackgroundNoteSync(NoteSyncer(database, api), scope = backgroundScope, periodicSync = 1.hours)
        delay(0.5.seconds)

        api.online = true
        delay(1.seconds)

        assertEquals(1, server.changesAfter(0).records.size)
    }
}
