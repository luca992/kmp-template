package org.example.app.data.db

import app.cash.sqldelight.db.SqlDriver
import org.example.app.domain.config.AppConfig

/** Opens the platform's SQLite database for the app [config] describes, with [AppDatabase.Schema] ready to use. */
internal expect fun openSqlDriver(config: AppConfig): SqlDriver

internal const val DATABASE_FILE_NAME = "app.db"
