package org.example.app.tools.sqldelight

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface SqlDelightSettings {
    /** Package of the generated database class. */
    val packageName: String

    /** Name of the generated database class. */
    val className: String get() = "Database"

    /** Generates suspending queries, which the web worker driver requires. */
    val generateAsync: Boolean get() = false
}
