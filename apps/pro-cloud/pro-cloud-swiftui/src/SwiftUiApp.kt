package org.example.app.pro.cloud.swiftui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import org.example.app.domain.config.AppConfig
import org.example.app.domain.config.ServerAddress
import org.example.app.swiftui.ScreenViewModels

@DependencyGraph(AppScope::class)
interface ProCloudSwiftUiGraph : ViewModelGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): ProCloudSwiftUiGraph
    }
}

/** The Kotlin side of the pro-cloud SwiftUI app: one graph for the life of the process. */
@Suppress("unused") // Called from Swift.
object SwiftUiApp {
    private val graph = createGraphFactory<ProCloudSwiftUiGraph.Factory>().create(
        AppConfig(
            appName = "Notes Pro Cloud",
            applicationId = "org.example.app.pro.cloud.swiftui",
            notesServer = DEVELOPMENT_SERVER,
        ),
    )

    fun screenViewModels(): ScreenViewModels = ScreenViewModels(graph.metroViewModelFactory)
}

/** The server `./kotlin run -m notes-server` starts. */
private val DEVELOPMENT_SERVER = ServerAddress(host = "localhost", port = 50051, tls = false)
