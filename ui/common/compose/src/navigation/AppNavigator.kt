package org.example.app.compose.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

/** The back stack operations available to the shell and to every feature. */
class AppNavigator internal constructor(private val backStack: NavBackStack<NavKey>) {
    val currentRoute: NavKey get() = backStack.last()

    fun open(route: NavKey) {
        backStack.add(route)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    /** Makes [route] the only entry, as selecting a tab does. */
    fun showRoot(route: NavKey) {
        backStack.add(route)
        repeat(backStack.size - 1) { backStack.removeAt(0) }
    }
}
