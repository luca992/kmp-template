package org.example.app.data.note

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.ServerNotes
import org.example.app.domain.note.NoteLimits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlin.time.Instant

class NoteSyncerTest {
    private val database = inMemoryDatabase()
    private val clock = SettableClock()
    private val repository = SqlDelightNoteRepository(database, clock)
    private val server = ServerNotes()
    private val api = SwitchableNotesApi(server)
    private val syncer = NoteSyncer(database, api)

    @Test
    fun anEditMadeWhileTheServerIsUnreachableReachesItOnceItIsBack() = runTest {
        api.online = false
        val note = repository.create()
        repository.update(note.id, "Written offline", "")
        assertFails { syncer.push() }

        api.online = true
        syncer.push()

        assertEquals(["Written offline"], serverTitles())
    }

    @Test
    fun aNewerChangeFromAnotherDeviceReplacesTheLocalCopy() = runTest {
        val note = repository.create()
        syncer.push()

        receiveWhile { server.accept([fromAnotherDevice(note.id, "From another device", updatedAt = 2_000)]) }

        assertEquals("From another device", repository.note(note.id).first()?.title)
    }

    @Test
    fun aLocalChangeNewerThanTheServersIsKeptAndSentNext() = runTest {
        val note = repository.create()
        syncer.push()
        clock.now = Instant.fromEpochMilliseconds(3_000)
        repository.update(note.id, "Typed before the server's version arrived", "")

        receiveWhile { server.accept([fromAnotherDevice(note.id, "From another device", updatedAt = 2_000)]) }
        syncer.push()

        assertEquals("Typed before the server's version arrived", repository.note(note.id).first()?.title)
        assertEquals(["Typed before the server's version arrived"], serverTitles())
    }

    @Test
    fun anEditWinsOverTheVersionItReplacesWhenThatDevicesClockIsAhead() = runTest {
        val note = repository.create()
        syncer.push()
        receiveWhile { server.accept([fromAnotherDevice(note.id, "From a clock ahead", updatedAt = 60_000)]) }

        repository.update(note.id, "Edited after it", "")
        syncer.push()

        assertEquals(["Edited after it"], serverTitles())
    }

    @Test
    fun aDeletionReachesTheServer() = runTest {
        val note = repository.create()
        syncer.push()

        repository.delete(note.id)
        syncer.push()

        assertTrue(server.subscribe().first().single().deleted)
    }

    @Test
    fun aNoteDeletedOnAnotherDeviceIsDeletedHere() = runTest {
        val note = repository.create()
        syncer.push()

        receiveWhile { server.accept([fromAnotherDevice(note.id, "", updatedAt = 2_000, deleted = true)]) }

        assertEquals([], repository.notes.first())
    }

    @Test
    fun aNoteTheServerLostIsSentAgainOnceItReconnects() = runTest {
        val note = repository.create()
        syncer.push()
        val restarted = ServerNotes()
        api.server = restarted

        receiveWhile {}
        syncer.push()

        assertEquals([note.id], restarted.subscribe().first().map { it.id })
    }

    @Test
    fun aNoteTheServerRefusesStaysUnsyncedUntilItFits() = runTest {
        val note = repository.create()
        repository.update(note.id, "x".repeat(NoteLimits.MAX_TITLE_LENGTH + 1), "")
        syncer.push()
        assertEquals([], serverTitles())

        repository.update(note.id, "Short enough", "")
        syncer.push()

        assertEquals(["Short enough"], serverTitles())
    }

    /** Receives the server's notes, and the changes [change] makes, then stops. */
    private suspend fun TestScope.receiveWhile(change: suspend () -> Unit) {
        val receiving = launch { syncer.receive(onConnected = {}) }
        testScheduler.runCurrent()
        change()
        testScheduler.runCurrent()
        receiving.cancel()
    }

    private suspend fun serverTitles() = server.subscribe().first().map { it.title }

    private fun fromAnotherDevice(id: String, title: String, updatedAt: Long, deleted: Boolean = false) =
        NoteRecord(id, title, body = "", updatedAtEpochMillis = updatedAt, deleted = deleted)
}
