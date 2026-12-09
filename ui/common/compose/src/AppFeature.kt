package org.example.app.compose

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.example.app.compose.navigation.AppNavigator

/**
 * A part of the app that lives in its own module. A feature joins a variant by being contributed
 * to the variant's graph with `@ContributesIntoSet(AppScope::class)`, so the shell never depends on it.
 */
interface AppFeature {
    /** The tab this feature adds to the tab bar, or null when it only adds routes. */
    val tab: AppTab? get() = null

    /** Registers each of the feature's routes with `subclass(...)` so the back stack can be saved. */
    fun PolymorphicModuleBuilder<NavKey>.registerRoutes()

    fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator)
}

data class AppTab(
    val title: String,
    val route: NavKey,
    /** Position in the tab bar. The app opens on the tab with the lowest. */
    val order: Int,
)
