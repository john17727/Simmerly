import Shared
import SwiftUI

/// Bridges `ShareImportViewModel` into SwiftUI.
@MainActor
@Observable
final class ShareImportModel {
    private let vm: ShareImportViewModel
    private(set) var state: ShareImportState

    init(page: SharedPage) {
        vm = OpenSimmerViewModels.shared.shareImport(args: ShareImportArgs(text: page.text, title: page.title))
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.stateFlow) { [weak self] in self?.state = $0 }
    }

    func send(_ intent: any ShareImportIntent) {
        vm.onEvent(event: intent)
    }

    func importLink() {
        send(ShareImportIntent.ImportClicked.shared)
        ImportKeepAlive.begin()
    }
}

/// Asks iOS not to suspend the extension while a link is on its way, also once the sheet is closed.
private enum ImportKeepAlive {
    static func begin() {
        let sent = DispatchSemaphore(value: 0)
        ProcessInfo.processInfo.performExpiringActivity(withReason: "Sending a recipe link") { expired in
            // Called again, with true, when time is up: this lets go of the first call.
            if expired { sent.signal() } else { sent.wait() }
        }
        Task {
            // The view model adds the import a moment after the tap.
            try? await Task.sleep(for: .seconds(1))
            try? await ShareExtension.shared.awaitSent()
            sent.signal()
        }
    }
}

/// Imports a page shared from another app, over that app. Mirrors ShareImportSheet.kt.
struct ShareImportRoot: View {
    @State private var model: ShareImportModel
    let onClose: () -> Void
    let onOpenApp: (ShareDestination, String) -> Void

    init(page: SharedPage, onClose: @escaping () -> Void, onOpenApp: @escaping (ShareDestination, String) -> Void) {
        _model = State(initialValue: ShareImportModel(page: page))
        self.onClose = onClose
        self.onOpenApp = onOpenApp
    }

    var body: some View {
        ShareImportView(
            state: model.state,
            onImport: model.importLink,
            onEvent: model.send,
            onClose: onClose,
            onOpenApp: onOpenApp
        )
        .task { await model.activate() }
    }
}

struct ShareImportView: View {
    let state: ShareImportState
    let onImport: () -> Void
    let onEvent: (any ShareImportIntent) -> Void
    let onClose: () -> Void
    let onOpenApp: (ShareDestination, String) -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) { content }
                    .padding(24)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .scrollBounceBehavior(.basedOnSize)
            .background(OpenSimmerColor.surface)
            .safeAreaBar(edge: .bottom) { buttons.padding(.horizontal, 24).padding(.bottom, 12) }
            .navigationTitle("OpenSimmer")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close", systemImage: "xmark", action: onClose)
                }
            }
        }
    }

    // MARK: Content

    @ViewBuilder
    private var content: some View {
        if let url = state.url {
            switch state.step.sealedType() {
            case .confirm:
                if state.signedIn == false {
                    heading("Sign in to OpenSimmer first", String(localized: "Then this link is ready to import."))
                    pageCard(url)
                } else {
                    heading("Import to OpenSimmer", state.signedIn == nil ? " " : destination)
                    pageCard(url)
                    if let existing = state.existing {
                        DuplicateCard(recipe: existing, onOpen: { onOpenApp(.Recipe, existing.id) }) {
                            photo(existing.image)
                        }
                    }
                    Toggle(isOn: Binding(
                        get: { state.bringsOrganizers },
                        set: { _ in onEvent(ShareImportIntent.OrganizersToggled.shared) }
                    )) {
                        Text("Bring the site’s tags and categories").font(OpenSimmerFont.bodyLarge)
                    }
                    .frame(minHeight: 48)
                }
            case .importing(let box):
                heading("Importing your recipe")
                pageCard(url)
                HStack(spacing: 16) {
                    ProgressView()
                    Text(ImportText.shared.progress(phase: box.value.phase).localized)
                        .font(OpenSimmerFont.bodyLarge.weight(.semibold))
                }
                .frame(minHeight: 48)
                .accessibilityElement(children: .combine)
                note(String(localized: "No need to wait. Your server finishes it either way."))
            case .done(let box):
                let recipe = box.value.recipe
                heading("It’s in your recipes")
                HStack(spacing: 12) {
                    photo(recipe.image).frame(width: 64, height: 64).clipShape(RoundedRectangle(cornerRadius: 8))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(recipe.name).font(OpenSimmerFont.bodyLarge.weight(.semibold))
                        Text(ImportSourceText(link: url).title)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
                .accessibilityElement(children: .combine)
            case .savedForLater:
                heading(
                    "Saved for later",
                    String(localized: "OpenSimmer can’t reach your server right now. It imports this link the next time you open the app and you’re connected.")
                )
                pageCard(url)
            case .failed(let box):
                heading("No recipe came back", ImportText.shared.error(error: box.value.error, way: .Link).localized)
                pageCard(url)
                note(String(localized: "OpenSimmer has other ways to get it, like opening the page itself."))
            }
        } else {
            heading("No link to import", String(localized: "OpenSimmer couldn’t find a link in what you shared."))
        }
    }

    private var destination: String {
        let recipes = state.owner.map { String(localized: "\($0)’s recipes") } ?? String(localized: "your recipes")
        return state.server.map { String(localized: "Saves to \(recipes) on \($0)") } ?? String(localized: "Saves to \(recipes)")
    }

    private func heading(_ title: LocalizedStringKey, _ sub: String? = nil) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(OpenSimmerFont.headlineSmall)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .accessibilityAddTraits(.isHeader)
            if let sub { note(sub) }
        }
    }

    private func note(_ text: String) -> some View {
        Text(text).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
    }

    private func pageCard(_ url: String) -> some View {
        let link = ImportSourceText(link: url)
        return ImportSourceCard(source: ImportSourceText(icon: link.icon, title: state.title ?? link.title, sub: link.sub))
    }

    private func photo(_ url: String) -> some View {
        AsyncImage(url: URL(string: url)) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            OpenSimmerColor.surfaceContainerHigh
        }
        .accessibilityHidden(true)
    }

    // MARK: Buttons

    @ViewBuilder
    private var buttons: some View {
        if let url = state.url {
            switch state.step.sealedType() {
            case .confirm:
                if state.signedIn == false {
                    main("Open OpenSimmer") { onOpenApp(.NewImport, url) }
                } else {
                    main(state.existing == nil ? "Import" : "Import again", action: onImport).disabled(state.signedIn == nil)
                }
            case .importing, .savedForLater:
                quiet("Keep browsing")
            case .done(let box):
                HStack(spacing: 8) {
                    quiet("Keep browsing")
                    main("Open recipe") { onOpenApp(.Recipe, box.value.recipe.id) }
                }
            case .failed(let box):
                HStack(spacing: 8) {
                    quiet("Keep browsing")
                    main("See other ways") { onOpenApp(.Import, box.value.jobId) }
                }
            }
        } else {
            quiet("Close")
        }
    }

    private func main(_ label: LocalizedStringKey, action: @escaping () -> Void) -> some View {
        Button(action: action) { buttonLabel(label).foregroundStyle(OpenSimmerColor.onPrimary) }
            .buttonStyle(.glassProminent)
            .tint(OpenSimmerColor.primary)
    }

    private func quiet(_ label: LocalizedStringKey) -> some View {
        Button(action: onClose) { buttonLabel(label) }.buttonStyle(.glass)
    }

    private func buttonLabel(_ label: LocalizedStringKey) -> some View {
        Text(label).font(OpenSimmerFont.labelLarge).frame(maxWidth: .infinity, minHeight: 36)
    }
}
