package org.example.app.data.note

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.ServerNotes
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
        assertFails { syncer.sync() }

        api.online = true
        syncer.sync()

        assertEquals(["Written offline"], serverTitles())
    }

    @Test
    fun aNewerChangeFromAnotherDeviceReplacesTheLocalCopy() = runTest {
        val note = repository.create()
        syncer.sync()
        server.accept([fromAnotherDevice(note.id, "From another device", updatedAt = 2_000)])

        syncer.sync()

        assertEquals("From another device", repository.note(note.id).first()?.title)
    }

    @Test
    fun anEditMadeWhileAPullRunsIsKeptAndSentNext() = runTest {
        val note = repository.create()
        syncer.sync()
        server.accept([fromAnotherDevice(note.id, "From another device", updatedAt = 2_000)])
        api.whilePulling = {
            clock.now = Instant.fromEpochMilliseconds(3_000)
            repository.update(note.id, "Typed during the pull", "")
        }

        syncer.sync()
        api.whilePulling = {}
        syncer.sync()

        assertEquals("Typed during the pull", repository.note(note.id).first()?.title)
        assertEquals(["Typed during the pull"], serverTitles())
    }

    @Test
    fun anEditWinsOverTheVersionItReplacesWhenThatDevicesClockIsAhead() = runTest {
        val note = repository.create()
        syncer.sync()
        server.accept([fromAnotherDevice(note.id, "From a clock ahead", updatedAt = 60_000)])
        syncer.sync()

        repository.update(note.id, "Edited after it", "")
        syncer.sync()

        assertEquals(["Edited after it"], serverTitles())
    }

    @Test
    fun aDeletionReachesTheServer() = runTest {
        val note = repository.create()
        syncer.sync()

        repository.delete(note.id)
        syncer.sync()

        assertTrue(server.changesAfter(0).records.single().deleted)
    }

    @Test
    fun aNoteDeletedOnAnotherDeviceIsDeletedHere() = runTest {
        val note = repository.create()
        syncer.sync()
        server.accept([fromAnotherDevice(note.id, "", updatedAt = 2_000, deleted = true)])

        syncer.sync()

        assertEquals([], repository.notes.first())
    }

    private suspend fun serverTitles() = server.changesAfter(0).records.map { it.title }

    private fun fromAnotherDevice(id: String, title: String, updatedAt: Long, deleted: Boolean = false) =
        NoteRecord(id, title, body = "", updatedAtEpochMillis = updatedAt, deleted = deleted)
}
