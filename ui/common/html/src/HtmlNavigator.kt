package org.example.app.html

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.browser.window
import kotlin.js.ExperimentalWasmJsInterop

/** Navigation through the URL fragment, so links, reloads and the browser's back button work. */
@OptIn(ExperimentalWasmJsInterop::class)
class HtmlNavigator internal constructor() {
    var currentPath by mutableStateOf(fragmentPath())
        private set

    init {
        window.addEventListener("hashchange") { currentPath = fragmentPath() }
    }

    /** Opens [path] as a new history entry, marked so [back] knows the previous entry is one of the app's pages. */
    fun open(path: String) {
        window.location.hash = path
        window.history.replaceState(OPENED_BY_APP.toJsString(), "")
    }

    /** Returns to the previous page when the app opened this one, and otherwise shows the root page. */
    fun back() {
        if (window.history.state?.toString() == OPENED_BY_APP) {
            window.history.back()
        } else {
            showRoot(ROOT_PATH)
        }
    }

    /** Shows [path] in place of the current page, as selecting a tab does. */
    fun showRoot(path: String) {
        window.location.replace("#$path")
    }
}

private const val OPENED_BY_APP = "opened-by-app"

private fun fragmentPath(): String = window.location.hash.removePrefix("#").ifEmpty { ROOT_PATH }
