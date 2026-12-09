package org.example.app.domain.note

import kotlinx.coroutines.flow.Flow

/** Keeps the notes on this device and the notes on the server in step. */
interface NoteSync {
    /** Whether the server is reachable. */
    val connection: Flow<ServerConnection>

    /** Sends local changes to the server, retrying in the background until it succeeds. */
    fun requestSync()
}

enum class ServerConnection { Connecting, Online, Offline }
