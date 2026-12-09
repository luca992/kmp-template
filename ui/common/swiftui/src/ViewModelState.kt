package org.example.app.swiftui

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * A ViewModel and its state, as a class so Swift sees the state's type: Objective-C export keeps the type
 * parameters of classes but not of functions.
 */
@Suppress("unused") // Called from Swift.
class ViewModelState<VM : ViewModel, S : Any>(val viewModel: VM, private val state: StateFlow<S>) {
    val current: S get() = state.value

    /** Delivers each state to [onEach] on the main thread until the returned subscription is cancelled. */
    fun observe(onEach: (S) -> Unit): StateSubscription = StateSubscription(MainScope().launch { state.collect { onEach(it) } })
}

@Suppress("unused") // Called from Swift.
class StateSubscription internal constructor(private val job: Job) {
    fun cancel() = job.cancel()
}
