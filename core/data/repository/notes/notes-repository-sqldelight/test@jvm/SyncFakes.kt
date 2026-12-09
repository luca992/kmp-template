package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import org.example.app.api.notes.NoteChanges
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.NotesApi
import org.example.app.api.notes.ServerNotes
import org.example.app.data.db.AppDatabase
import java.util.Properties
import kotlin.time.Clock
import kotlin.time.Instant

internal fun inMemoryDatabase() =
    AppDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), AppDatabase.Schema.synchronous()))

/** A NotesApi over an in-memory server that throws, as an unreachable server does, while [online] is false. */
internal class SwitchableNotesApi(private val server: ServerNotes) : NotesApi {
    var online = true

    /** Runs after the server answers a pull and before the device receives the answer. */
    var whilePulling: suspend () -> Unit = {}

    override suspend fun push(records: List<NoteRecord>) = whenOnline { server.accept(records) }

    override suspend fun pull(cursor: Long): NoteChanges = whenOnline { server.changesAfter(cursor).also { whilePulling() } }

    private inline fun <T> whenOnline(call: () -> T): T = if (online) call() else error("The server is unreachable")
}

internal class SettableClock(var now: Instant = Instant.fromEpochMilliseconds(1_000)) : Clock {
    override fun now(): Instant = now
}
