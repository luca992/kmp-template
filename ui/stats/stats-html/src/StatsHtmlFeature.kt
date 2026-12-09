package org.example.app.html.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.example.app.html.HtmlFeature
import org.example.app.html.HtmlNavigator
import org.example.app.html.HtmlPage
import org.example.app.html.HtmlTab
import org.example.app.presentation.stats.StatsViewModel

private const val STATS_PATH = "/stats"

@ContributesIntoSet(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class StatsHtmlFeature : HtmlFeature {
    override val tab = HtmlTab(title = "Stats", path = STATS_PATH, order = 1)
    override val pages: List<HtmlPage> = [StatsPage]
}

private object StatsPage : HtmlPage {
    override fun matches(path: String) = path == STATS_PATH

    @Composable
    override fun Content(path: String, navigator: HtmlNavigator) {
        val viewModel = metroViewModel<StatsViewModel>()
        val state by viewModel.state.collectAsState()
        StatsScreen(state)
    }
}
