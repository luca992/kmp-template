package org.example.app.data.db

import app.cash.sqldelight.Transacter
import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.async.coroutines.awaitMigrate
import app.cash.sqldelight.async.coroutines.awaitQuery
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.worker.WebWorkerDriver
import kotlinx.browser.document
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.app.domain.config.AppConfig
import org.w3c.dom.MODULE
import org.w3c.dom.Worker
import org.w3c.dom.WorkerOptions
import org.w3c.dom.WorkerType
import org.w3c.dom.url.URL

/** Names the file after the app, since every app served from an origin shares its storage. */
internal actual fun openSqlDriver(config: AppConfig): SqlDriver =
    SchemaMigratingDriver(WebWorkerDriver(createSqliteWorker("${config.applicationId}.db")), AppDatabase.Schema)

/**
 * Starts `sqlite/sqlite-worker.mjs`, which stores [databaseFileName] in the origin private file system.
 * Each web app serves `core/data/db/sqldelight-db/web/sqlite` at `sqlite/` through a symlink in its `resources`.
 */
private fun createSqliteWorker(databaseFileName: String): Worker {
    val script = URL("sqlite/sqlite-worker.mjs", document.baseURI).apply { searchParams.set("database", databaseFileName) }
    return Worker(script.href, WorkerOptions(type = WorkerType.MODULE))
}

/**
 * Brings [schema] to its current version before the first statement runs. The web driver can only do that
 * asynchronously, so unlike the other drivers it cannot do it while the driver is created.
 */
private class SchemaMigratingDriver(
    private val driver: SqlDriver,
    private val schema: SqlSchema<QueryResult.AsyncValue<Unit>>,
) : SqlDriver by driver {
    private val migration = Mutex()
    private var migrated = false

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> = QueryResult.AsyncValue {
        migrate()
        driver.executeQuery(identifier, sql, mapper, parameters, binders).await()
    }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> = QueryResult.AsyncValue {
        migrate()
        driver.execute(identifier, sql, parameters, binders).await()
    }

    override fun newTransaction(): QueryResult<Transacter.Transaction> = QueryResult.AsyncValue {
        migrate()
        driver.newTransaction().await()
    }

    private suspend fun migrate() = migration.withLock {
        if (!migrated) {
            driver.createOrMigrate(schema)
            migrated = true
        }
    }
}

/**
 * Brings the schema to its current version, tracked in `PRAGMA user_version` as the other drivers do. One transaction
 * holds the whole upgrade, so a tab closed part way leaves the previous version intact.
 */
private suspend fun SqlDriver.createOrMigrate(schema: SqlSchema<QueryResult.AsyncValue<Unit>>) {
    val version = awaitQuery(null, "PRAGMA user_version", { cursor -> cursor.next().await(); cursor.getLong(0) ?: 0L }, 0)
    if (version >= schema.version) return
    await(null, "BEGIN IMMEDIATE", 0)
    try {
        if (version == 0L) schema.awaitCreate(this) else schema.awaitMigrate(this, version, schema.version)
        await(null, "PRAGMA user_version = ${schema.version}", 0)
        await(null, "COMMIT", 0)
    } catch (failure: Throwable) {
        await(null, "ROLLBACK", 0)
        throw failure
    }
}
