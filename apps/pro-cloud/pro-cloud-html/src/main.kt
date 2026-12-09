package org.example.app.pro.cloud.html

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.example.app.domain.config.AppConfig
import org.example.app.domain.config.ServerAddress
import org.example.app.html.HtmlGraph
import org.example.app.html.runHtmlApp

@DependencyGraph(AppScope::class)
interface ProCloudHtmlGraph : HtmlGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): ProCloudHtmlGraph
    }
}

fun main() {
    val config = AppConfig(
        appName = "Notes Pro Cloud",
        applicationId = "org.example.app.pro.cloud.html",
        notesServer = DEVELOPMENT_SERVER,
    )
    runHtmlApp(createGraphFactory<ProCloudHtmlGraph.Factory>().create(config))
}

/** The server `./kotlin run -m notes-server` starts. */
private val DEVELOPMENT_SERVER = ServerAddress(host = "localhost", port = 50051, tls = false)
