import Foundation
import Shared

/// Collects a single Kotlin `Flow`/`StateFlow` (bridged by Swift export as `KotlinTypedFlow`) for the
/// lifetime of the calling task, forwarding each value to `onEach`. Intended to run inside a
/// `.task { }` view modifier so collection is cancelled automatically when the view disappears.
@MainActor
func observeFlow<Element>(_ flow: any KotlinTypedFlow<Element>, onEach: @escaping (Element) -> Void) async {
    do {
        for try await value in flow.asAsyncSequence() {
            onEach(value)
        }
    } catch {
        // The underlying Kotlin Flow terminated (e.g. the ViewModel was disposed) — nothing to do.
    }
}

/// Collects a ViewModel's `stateFlow` and `sideEffectFlow` concurrently for the lifetime of the
/// calling task. Every screen's Root wires its own `onState`/`onSideEffect` closures and calls
/// this once from `.task { await observe(...) }`.
@MainActor
func observe<State, Effect>(
    state: any KotlinTypedFlow<State>,
    onState: @escaping (State) -> Void,
    sideEffects: any KotlinTypedFlow<Effect>,
    onSideEffect: @escaping (Effect) -> Void
) async {
    // The side effects in a task of their own, on the main actor like this one; cancelled with
    // the caller, and when the state flow ends. Not a task group: strict checking can't follow
    // the Kotlin flow wrappers, which aren't Sendable, into `addTask`.
    let effects = Task { await observeFlow(sideEffects, onEach: onSideEffect) }
    await withTaskCancellationHandler {
        await observeFlow(state, onEach: onState)
    } onCancel: {
        effects.cancel()
    }
    effects.cancel()
}
