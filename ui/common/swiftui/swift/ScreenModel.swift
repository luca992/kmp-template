import Combine
import KotlinModules

/// One screen's Kotlin ViewModel with its state mirrored into SwiftUI. Views call `observe()` from `.task`, so
/// the observation stops when the view disappears; releasing the model clears the ViewModel.
final class ScreenModel<ViewModel: AnyObject, State: AnyObject>: ObservableObject {
    let viewModel: ViewModel
    @Published private(set) var state: State
    private let viewModels: ScreenViewModels
    private let viewModelState: ViewModelState<ViewModel, State>

    init(_ open: (ScreenViewModels) -> ViewModelState<ViewModel, State>) {
        viewModels = SwiftUiApp.shared.screenViewModels()
        viewModelState = open(viewModels)
        viewModel = viewModelState.viewModel
        state = viewModelState.current
    }

    /// Mirrors the Kotlin state until the calling task is cancelled. Only a change signal crosses into the
    /// stream, because Kotlin values are not `Sendable`; the state itself is read here on the main actor.
    func observe() async {
        let changes = AsyncStream<Void> { continuation in
            let subscription = viewModelState.observe { _ in continuation.yield() }
            continuation.onTermination = { _ in subscription.cancel() }
        }
        for await _ in changes {
            state = viewModelState.current
        }
    }

    /// SwiftUI releases screen models on the main thread; `isolated deinit` would need iOS 18.4.
    deinit {
        MainActor.assumeIsolated { viewModels.clear() }
    }
}

/// Cancelling a coroutine `Job` is safe from any thread.
extension StateSubscription: @retroactive @unchecked Sendable {}
