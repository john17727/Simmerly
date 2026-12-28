import SwiftUI
import Shared

/// Bridges `AiPromptsViewModel` into SwiftUI, mirroring `AiPromptsRoute` in AiPromptsScreen.kt.
@MainActor
@Observable
final class AiPromptsModel {
    private let vm: AiPromptsViewModel
    private(set) var state: AiPromptsState
    private var opened = false

    init() {
        vm = OpenSimmerViewModels.shared.aiPrompts()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(AiPromptsIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] in self?.state = $0 }
    }

    func send(_ intent: AiPromptsIntent) {
        vm.onEvent(event: intent)
    }
}

/// Bridges `AiPromptEditViewModel` for one prompt, mirroring `AiPromptEditRoute`.
@MainActor
@Observable
final class AiPromptEditModel {
    let name: String
    private let vm: AiPromptEditViewModel
    private(set) var state: AiPromptEditState
    /// "Prompt saved…" and the like, once per notice.
    var snackbar: SnackbarMessage?
    private var opened = false

    init(name: String) {
        self.name = name
        vm = OpenSimmerViewModels.shared.aiPromptEdit()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(AiPromptEditIntent.Opened(name: name))
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in
            guard let self else { return }
            state = newState
            if let notice = newState.notice { show(notice) }
        }
    }

    func send(_ intent: AiPromptEditIntent) {
        vm.onEvent(event: intent)
    }

    private func show(_ notice: PromptNotice) {
        let global = state.isGlobal
        let text = switch notice {
        case .Saved: global
            ? String(localized: "Instructions saved. New imports use them.")
            : String(localized: "Prompt saved. New imports use it.")
        case .Reset: global
            ? String(localized: "Instructions cleared.")
            : String(localized: "Back to Mealie’s prompt.")
        case .SaveFailed: String(localized: "Couldn’t save. Check your connection and try again.")
        }
        snackbar = SnackbarMessage(text: text)
        send(AiPromptEditIntent.NoticeShown.shared)
    }
}

struct AiPromptsRoot: View {
    @State private var model = AiPromptsModel()
    @State private var openPrompt: PromptRoute?

    var body: some View {
        AiPromptsView(state: model.state, onEvent: model.send, onOpenPrompt: { openPrompt = PromptRoute(name: $0) })
            .task { await model.activate() }
            .navigationDestination(item: $openPrompt) { route in
                AiPromptEditRoot(name: route.name)
            }
    }
}

/// The prompt being edited, as a navigation value.
private struct PromptRoute: Hashable {
    let name: String
}

struct AiPromptEditRoot: View {
    @State private var model: AiPromptEditModel
    @Environment(\.dismiss) private var dismiss

    init(name: String) {
        _model = State(initialValue: AiPromptEditModel(name: name))
    }

    var body: some View {
        let state = model.state
        AiPromptEditView(state: state, onEvent: model.send)
            .navigationTitle(PromptInfo.title(of: model.name))
            .navigationBarTitleDisplayMode(.inline)
            // A close icon, not Back: leaving drops the edits.
            .navigationBarBackButtonHidden(true)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: { Image(systemName: "xmark") }
                        .accessibilityLabel("Close without saving")
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        model.send(AiPromptEditIntent.SaveClicked.shared)
                    } label: {
                        if state.saving { ProgressView() } else { Text("Save") }
                    }
                    .disabled(!state.canSave)
                }
            }
            .snackbar($model.snackbar)
            .task { await model.activate() }
    }
}
