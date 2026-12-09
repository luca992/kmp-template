package org.example.app.data.db

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import org.example.app.domain.config.AppConfig

internal actual fun openSqlDriver(config: AppConfig): SqlDriver =
    NativeSqliteDriver(AppDatabase.Schema.synchronous(), DATABASE_FILE_NAME)
