package org.example.app.std.html

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.example.app.domain.config.AppConfig
import org.example.app.html.HtmlGraph
import org.example.app.html.runHtmlApp

@DependencyGraph(AppScope::class)
interface StdHtmlGraph : HtmlGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): StdHtmlGraph
    }
}

fun main() {
    runHtmlApp(createGraphFactory<StdHtmlGraph.Factory>().create(AppConfig(appName = "Notes", applicationId = "org.example.app.html")))
}
