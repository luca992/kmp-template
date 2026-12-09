package org.example.app.data.note

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.example.app.api.notes.ServerNotes
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NoteSyncer
import org.example.app.domain.note.PushResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class NoteSyncerTest {
    private val database = inMemoryDatabase()
    private val clock = SettableClock()
    private val repository = SqlDelightNoteRepository(database, clock)
    private val server = ServerNotes()
    private val api = SwitchableNotesApi(server)
    private val syncer = NoteSyncer(repository, api)

    @Test
    fun anEditMadeWhileTheServerIsUnreachableReachesItOnceItIsBack() = runTest {
        api.online = false
        val note = repository.create()
        repository.update(note.id, "Written offline", "")
        assertIs<PushResult.Failed>(syncer.push())

        api.online = true
        push()

        assertEquals(["Written offline"], serverTitles())
    }

    @Test
    fun aNewerChangeFromAnotherDeviceReplacesTheLocalCopy() = runTest {
        val note = repository.create()
        push()

        receiveWhile { server.accept([fromAnotherDevice(note.id, "From another device", updatedAt = 2_000)]) }

        assertEquals("From another device", repository.note(note.id).first()?.title)
    }

    @Test
    fun aLocalChangeNewerThanTheServersIsKeptAndSentNext() = runTest {
        val note = repository.create()
        push()
        clock.now = Instant.fromEpochMilliseconds(3_000)
        repository.update(note.id, "Typed before the server's version arrived", "")

        receiveWhile { server.accept([fromAnotherDevice(note.id, "From another device", updatedAt = 2_000)]) }
        push()

        assertEquals("Typed before the server's version arrived", repository.note(note.id).first()?.title)
        assertEquals(["Typed before the server's version arrived"], serverTitles())
    }

    @Test
    fun anEditWinsOverTheVersionItReplacesWhenThatDevicesClockIsAhead() = runTest {
        val note = repository.create()
        push()
        receiveWhile { server.accept([fromAnotherDevice(note.id, "From a clock ahead", updatedAt = 60_000)]) }

        repository.update(note.id, "Edited after it", "")
        push()

        assertEquals(["Edited after it"], serverTitles())
    }

    @Test
    fun aDeletionReachesTheServer() = runTest {
        val note = repository.create()
        push()

        repository.delete(note.id)
        push()

        assertTrue(server.subscribe().first().single().deleted)
    }

    @Test
    fun aNoteDeletedOnAnotherDeviceIsDeletedHere() = runTest {
        val note = repository.create()
        push()

        receiveWhile { server.accept([fromAnotherDevice(note.id, "", updatedAt = 2_000, deleted = true)]) }

        assertEquals([], repository.notes.first())
    }

    @Test
    fun aNoteTheServerLostIsSentAgainOnceItReconnects() = runTest {
        val note = repository.create()
        push()
        val restarted = ServerNotes()
        api.server = restarted

        receiveWhile {}
        push()

        assertEquals([note.id], restarted.subscribe().first().map { it.id })
    }

    @Test
    fun aNoteTheServerRefusesStaysUnsyncedUntilItFits() = runTest {
        val note = repository.create()
        repository.update(note.id, "x".repeat(NoteLimits.MAX_TITLE_LENGTH + 1), "")
        push()
        assertEquals([], serverTitles())

        repository.update(note.id, "Short enough", "")
        push()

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

    /** Pushes the notes the server lacks, which must reach it. */
    private suspend fun push() = assertIs<PushResult.Pushed>(syncer.push())

    private suspend fun serverTitles() = server.subscribe().first().map { it.title }

    private fun fromAnotherDevice(id: String, title: String, updatedAt: Long, deleted: Boolean = false) =
        NoteRecord(id, title, body = "", updatedAtEpochMillis = updatedAt, deleted = deleted)
}
