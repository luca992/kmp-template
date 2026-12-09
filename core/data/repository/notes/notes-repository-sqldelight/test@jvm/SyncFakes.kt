package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.example.app.data.db.AppDatabase
import org.example.app.domain.note.NoteRecord
import org.example.app.domain.note.NotesApi
import org.example.app.domain.note.NotesEvent
import org.example.app.domain.note.PushResult
import org.example.app.server.notes.NoteStore
import org.example.app.server.notes.usecase.AcceptNotesUseCase
import java.util.Properties
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant

internal fun inMemoryDatabase() =
    AppDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), AppDatabase.Schema.synchronous()))

/** A NotesApi over a server's [store] that can't be reached while [online] is false. */
internal class SwitchableNotesApi(var store: NoteStore) : NotesApi {
    var online = true

    override suspend fun push(records: List<NoteRecord>): PushResult =
        if (online) PushResult.Pushed(AcceptNotesUseCase(store)(records)) else PushResult.Failed(Unreachable)

    override fun subscribe(): Flow<NotesEvent> = flow {
        if (online) emitAll(store.subscribe().map(NotesEvent::Notes)) else emit(NotesEvent.Failed(Unreachable))
    }
}

/** Stores [record] as another device's push would, and fails the test if the server refuses it. */
internal suspend fun NoteStore.pushFromAnotherDevice(record: NoteRecord) =
    assertEquals(emptySet(), AcceptNotesUseCase(this)([record]))

internal class SettableClock(var now: Instant = Instant.fromEpochMilliseconds(1_000)) : Clock {
    override fun now(): Instant = now
}
