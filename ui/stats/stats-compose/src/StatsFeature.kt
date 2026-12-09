package org.example.app.compose.stats

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.example.app.compose.AppFeature
import org.example.app.compose.AppTab
import org.example.app.compose.navigation.AppNavigator
import org.example.app.presentation.stats.StatsViewModel

@Serializable
data object StatsRoute : NavKey

@ContributesIntoSet(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class StatsFeature : AppFeature {
    override val tab = AppTab(title = "Stats", route = StatsRoute, order = 1)

    override fun PolymorphicModuleBuilder<NavKey>.registerRoutes() {
        subclass(StatsRoute::class, StatsRoute.serializer())
    }

    override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
        entry<StatsRoute> {
            val viewModel = metroViewModel<StatsViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()
            StatsScreen(state)
        }
    }
}
