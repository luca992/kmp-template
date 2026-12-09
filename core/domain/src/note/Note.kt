package org.example.app.domain.note

import kotlin.time.Instant

data class Note(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Instant,
    /**
     * Whether the server has every change to this note. It lacks one while it is unreachable, and refuses one that
     * exceeds [NoteLimits].
     */
    val synced: Boolean,
)
