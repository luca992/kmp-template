package org.example.app.html

import androidx.compose.runtime.Composable

/**
 * A feature's pages in the HTML apps. Feature modules contribute one with `@ContributesIntoSet(AppScope::class)`,
 * so a variant gets the feature by depending on its module.
 */
interface HtmlFeature {
    val tab: HtmlTab? get() = null
    val pages: List<HtmlPage>
}

data class HtmlTab(
    val title: String,
    val path: String,
    /** Position in the tab bar. The tab with the lowest shows [ROOT_PATH]. */
    val order: Int,
)

/** A page shown when the URL fragment matches it, such as `#/notes/42`. */
interface HtmlPage {
    fun matches(path: String): Boolean

    @Composable
    fun Content(path: String, navigator: HtmlNavigator)
}
