package org.example.app.pro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.example.app.domain.config.AppConfig
import org.example.app.compose.AppVariant
import org.example.app.compose.UiGraph

@DependencyGraph(AppScope::class)
interface ProAppGraph : UiGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): ProAppGraph
    }
}

val ProApp = AppVariant {
    createGraphFactory<ProAppGraph.Factory>().create(AppConfig(appName = "Notes Pro", applicationId = "org.example.app.pro"))
}
