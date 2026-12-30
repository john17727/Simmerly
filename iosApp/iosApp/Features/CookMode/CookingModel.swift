import SwiftUI
import Shared

/// What's being cooked, for the whole app: the strip above the tab bar, cook mode itself, and asking
/// before another recipe takes over. Mirrors recipes/presentation/cookmode/CookingHost.kt.
@MainActor
@Observable
final class CookingModel {
    @ObservationIgnored private let session: CookSession
    /// Nil when nothing is being cooked.
    private(set) var cook: CookModeModel?
    /// Set while cook mode is on screen.
    var open: CookModeModel?
    /// Asked for while another recipe is being cooked.
    var nextRecipeId: String?

    init() {
        session = OpenSimmerViewModels.shared.cookSession()
    }

    /// The shared session also ends by itself, when the account changes.
    func activate() async {
        await observeFlow(session.current) { [weak self] _ in self?.sync() }
    }

    func start(_ recipeId: String) {
        if let cook, cook.recipeId != recipeId {
            nextRecipeId = recipeId
        } else {
            begin(recipeId)
        }
    }

    /// Confirmed in the alert: the recipe being cooked makes way.
    func startNext() {
        guard let recipeId = nextRecipeId else { return }
        nextRecipeId = nil
        begin(recipeId)
    }

    func end() {
        session.end()
        sync()
    }

    private func begin(_ recipeId: String) {
        _ = session.start(recipeId: recipeId)
        sync()
        open = cook
    }

    /// Reads the session itself rather than what a flow delivered, which may be a moment old.
    private func sync() {
        guard let current = session.current.value else {
            cook = nil
            open = nil
            return
        }
        guard cook?.recipeId != current.recipeId else { return }
        open = nil
        cook = CookModeModel(cook: current, onSaved: { [weak self] in
            self?.session.finish()
            self?.sync()
        })
    }
}

/// Cook mode over everything, and the question when another recipe is started meanwhile.
struct CookingHost: ViewModifier {
    @Bindable var cooking: CookingModel

    func body(content: Content) -> some View {
        content
            .environment(cooking)
            .task { await cooking.activate() }
            .fullScreenCover(item: $cooking.open) { model in
                CookModeRoot(model: model, onExit: { cooking.open = nil }, onEnd: { cooking.end() })
            }
            .alert(
                "Stop cooking \(cooking.cook?.state.recipe.title.localized ?? "")?",
                isPresented: Binding(
                    get: { cooking.nextRecipeId != nil },
                    set: { if !$0 { cooking.nextRecipeId = nil } }
                )
            ) {
                Button("Stop and start", role: .destructive) { cooking.startNext() }
                Button("Keep cooking", role: .cancel) { cooking.nextRecipeId = nil }
            } message: {
                if let state = cooking.cook?.state, state.phase == .STEPS {
                    Text("You’re on step \(Int(state.stepIndex) + 1) of \(state.steps.count). Starting another recipe ends it and clears its timers.")
                } else {
                    Text("Starting another recipe ends it and clears its timers.")
                }
            }
    }
}
