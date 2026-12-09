package org.example.app.data.di

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import org.example.app.data.db.AppDatabase
import org.example.app.data.db.openSqlDriver
import org.example.app.domain.config.AppConfig

@BindingContainer
@ContributesTo(AppScope::class)
@Suppress("unused") // Used by Metro.
object DataBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideAppDatabase(config: AppConfig): AppDatabase = AppDatabase(openSqlDriver(config))
}
