package org.example.app.pro.cloud

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.example.app.domain.config.AppConfig
import org.example.app.domain.config.ServerAddress
import org.example.app.compose.AppVariant
import org.example.app.compose.UiGraph

@DependencyGraph(AppScope::class)
interface ProCloudAppGraph : UiGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): ProCloudAppGraph
    }
}

val ProCloudApp = AppVariant {
    createGraphFactory<ProCloudAppGraph.Factory>().create(
        AppConfig(
            appName = "Notes Pro Cloud",
            applicationId = "org.example.app.pro.cloud",
            notesServer = DEVELOPMENT_SERVER,
        ),
    )
}

/** The server `./kotlin run -m notes-server` starts. Android reaches it with `adb reverse tcp:50051 tcp:50051`. */
private val DEVELOPMENT_SERVER = ServerAddress(host = "localhost", port = 50051, tls = false)
