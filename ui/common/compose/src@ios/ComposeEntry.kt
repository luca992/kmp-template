package org.example.app.compose

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun composeViewController(variant: AppVariant): UIViewController = ComposeUIViewController { variant.Content() }
