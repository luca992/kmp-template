package org.example.app.data.db

import android.content.Context
import androidx.startup.Initializer
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import org.example.app.domain.config.AppConfig

private lateinit var applicationContext: Context

/**
 * Captures the application context at process start, before any dependency graph exists. Each Android
 * app registers it in its manifest, because the toolchain does not merge library manifests.
 */
class ApplicationContextInitializer : Initializer<Context> {
    override fun create(context: Context): Context = context.applicationContext.also { applicationContext = it }

    override fun dependencies(): List<Class<out Initializer<*>>> = []
}

internal actual fun openSqlDriver(config: AppConfig): SqlDriver =
    AndroidSqliteDriver(AppDatabase.Schema.synchronous(), applicationContext, DATABASE_FILE_NAME)
