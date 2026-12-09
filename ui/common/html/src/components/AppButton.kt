package org.example.app.html.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Text

enum class ButtonEmphasis(internal val className: String) {
    Primary("primary"),
    Quiet("quiet"),
}

@Composable
fun AppButton(text: String, onClick: () -> Unit, emphasis: ButtonEmphasis = Primary) {
    Button({
        classes("button", emphasis.className)
        onClick { onClick() }
    }) {
        Text(text)
    }
}
