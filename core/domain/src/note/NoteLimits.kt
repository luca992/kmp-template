package org.example.app.domain.note

/** How much a user can store. The server enforces the same limits. */
object NoteLimits {
    const val MAX_NOTES = 1_000
    const val MAX_TITLE_LENGTH = 200
    const val MAX_BODY_LENGTH = 10_000
}
