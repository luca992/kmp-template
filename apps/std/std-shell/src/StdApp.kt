package org.example.app.std

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.example.app.domain.config.AppConfig
import org.example.app.compose.AppVariant
import org.example.app.compose.UiGraph

@DependencyGraph(AppScope::class)
interface StdAppGraph : UiGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): StdAppGraph
    }
}

val StdApp = AppVariant {
    createGraphFactory<StdAppGraph.Factory>().create(AppConfig(appName = "Notes", applicationId = "org.example.app"))
}
