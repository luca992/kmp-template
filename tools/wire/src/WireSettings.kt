package org.example.app.tools.wire

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface WireSettings {
    /** Also generates, for each service, the interface a server implements, with suspending functions. */
    val generateServerInterfaces: Boolean get() = false
}
