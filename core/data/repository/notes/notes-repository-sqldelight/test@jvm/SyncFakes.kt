package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.example.app.api.notes.ServerNotes
import org.example.app.data.db.AppDatabase
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NotesApi
import org.example.app.domain.note.NotesEvent
import org.example.app.domain.note.PushResult
import java.util.Properties
import kotlin.time.Clock
import kotlin.time.Instant

internal fun inMemoryDatabase() =
    AppDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), AppDatabase.Schema.synchronous()))

/** A NotesApi over an in-memory [server] that can't be reached while [online] is false. */
internal class SwitchableNotesApi(var server: ServerNotes) : NotesApi {
    var online = true

    override suspend fun push(records: List<NoteRecord>): PushResult =
        if (online) PushResult.Pushed(server.accept(records)) else PushResult.Failed(Unreachable)

    override fun subscribe(): Flow<NotesEvent> = flow {
        if (online) emitAll(server.subscribe().map(NotesEvent::Notes)) else emit(NotesEvent.Failed(Unreachable))
    }
}

internal class SettableClock(var now: Instant = Instant.fromEpochMilliseconds(1_000)) : Clock {
    override fun now(): Instant = now
}
