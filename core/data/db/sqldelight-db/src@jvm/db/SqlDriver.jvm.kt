package org.example.app.data.db

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import org.example.app.domain.config.AppConfig
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.div

internal actual fun openSqlDriver(config: AppConfig): SqlDriver {
    val databaseFile = applicationDataDirectory(config.applicationId).createDirectories() / DATABASE_FILE_NAME
    return JdbcSqliteDriver("jdbc:sqlite:$databaseFile", Properties(), AppDatabase.Schema.synchronous())
}

/** The per-user directory each OS designates for application data. */
private fun applicationDataDirectory(applicationId: String): Path {
    val home = Path(System.getProperty("user.home"))
    val os = System.getProperty("os.name").lowercase()
    return when {
        "mac" in os -> home / "Library" / "Application Support" / applicationId
        "win" in os -> Path(System.getenv("APPDATA") ?: home.toString()) / applicationId
        else -> Path(System.getenv("XDG_DATA_HOME") ?: (home / ".local" / "share").toString()) / applicationId
    }
}
