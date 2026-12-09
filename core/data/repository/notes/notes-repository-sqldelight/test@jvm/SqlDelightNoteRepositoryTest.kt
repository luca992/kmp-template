package org.example.app.data.note

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.example.app.data.db.AppDatabase
import java.util.Properties
import kotlin.io.path.createTempDirectory
import kotlin.io.path.div
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class SqlDelightNoteRepositoryTest {
    private val databaseUrl = "jdbc:sqlite:${createTempDirectory() / "test.db"}"
    private val clock = SteppingClock()

    private fun openRepository() = SqlDelightNoteRepository(
        AppDatabase(JdbcSqliteDriver(databaseUrl, Properties(), AppDatabase.Schema.synchronous())),
        clock,
    )

    @Test
    fun notesSurviveReopeningTheDatabase() = runTest {
        val note = openRepository().create()
        openRepository().update(note.id, "Title", "Body")

        val reloaded = openRepository().notes.first()

        assertEquals([note.copy(title = "Title", body = "Body", updatedAt = note.updatedAt + 1.minutes)], reloaded)
    }

    @Test
    @Suppress("SqlNoDataSourceInspection") // Hand-written SQL for the first schema version, which no .sq file holds now.
    fun aDatabaseFromTheFirstSchemaVersionKeepsItsNotesAfterTheUpgrade() = runTest {
        JdbcSqliteDriver(databaseUrl).use { driver ->
            driver.execute(null, "CREATE TABLE note (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL, updated_at_epoch_millis INTEGER NOT NULL)", 0)
            driver.execute(null, "INSERT INTO note VALUES ('kept', 'Before the upgrade', '', 0)", 0)
            driver.execute(null, "PRAGMA user_version = 1", 0)
        }

        assertEquals(["Before the upgrade"], openRepository().notes.first().map { it.title })
    }

    @Test
    fun theMostRecentlyUpdatedNoteComesFirst() = runTest {
        val repository = openRepository()
        val older = repository.create()
        val newer = repository.create()
        repository.update(older.id, "Edited", "")

        assertEquals([older.id, newer.id], repository.notes.first().map { it.id })
    }
}

private class SteppingClock : Clock {
    private var now = Instant.fromEpochMilliseconds(0)

    override fun now(): Instant = now.also { now += 1.minutes }
}
