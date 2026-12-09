package org.example.app.domain.note

import kotlin.time.Instant

data class Note(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Instant,
)
