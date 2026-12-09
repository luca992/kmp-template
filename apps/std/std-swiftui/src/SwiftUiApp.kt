package org.example.app.std.swiftui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import org.example.app.domain.config.AppConfig
import org.example.app.swiftui.ScreenViewModels

@DependencyGraph(AppScope::class)
interface StdSwiftUiGraph : ViewModelGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): StdSwiftUiGraph
    }
}

/** The Kotlin side of the std SwiftUI app: one graph for the life of the process. */
@Suppress("unused") // Called from Swift.
object SwiftUiApp {
    private val graph = createGraphFactory<StdSwiftUiGraph.Factory>()
        .create(AppConfig(appName = "Notes", applicationId = "org.example.app.swiftui"))

    fun screenViewModels(): ScreenViewModels = ScreenViewModels(graph.metroViewModelFactory)
}
