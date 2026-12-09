package org.example.app.compose

import androidx.compose.ui.window.ComposeViewport

fun runWebApp(variant: AppVariant) {
    ComposeViewport { variant.Content() }
}
