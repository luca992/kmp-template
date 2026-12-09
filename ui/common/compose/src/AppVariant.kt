package org.example.app.compose

import androidx.compose.runtime.Composable
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import org.example.app.domain.config.AppConfig

/** What the Compose shell needs from a variant's dependency graph. */
interface UiGraph : ViewModelGraph {
    val config: AppConfig

    @Multibinds(allowEmpty = true)
    val features: Set<AppFeature>
}

/** One build of the app. Its graph's contributions decide which features it has. */
class AppVariant(createGraph: () -> UiGraph) {
    val graph: UiGraph by lazy(createGraph)

    @Composable
    fun Content() = AppShell(graph)
}
