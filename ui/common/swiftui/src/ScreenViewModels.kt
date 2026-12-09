package org.example.app.swiftui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory

/**
 * The ViewModels of one SwiftUI screen. Swift calls [clear] when the screen is released, which cancels their
 * work the same way leaving a Compose navigation entry does. A feature module adds its screens' accessors as
 * extension functions, which Swift calls as methods of this class.
 */
@Suppress("unused") // Called from Swift.
class ScreenViewModels(@PublishedApi internal val factory: MetroViewModelFactory) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    fun clear() = viewModelStore.clear()

    inline fun <reified VM : ViewModel> viewModel(): VM = ViewModelProvider.create(this, factory)[VM::class]

    inline fun <reified VM : ViewModel, reified F : ManualViewModelAssistedFactory> assistedViewModel(
        crossinline create: F.() -> VM,
    ): VM {
        val assistedFactory = factory.createManuallyAssistedFactory(F::class)
        return ViewModelProvider.create(this, viewModelFactory { initializer { assistedFactory().create() } })[VM::class]
    }
}
