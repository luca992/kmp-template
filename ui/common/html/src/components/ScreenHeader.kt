package org.example.app.html.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Text

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Header({ classes("header") }) {
        if (onBack != null) {
            AppButton(text = "Back", onClick = onBack, emphasis = Quiet)
        }
        H1 { Text(title) }
        actions()
    }
}
