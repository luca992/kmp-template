package org.example.app.domain.note

/** Keeps the notes on this device and the notes on the server in step. */
fun interface NoteSync {
    /** Sends local changes to the server and fetches the server's, retrying in the background until it succeeds. */
    fun requestSync()
}
