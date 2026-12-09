package org.example.app.pro.swiftui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import org.example.app.domain.config.AppConfig
import org.example.app.swiftui.ScreenViewModels

@DependencyGraph(AppScope::class)
interface ProSwiftUiGraph : ViewModelGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): ProSwiftUiGraph
    }
}

/** The Kotlin side of the pro SwiftUI app: one graph for the life of the process. */
@Suppress("unused") // Called from Swift.
object SwiftUiApp {
    private val graph = createGraphFactory<ProSwiftUiGraph.Factory>()
        .create(AppConfig(appName = "Notes Pro", applicationId = "org.example.app.pro.swiftui"))

    fun screenViewModels(): ScreenViewModels = ScreenViewModels(graph.metroViewModelFactory)
}
