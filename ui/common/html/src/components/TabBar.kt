package org.example.app.html.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import org.example.app.html.HtmlTab
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Text

@Composable
fun TabBar(tabs: List<HtmlTab>, selectedPath: String, onSelect: (HtmlTab) -> Unit) {
    Nav({ classes("tabbar") }) {
        tabs.forEach { tab ->
            key(tab.path) {
                Button({
                    classes("tab")
                    if (tab.path == selectedPath) classes("selected")
                    onClick { onSelect(tab) }
                }) {
                    Text(tab.title)
                }
            }
        }
    }
}
