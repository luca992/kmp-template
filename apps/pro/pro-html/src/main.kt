package org.example.app.pro.html

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.example.app.domain.config.AppConfig
import org.example.app.html.HtmlGraph
import org.example.app.html.runHtmlApp

@DependencyGraph(AppScope::class)
interface ProHtmlGraph : HtmlGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides config: AppConfig): ProHtmlGraph
    }
}

fun main() {
    runHtmlApp(createGraphFactory<ProHtmlGraph.Factory>().create(AppConfig(appName = "Notes Pro", applicationId = "org.example.app.pro.html")))
}
