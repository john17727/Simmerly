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
extension Lifecycle_viewmodelViewModel: @retroactive @unchecked Sendable {}
extension IosBackgroundServices: @retroactive @unchecked Sendable {}
