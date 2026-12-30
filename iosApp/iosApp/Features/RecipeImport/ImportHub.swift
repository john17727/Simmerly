import Shared
import SwiftUI

/// An import screen to open. A new one each time, so it always starts over.
struct ImportRequest: Identifiable {
    let id = UUID()
    let args: RecipeImportArgs
    /// Starts with the link's page open; closing the page then closes the screen.
    var openPage = false

    init(way: ImportWay, url: String? = nil, jobId: String? = nil, openPage: Bool = false) {
        args = RecipeImportArgs(way: way, url: url, jobId: jobId, drop: nil)
        self.openPage = openPage
    }
}

/// Where the share extension sent the app.
enum SharedImportRoute: Equatable {
    /// A link to import, once signed in.
    case link(String)
    /// A recipe that just came in.
    case recipe(String)
    /// An import that failed, for the other ways to get the recipe.
    case job(String)
}

/// The Recipes tab's side of importing (`ImportHubViewModel`): which ways in to offer, the imports
/// under way, and where to go next. Shared by both layouts, so it survives the window changing size.
@MainActor
@Observable
final class ImportHubModel {
    private let vm: ImportHubViewModel
    private(set) var state: ImportHubState
    var snackbar: SnackbarMessage?
    /// The import screen that is open. Messages wait for it to close, as it would cover them.
    var open: ImportRequest? {
        didSet { if open == nil { announceDone() } }
    }
    var isChoosingWay = false
    var isShowingWaiting = false
    /// A recipe or a list's results to show; cleared by the layout once shown.
    var recipeToOpen: String?
    var reportToOpen: String?
    /// The recipe that shows "Give it a quick look".
    private(set) var quickLookRecipeId: String?
    /// Waits for the menu to close: iOS shows one sheet at a time.
    private var next: (() -> Void)?
    /// Finished imports already dealt with, while their job is on its way out.
    private var handled: Set<String> = []
    /// An import from the share extension, to open once this app has taken it over.
    private var awaitedJobId: String?
    private var backgroundTask = UIBackgroundTaskIdentifier.invalid

    init() {
        vm = OpenSimmerViewModels.shared.importHub()
        state = vm.stateFlow.value
    }

    isolated deinit {
        endBackgroundTask()
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.stateFlow) { [weak self] newState in
            guard let self else { return }
            state = newState
            openAwaitedJob()
            announceDone()
            if !hasRunning { endBackgroundTask() }
        }
    }

    // MARK: Opening

    /// From the menu or the waiting links, once they have closed.
    func openAfterMenu(_ request: ImportRequest) {
        afterMenu { [weak self] in self?.open = request }
    }

    func afterMenu(_ action: @escaping () -> Void) {
        next = action
        isChoosingWay = false
        isShowingWaiting = false
    }

    func menuClosed() {
        let action = next
        next = nil
        action?()
    }

    func openJob(_ job: ImportJob) {
        open = ImportRequest(way: .Link, jobId: job.id)
    }

    func follow(_ route: SharedImportRoute) {
        switch route {
        case .link(let url):
            open = ImportRequest(way: .Link, url: url)
        case .recipe(let recipeId):
            open = nil
            openImported(recipeId)
        case .job(let jobId):
            awaitedJobId = jobId
            openAwaitedJob()
        }
    }

    private func openAwaitedJob() {
        guard let job = state.jobs.first(where: { $0.id == awaitedJobId }) else { return }
        awaitedJobId = nil
        openJob(job)
    }

    /// The import that was being watched is over.
    func imported(_ recipeId: String) {
        handled.insert(recipeId)
        open = nil
        openImported(recipeId)
    }

    func openImported(_ recipeId: String) {
        quickLookRecipeId = recipeId
        recipeToOpen = recipeId
    }

    /// Any recipe opened by hand, or none: the card is only for the visit right after importing.
    func recipeShown(_ recipeId: String?) {
        if recipeId != quickLookRecipeId { quickLookRecipeId = nil }
    }

    func dismissQuickLook() {
        quickLookRecipeId = nil
    }

    // MARK: Jobs

    func dismiss(_ job: ImportJob) {
        vm.onEvent(event: ImportHubIntent.Dismissed(jobId: job.id))
    }

    /// The results of a list stay on Recipes until they've been looked at.
    func reportSeen(_ reportId: String) {
        for job in state.jobs {
            if case .finished(let box) = job.phase.sealedType(), box.value.report.id == reportId { dismiss(job) }
        }
    }

    /// Links kept while offline go out as soon as the app is looked at again.
    func resumed() {
        endBackgroundTask()
        vm.onEvent(event: ImportHubIntent.Resumed.shared)
    }

    /// Asks iOS for a moment to finish sending, so that photos aren't cut off halfway.
    func backgrounded() {
        guard hasRunning, backgroundTask == .invalid else { return }
        backgroundTask = UIApplication.shared.beginBackgroundTask { [weak self] in self?.endBackgroundTask() }
    }

    private func endBackgroundTask() {
        guard backgroundTask != .invalid else { return }
        UIApplication.shared.endBackgroundTask(backgroundTask)
        backgroundTask = .invalid
    }

    private var hasRunning: Bool {
        state.jobs.contains { if case .running = $0.phase.sealedType() { true } else { false } }
    }

    /// A recipe that finished importing out of sight.
    private func announceDone() {
        guard open == nil else { return }
        for job in state.jobs {
            guard case .done(let box) = job.phase.sealedType() else { continue }
            let recipe = box.value.recipe
            // One that was watched to the end has opened its recipe already.
            guard handled.insert(recipe.id).inserted else { continue }
            dismiss(job)
            let id = recipe.id
            snackbar = SnackbarMessage(
                text: String(localized: "Imported “\(recipe.name)”."),
                actionLabel: String(localized: "Open"),
                action: { [weak self] in self?.openImported(id) }
            )
        }
    }
}

extension ImportAi {
    /// Known to have no AI provider, which half the ways in need.
    var needsSetUp: Bool { loaded && !enabled }
}

// MARK: - Menu

/// Import in the iPad's toolbar, opening the menu as a popover. The iPhone has it above the tab bar.
struct ImportMenuButton: View {
    let hub: ImportHubModel
    let onSetUpAi: () -> Void

    var body: some View {
        Button("Import", systemImage: "square.and.arrow.down") { hub.isChoosingWay = true }
            .popover(isPresented: Binding(get: { hub.isChoosingWay }, set: { hub.isChoosingWay = $0 })) {
                ImportMenu(hub: hub, onSetUpAi: onSetUpAi)
                    .frame(idealWidth: 376)
                    .onDisappear { hub.menuClosed() }
            }
    }
}

/// The ways in, connected to the hub.
struct ImportMenu: View {
    let hub: ImportHubModel
    let onSetUpAi: () -> Void

    var body: some View {
        ImportWaysView(
            ai: hub.state.ai,
            onPick: { way, url in hub.openAfterMenu(ImportRequest(way: way, url: url)) },
            onSetUpAi: { hub.afterMenu(onSetUpAi) }
        )
    }
}

/// "Import a recipe": every way in that works with this group's AI settings.
struct ImportWaysView: View {
    let ai: ImportAi
    let onPick: (ImportWay, String?) -> Void
    let onSetUpAi: () -> Void
    @State private var nothingCopied = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 4) {
                Text("Import a recipe")
                    .font(OpenSimmerFont.titleLarge)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.horizontal, 8)
                    .padding(.bottom, 8)
                HStack(spacing: 16) {
                    rowText(
                        "Copied link",
                        nothingCopied
                            ? String(localized: "There’s no link in what you copied last.")
                            : String(localized: "Uses the link you copied last"),
                        icon: "doc.on.clipboard"
                    )
                    ImportPasteButton { text in
                        if let link = ImportLinks.shared.first(text: text) { onPick(.Link, link) } else { nothingCopied = true }
                    }
                }
                .padding(.horizontal, 8)
                .frame(minHeight: 64)
                RowDivider().padding(.vertical, 4)
                rows
                if ai.needsSetUp {
                    let missing = String(localized: "Photos, plain text, documents and videos need an AI provider. Your group doesn’t have one yet.")
                    ImportBanner(
                        icon: "sparkles",
                        text: ai.canSetUp ? missing : missing + " " + String(localized: "Ask a group admin to set one up."),
                        action: ai.canSetUp ? (String(localized: "Set up AI"), onSetUpAi) : nil
                    )
                    .padding(.top, 8)
                } else {
                    ImportBanner(
                        icon: "square.and.arrow.up",
                        text: String(localized: "Reading a recipe in your browser? Share the page and pick OpenSimmer.")
                    )
                    .padding(.top, 8)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 24)
            .padding(.bottom, 16)
        }
        .scrollBounceBehavior(.basedOnSize)
    }

    @ViewBuilder
    private var rows: some View {
        row("From a link", String(localized: "A recipe page or a cooking video"), icon: "link", way: .Link)
        if ai.enabled {
            if ai.canReadPhotos {
                row("From photos", String(localized: "A cookbook page, a recipe card, a screenshot"), icon: "camera", way: .Photos)
            }
            row("From text", String(localized: "Paste it from a message or an email"), icon: "text.alignleft", way: .Text)
            row("From a file", String(localized: "PDF, Word, or a Mealie export"), icon: "doc.text", way: .File)
        } else {
            row("From page code", String(localized: "HTML or JSON you copied from a site"), icon: "chevron.left.forwardslash.chevron.right", way: .Text)
            row("From a Mealie export", String(localized: "A .zip saved from another Mealie"), icon: "doc.zipper", way: .File)
        }
        row("Several links", String(localized: "Bring over a whole list at once"), icon: "text.badge.plus", way: .Several)
    }

    private func row(_ title: LocalizedStringKey, _ sub: String, icon: String, way: ImportWay) -> some View {
        Button { onPick(way, nil) } label: {
            rowText(title, sub, icon: icon)
                .padding(.horizontal, 8)
                .frame(minHeight: 64)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func rowText(_ title: LocalizedStringKey, _ sub: String, icon: String) -> some View {
        HStack(spacing: 16) {
            Image(systemName: icon)
                .font(.system(size: 19))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 26)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                Text(sub)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

// MARK: - Cards

/// A card per import that is running, over or failed; the waiting links share one.
struct ImportJobCards: View {
    let hub: ImportHubModel

    /// Whether there is anything to show: a finished recipe gets a message instead of a card.
    static func hasCards(_ jobs: [ImportJob]) -> Bool {
        jobs.contains { if case .done = $0.phase.sealedType() { false } else { true } }
    }

    private var waiting: [ImportJob] {
        hub.state.jobs.filter { if case .waiting = $0.phase.sealedType() { true } else { false } }
    }

    var body: some View {
        VStack(spacing: 8) {
            ForEach(hub.state.jobs, id: \.id) { card($0) }
            if !waiting.isEmpty {
                ImportJobCard(
                    icon: "clock",
                    title: String(localized: "\(linkCount(waiting.count)) waiting"),
                    sub: waiting.count == 1
                        ? String(localized: "Imports when your server is reachable")
                        : String(localized: "They import when your server is reachable")
                ) { hub.isShowingWaiting = true }
            }
        }
        .sheet(
            isPresented: Binding(get: { hub.isShowingWaiting && !waiting.isEmpty }, set: { hub.isShowingWaiting = $0 }),
            onDismiss: { hub.menuClosed() }
        ) {
            WaitingLinksSheet(
                waiting: waiting,
                onOpen: { hub.openAfterMenu(ImportRequest(way: .Link, jobId: $0.id)) },
                onRemove: hub.dismiss
            )
        }
    }

    @ViewBuilder
    private func card(_ job: ImportJob) -> some View {
        switch job.phase.sealedType() {
        case .running(let box):
            if case .several(let several) = job.source.sealedType() {
                ImportJobCard(
                    icon: nil,
                    title: String(localized: "Importing \(linkCount(several.value.links.count))"),
                    sub: String(localized: "You’ll see the results here when it’s done")
                )
            } else {
                let message = (box.value.message ?? String(localized: "Sending it to your server"))
                    .trimmingCharacters(in: CharacterSet(charactersIn: ".…"))
                ImportJobCard(icon: nil, title: String(localized: "Importing a recipe"), sub: message + "…") { hub.openJob(job) }
            }
        case .reconnecting:
            ImportJobCard(
                icon: nil,
                title: String(localized: "Importing a recipe"),
                sub: String(localized: "Looking for it on your server…")
            ) { hub.openJob(job) }
        case .finished(let box):
            let report = box.value.report
            let failed = report.failed.count
            ImportJobCard(
                icon: "checkmark.circle",
                title: String(localized: "Import finished"),
                sub: failed > 0
                    ? String(localized: "\(report.imported.count) imported, \(failed) didn’t work")
                    : String(localized: "\(report.imported.count) imported")
            ) { hub.reportToOpen = report.id }
        case .failed:
            ImportJobCard(
                icon: "exclamationmark.circle",
                title: String(localized: "Import didn’t work"),
                sub: ImportSourceText(source: job.source).title
            ) { hub.openJob(job) }
        case .waiting, .done:
            EmptyView()
        }
    }
}

/// `icon` nil shows a spinner.
struct ImportJobCard: View {
    let icon: String?
    let title: String
    let sub: String
    var action: (() -> Void)?

    var body: some View {
        if let action {
            Button(action: action) { content }.buttonStyle(.plain)
        } else {
            content
        }
    }

    private var content: some View {
        HStack(spacing: 16) {
            Group {
                if let icon {
                    Image(systemName: icon).font(.system(size: 20))
                } else {
                    ProgressView().tint(OpenSimmerColor.onPrimaryContainer)
                }
            }
            .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
            .frame(width: 48, height: 48)
            .background(OpenSimmerColor.primaryContainer, in: RoundedRectangle(cornerRadius: 8))
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(OpenSimmerFont.titleMedium).foregroundStyle(OpenSimmerColor.onSurface)
                Text(sub)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if action != nil {
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .accessibilityHidden(true)
            }
        }
        .padding(12)
        .background(OpenSimmerColor.primaryContainer.opacity(0.4), in: RoundedRectangle(cornerRadius: 12))
        .contentShape(RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .combine)
    }
}

/// The links kept while the server was out of reach, to look at or drop.
struct WaitingLinksSheet: View {
    let waiting: [ImportJob]
    let onOpen: (ImportJob) -> Void
    let onRemove: (ImportJob) -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ThemedList {
                Section {
                    ForEach(waiting, id: \.id) { job in
                        let source = ImportSourceText(source: job.source)
                        HStack(spacing: 12) {
                            Button { onOpen(job) } label: {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(source.title).font(OpenSimmerFont.bodyLarge).foregroundStyle(OpenSimmerColor.onSurface)
                                    Text(source.sub)
                                        .font(OpenSimmerFont.bodySmall)
                                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                        .lineLimit(1)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .contentShape(Rectangle())
                            }
                            Button { onRemove(job) } label: {
                                Image(systemName: "xmark").frame(width: 44, height: 44).contentShape(Rectangle())
                            }
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .accessibilityLabel("Don’t import \(source.sub)")
                        }
                        .buttonStyle(.plain)
                    }
                } header: {
                    Text("These import the next time OpenSimmer is open and reaches your server.")
                        .font(OpenSimmerFont.bodyMedium)
                        .textCase(nil)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .navigationTitle("Waiting to import")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", systemImage: "checkmark") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}
