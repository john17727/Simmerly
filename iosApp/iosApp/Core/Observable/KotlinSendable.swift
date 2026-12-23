import AndroidxLifecycleLifecycleViewmodel
import Shared

// Kotlin types that Swift's strict concurrency checking can't judge, declared Sendable here and
// nowhere else.
//
// Kotlin/Native objects can be shared between threads (its memory model has no freezing), and a
// shared ViewModel's API — `onEvent`, its StateFlows and its suspend functions such as
// `refreshAndAwait` — works on the ViewModel's own scope and thread-safe flows, so a main-actor
// model may hand its ViewModel to a Kotlin suspend call. Subclasses inherit the conformance, so
// this covers every ViewModel. The background services object is used the same way from the
// background tasks in AppDelegate.
extension ExportedKotlinPackages.androidx.lifecycle.ViewModel: @retroactive @unchecked Sendable {}
extension IosBackgroundServices: @retroactive @unchecked Sendable {}
extension ShareExtension: @retroactive @unchecked Sendable {}
// The recipe list's pager is the same: its `refresh` runs on the main dispatcher and its state is
// in StateFlows.
extension RecipePages: @retroactive @unchecked Sendable {}

// Kotlin enums arrive as plain Swift enums without payloads, but Swift export doesn't mark them
// Sendable. The ones used in static or cross-actor state are declared here.
extension RecipeTab: @retroactive @unchecked Sendable {}
