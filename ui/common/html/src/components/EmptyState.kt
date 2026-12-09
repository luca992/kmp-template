package org.example.app.html.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Text

@Composable
fun EmptyState(message: String) {
    Div({ classes("empty") }) { Text(message) }
}
