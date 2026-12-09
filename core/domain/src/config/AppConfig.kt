package org.example.app.domain.config

/** Values each app variant supplies when it creates its dependency graph. */
data class AppConfig(
    val appName: String,
    /** Identifies the app's stored data where platforms share storage (desktop folders, web origins). */
    val applicationId: String,
    /** The notes server a cloud variant syncs with. Variants that sync with the in-memory fake leave it out. */
    val notesServer: ServerAddress? = null,
)

/** A server to call; [tls] is off only for a development server on this machine. */
data class ServerAddress(val host: String, val port: Int, val tls: Boolean = true)
