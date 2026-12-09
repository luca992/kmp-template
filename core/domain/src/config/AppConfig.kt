package org.example.app.domain.config

/** Values each app variant supplies when it creates its dependency graph. */
data class AppConfig(
    val appName: String,
    /** Identifies the app's stored data where platforms share storage (desktop folders, web origins). */
    val applicationId: String,
)
