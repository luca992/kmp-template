package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.example.app.api.notes.NoteRecord
import org.example.app.api.notes.NotesApi
import org.example.app.api.notes.ServerNotes
import org.example.app.data.db.AppDatabase
import java.util.Properties
import kotlin.time.Clock
import kotlin.time.Instant

internal fun inMemoryDatabase() =
    AppDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), AppDatabase.Schema.synchronous()))

/** A NotesApi over an in-memory [server] that throws, as an unreachable server does, while [online] is false. */
internal class SwitchableNotesApi(var server: ServerNotes) : NotesApi {
    var online = true

    override suspend fun push(records: List<NoteRecord>): Set<String> {
        check(online) { UNREACHABLE }
        return server.accept(records)
    }

    override fun subscribe(): Flow<List<NoteRecord>> = flow {
        check(online) { UNREACHABLE }
        server.subscribe().collect(::emit)
    }
}

private const val UNREACHABLE = "The server is unreachable"

internal class SettableClock(var now: Instant = Instant.fromEpochMilliseconds(1_000)) : Clock {
    override fun now(): Instant = now
}
