package org.example.app.domain.error

/** Why a call to a server failed, in ways any call can. Each operation's result wraps it in its `Failed` case. */
sealed interface CallFailure {
    /** The server couldn't be reached, or didn't answer in time. */
    data object Unreachable : CallFailure

    /** The server answered with an error, and [message] when it gave one. */
    data class Server(val message: String?) : CallFailure
}
