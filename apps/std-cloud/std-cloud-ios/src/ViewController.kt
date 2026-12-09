package org.example.app.std.cloud.ios

import org.example.app.compose.composeViewController
import org.example.app.std.cloud.StdCloudApp
import platform.UIKit.UIViewController

@Suppress("unused") // Called from Swift.
fun mainViewController(): UIViewController = composeViewController(StdCloudApp)
