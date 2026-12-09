package org.example.app.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.example.app.compose.components.TabBar
import org.example.app.compose.navigation.AppNavigator
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppTheme
import org.example.app.compose.theme.color

private val bottomInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)

@Composable
fun AppShell(graph: UiGraph) {
    val features = remember(graph) { graph.features.sortedBy { it.tab?.order ?: Int.MAX_VALUE } }
    val tabs = remember(features) { features.mapNotNull(AppFeature::tab) }
    val savedStateConfiguration = remember(features) {
        SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) {
                    features.forEach { feature -> with(feature) { registerRoutes() } }
                }
            }
        }
    }
    val startRoute = requireNotNull(tabs.firstOrNull()) { "A variant needs at least one feature with a tab." }.route
    val backStack = rememberNavBackStack(savedStateConfiguration, startRoute)
    val navigator = remember(backStack) { AppNavigator(backStack) }

    CompositionLocalProvider(LocalMetroViewModelFactory provides graph.metroViewModelFactory) {
        AppTheme {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(color(AppColors.Background))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                val selectedTab = tabs.firstOrNull { it.route == navigator.currentRoute }?.takeIf { tabs.size > 1 }
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (selectedTab != null) Modifier else Modifier.windowInsetsPadding(bottomInsets)),
                    onBack = navigator::back,
                    entryDecorators = [
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ],
                    entryProvider = entryProvider {
                        features.forEach { feature -> with(feature) { registerEntries(navigator) } }
                    },
                )
                if (selectedTab != null) {
                    TabBar(
                        tabs = tabs,
                        selected = selectedTab,
                        label = AppTab::title,
                        onSelect = { navigator.showRoot(it.route) },
                        contentModifier = Modifier.windowInsetsPadding(bottomInsets),
                    )
                }
            }
        }
    }
}
