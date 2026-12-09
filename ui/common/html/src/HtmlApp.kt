package org.example.app.html

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.browser.document
import org.example.app.domain.config.AppConfig
import org.example.app.html.components.EmptyState
import org.example.app.html.components.TabBar
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.renderComposable

/** What the HTML shell needs from a variant's dependency graph. */
interface HtmlGraph : ViewModelGraph {
    val config: AppConfig

    @Multibinds(allowEmpty = true)
    val features: Set<HtmlFeature>
}

/** Renders the app into the page's `<main id="app">`. */
fun runHtmlApp(graph: HtmlGraph) {
    renderComposable(rootElementId = "app") { HtmlShell(graph) }
}

@Composable
private fun HtmlShell(graph: HtmlGraph) {
    val navigator = remember { HtmlNavigator() }
    SideEffect { document.title = graph.config.appName }

    val features = remember(graph) { graph.features.sortedBy { it.tab?.order ?: Int.MAX_VALUE } }
    val tabs = remember(features) { features.mapNotNull(HtmlFeature::tab) }
    val pages = remember(features) { features.flatMap(HtmlFeature::pages) }
    val path = navigator.currentPath
    val page = pages.firstOrNull { it.matches(path) }

    CompositionLocalProvider(LocalMetroViewModelFactory provides graph.metroViewModelFactory) {
        Div({ classes("page") }) {
            PageViewModels(path) {
                page?.Content(path, navigator) ?: EmptyState("This page does not exist")
            }
        }
        if (tabs.size > 1 && tabs.any { it.path == path }) {
            TabBar(tabs, selectedPath = path, onSelect = { navigator.showRoot(it.path) })
        }
    }
}
