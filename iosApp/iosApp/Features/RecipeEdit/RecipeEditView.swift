import Shared
import SwiftUI

/// Which of the designs the editor follows, by width as in EditLayout.kt: a phone's tabs, the
/// foldable's side-by-side columns, or the desktop's with Details always on screen (iPad).
enum EditLayout {
    case phone, fold, desk

    init(width: CGFloat) {
        self = width >= 1000 ? .desk : width >= 840 ? .fold : .phone
    }

    /// Ingredients sit beside the steps, and a step's options open in its card.
    var isWide: Bool { self != .phone }
}

/// The editor's parts. A phone has one tab each; wider layouts show ingredients and steps together.
enum EditTab: Hashable {
    case details, ingredients, steps, cook, more

    static func tabs(for layout: EditLayout) -> [EditTab] {
        switch layout {
        case .phone: [.details, .ingredients, .steps, .more]
        case .fold: [.details, .cook, .more]
        case .desk: [.cook, .more]
        }
    }

    func label(wide: Bool) -> String {
        switch self {
        case .details: String(localized: "Details")
        case .ingredients: String(localized: "Ingredients")
        case .steps: String(localized: "Steps")
        case .cook: String(localized: "Ingredients and steps")
        case .more: wide ? String(localized: "Nutrition and notes") : String(localized: "More")
        }
    }

    /// The same part in another layout, for when the window changes size mid-edit.
    func matching(_ layout: EditLayout) -> EditTab {
        switch (self, layout) {
        case (.ingredients, .fold), (.ingredients, .desk), (.steps, .fold), (.steps, .desk), (.details, .desk): .cook
        case (.cook, .phone): .ingredients
        default: self
        }
    }
}

/// The sheets over the editor. The view model opens the ingredient editor and the check of a match.
enum EditSheet: Identifiable, Hashable {
    case organizer(OrganizerKind)
    case paste
    case step(key: String, links: Bool)
    case ingredient
    case check

    var id: Self { self }
}

struct RecipeEditView: View {
    let state: RecipeEditState
    let pickedPhoto: UIImage?
    @Binding var snackbar: SnackbarMessage?
    let onEvent: (RecipeEditIntent) -> Void
    let onPhoto: @MainActor (UIImage) -> Void
    /// Opens on the ingredients and matches the plain text ones to foods, as its button would.
    var startMatching = false

    @State private var width: CGFloat = 0
    @State private var tab = EditTab.details
    /// The step whose options are open in its card, on the wide layouts.
    @State private var selectedStep: String?
    @State private var openedSheet: EditSheet?
    @State private var confirmDiscard = false
    @State private var didStartMatching = false

    private var layout: EditLayout { EditLayout(width: width) }

    var body: some View {
        NavigationStack {
            content
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(OpenSimmerColor.background)
                .navigationTitle("Edit recipe")
                .navigationSubtitle(layout.isWide && !state.isLoading ? recipeName : "")
                .navigationBarTitleDisplayMode(.inline)
                // One color across: side-by-side lists would each tint their own part of the bar.
                .toolbarBackground(OpenSimmerColor.background, for: .navigationBar)
                .toolbarBackgroundVisibility(.visible, for: .navigationBar)
                .toolbar { toolbar }
                // While a sheet is up it shows the messages, so they aren't hidden behind it.
                .snackbar(sheet.wrappedValue == nil ? $snackbar : .constant(nil))
        }
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { newWidth in
            // The first layout, so this is only the tab it opens on.
            if width == 0 && startMatching { tab = .ingredients }
            width = newWidth
            tab = tab.matching(EditLayout(width: newWidth))
        }
        .sheet(item: sheet) { sheet in
            sheetContent(sheet)
                .presentationSizing(CheckSizing(isLarge: layout.isWide && state.check != nil))
                .snackbar($snackbar, lift: state.check == nil ? 0 : CheckFooter<EmptyView>.height)
        }
        .alert("Discard your changes?", isPresented: $confirmDiscard) {
            Button("Discard", role: .destructive) { onEvent(RecipeEditIntent.Discard.shared) }
            Button("Keep editing", role: .cancel) {}
        } message: {
            Text("The recipe stays as it was before you started editing.")
        }
        .alert(
            "This recipe changed while you were editing",
            isPresented: Binding(
                get: { state.conflict != nil },
                set: { if !$0 && state.conflict != nil { onEvent(RecipeEditIntent.DismissConflict.shared) } }
            ),
            presenting: state.conflict
        ) { _ in
            Button("Save mine anyway") { onEvent(RecipeEditIntent.SaveAnyway.shared) }
            Button("Discard mine and see theirs", role: .destructive) { onEvent(RecipeEditIntent.DiscardForLatest.shared) }
            Button("Keep editing", role: .cancel) { onEvent(RecipeEditIntent.DismissConflict.shared) }
        } message: { conflict in
            Text(conflictMessage(conflict))
        }
        // A failed name check goes to the field that needs it. The iPad layout always shows it.
        .onChange(of: state.nameMissing) { _, missing in
            if missing && layout != .desk { tab = .details }
        }
        // Once laid out too: the wide layouts open on the first ingredient to check.
        .onChange(of: width > 0 && !state.isLoading && state.loadError == nil, initial: true) { _, ready in
            guard ready, startMatching, !didStartMatching else { return }
            didStartMatching = true
            if state.draft.plainTextCount > 0 { onEvent(CheckIntent.ReadPlainText(openFirst: layout.isWide)) }
        }
    }

    private var recipeName: String {
        let name = state.draft.name.trimmingCharacters(in: .whitespacesAndNewlines)
        return name.isEmpty ? String(localized: "Untitled recipe") : name
    }

    /// Mealie doesn't say who saved, only when.
    private func conflictMessage(_ conflict: ConflictInfo) -> String {
        guard let seconds = conflict.savedAtSeconds else {
            return String(localized: "Someone saved changes. Your server keeps one version, so saving yours replaces theirs.")
        }
        let when = Date(timeIntervalSince1970: seconds).formatted(.relative(presentation: .named))
        return String(localized: "Someone saved changes \(when). Your server keeps one version, so saving yours replaces theirs.")
    }

    // MARK: Bar

    @ToolbarContentBuilder
    private var toolbar: some ToolbarContent {
        ToolbarItem(placement: .cancellationAction) {
            Button("Close", systemImage: "xmark", action: requestClose)
                .keyboardShortcut(.cancelAction)
        }
        if layout.isWide && state.isDirty {
            ToolbarItem(placement: .topBarTrailing) {
                Text(state.isOffline ? "Saved on this device" : "Unsaved changes")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .fixedSize()
            }
            .sharedBackgroundVisibility(.hidden)
        }
        ToolbarItem(placement: .confirmationAction) {
            if state.isSaving {
                ProgressView().accessibilityLabel("Saving")
            } else {
                Button("Save") { onEvent(RecipeEditIntent.Save.shared) }
                    .keyboardShortcut("s", modifiers: .command)
                    .tint(OpenSimmerColor.primary)
                    .disabled(!state.canSave)
            }
        }
    }

    private func requestClose() {
        // A clean close still clears any stored copy, so the next edit starts from the server.
        if state.isDirty { confirmDiscard = true } else { onEvent(RecipeEditIntent.Discard.shared) }
    }

    // MARK: Body

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView()
        } else if state.loadError != nil {
            ContentUnavailableView {
                EmptyStateLabel("Couldn't open this recipe", systemImage: "exclamationmark.triangle")
            } description: {
                Text(state.failedOffline
                    ? "This recipe isn't on this device yet. Connect to your server to edit it."
                    : "Couldn't open this recipe for editing.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            } actions: {
                Button("Close", action: requestClose).outlinedButton()
            }
        } else {
            VStack(spacing: 0) {
                if state.isOffline { offlineBanner }
                if layout == .desk {
                    HStack(spacing: 0) {
                        ScrollView {
                            EditDetails(state: state, arrangement: .aside, pickedPhoto: pickedPhoto, onEvent: onEvent, onPhoto: onPhoto, onOpenSheet: open)
                        }
                        .scrollDismissesKeyboard(.interactively)
                        .frame(width: 380)
                        Divider().overlay(OpenSimmerColor.outlineVariant)
                        tabbed
                    }
                } else {
                    tabbed
                }
            }
            .disabled(state.isSaving)
        }
    }

    private var tabbed: some View {
        VStack(spacing: 0) {
            EditTabBar(tabs: EditTab.tabs(for: layout), selection: $tab, wide: layout.isWide, badge: badge)
            switch tab {
            case .details:
                EditDetailsTab(state: state, columns: layout == .fold, pickedPhoto: pickedPhoto, onEvent: onEvent, onPhoto: onPhoto, onOpenSheet: open)
            case .ingredients:
                EditIngredientsList(state: state, titled: false, onEvent: onEvent, onOpenSheet: open)
            case .steps:
                EditStepsList(state: state, onEvent: onEvent, onOpenSheet: open)
            case .cook:
                ingredientsAndSteps
            case .more:
                EditMoreTab(state: state, columns: layout.isWide, onEvent: onEvent)
            }
        }
    }

    /// Each scrolls on its own, so a step can be written while reading the list. With a step
    /// selected, the ingredients become that step's checklist.
    private var ingredientsAndSteps: some View {
        GeometryReader { geometry in
            HStack(spacing: 0) {
                Group {
                    if let index = state.draft.steps.firstIndex(where: { $0.key == selectedStep }) {
                        StepIngredientsPanel(state: state, index: index, onEvent: onEvent, onDone: { selectedStep = nil })
                    } else {
                        EditIngredientsList(state: state, titled: true, wide: true, onEvent: onEvent, onOpenSheet: open)
                    }
                }
                .frame(width: min(layout == .desk ? 380 : 432, geometry.size.width / 2))
                Divider().overlay(OpenSimmerColor.outlineVariant)
                EditStepsList(state: state, selection: $selectedStep, onEvent: onEvent, onOpenSheet: open)
            }
        }
    }

    private func badge(_ tab: EditTab) -> EditTabBadge? {
        let plain = Int(state.draft.plainTextCount)
        switch tab {
        case .details where state.nameMissing:
            return EditTabBadge(text: "!", accessibility: String(localized: "Needs attention"))
        case .ingredients where plain > 0, .cook where plain > 0:
            return EditTabBadge(text: "\(plain)", accessibility: String(localized: "\(plain) plain text"))
        default:
            return nil
        }
    }

    private var offlineBanner: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "icloud.slash")
            Text("You’re offline. Keep editing: your changes stay on this device, and you can save when you’re back online.")
                .font(OpenSimmerFont.bodyMedium)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(OpenSimmerColor.onSecondaryContainer)
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        // Not up behind the bar, which would take the banner's color.
        .background(OpenSimmerColor.secondaryContainer, ignoresSafeAreaEdges: .horizontal)
        .accessibilityElement(children: .combine)
    }

    // MARK: Sheets

    /// The one sheet showing: one opened here, or one the view model asks for.
    private var sheet: Binding<EditSheet?> {
        Binding(
            get: {
                if let openedSheet { return openedSheet }
                if state.ingredientEditor != nil { return .ingredient }
                if state.check?.isMatch == true { return .check }
                return nil
            },
            set: { newValue in
                guard newValue == nil else { return }
                if openedSheet != nil {
                    // Paste closes while checking its lines too.
                    if openedSheet == .paste && state.check != nil { onEvent(CheckIntent.Close.shared) }
                    openedSheet = nil
                } else if state.ingredientEditor != nil {
                    onEvent(RecipeEditIntent.CloseIngredient.shared)
                } else if state.check != nil {
                    onEvent(CheckIntent.Close.shared)
                }
            }
        )
    }

    private func open(_ sheet: EditSheet) { openedSheet = sheet }

    @ViewBuilder
    private func sheetContent(_ sheet: EditSheet) -> some View {
        switch sheet {
        case .organizer(let kind):
            EditOrganizerSheet(kind: kind, state: state, onEvent: onEvent)
        case .paste:
            PasteIngredientsSheet(state: state, wide: layout.isWide, onEvent: onEvent, onClose: { openedSheet = nil })
        case .step(let key, let links):
            StepSheet(stepKey: key, startWithLinks: links, state: state, onEvent: onEvent)
        case .ingredient:
            if let editor = state.ingredientEditor {
                EditIngredientSheet(editor: editor, state: state, wide: layout.isWide, onEvent: onEvent)
            }
        case .check:
            NavigationStack {
                Lasting(state.check) { check in
                    CheckIngredientsView(state: state, check: check, wide: layout.isWide, onEvent: onEvent, onDone: {})
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                Button("Cancel") { onEvent(CheckIntent.Close.shared) }
                            }
                        }
                }
            }
        }
    }
}

// MARK: - Tab bar

struct EditTabBadge {
    let text: String
    let accessibility: String
}

/// Looks like the recipe page's section tabs, with a badge on what needs a look.
private struct EditTabBar: View {
    let tabs: [EditTab]
    @Binding var selection: EditTab
    let wide: Bool
    let badge: (EditTab) -> EditTabBadge?

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 0) {
                ForEach(tabs, id: \.self) { tab in button(tab) }
            }
            .padding(.horizontal, wide ? 8 : 4)
        }
        .scrollBounceBehavior(.basedOnSize, axes: .horizontal)
        .frame(height: RecipeSectionTabBar.height)
        .overlay(alignment: .bottom) {
            Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1).allowsHitTesting(false)
        }
    }

    private func button(_ tab: EditTab) -> some View {
        let selected = tab == selection
        let badge = badge(tab)
        return Button { selection = tab } label: {
            HStack(spacing: 6) {
                Text(tab.label(wide: wide)).font(OpenSimmerFont.titleSmall)
                if let badge {
                    Text(badge.text)
                        .font(OpenSimmerFont.labelSmall)
                        .foregroundStyle(OpenSimmerColor.onError)
                        .padding(.horizontal, 4)
                        .frame(minWidth: 16, minHeight: 16)
                        .background(OpenSimmerColor.error, in: Capsule())
                        .accessibilityLabel(badge.accessibility)
                }
            }
            .foregroundStyle(OpenSimmerColor.primary.opacity(selected ? 1 : 0.6))
            .padding(.horizontal, 14)
            .frame(maxHeight: .infinity)
            .overlay(alignment: .bottom) {
                Capsule().fill(OpenSimmerColor.primary).frame(height: 3).opacity(selected ? 1 : 0)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

// MARK: - Shared pieces

/// A titled group of fields, in the design's serif heading.
struct EditSection<Content: View>: View {
    let title: LocalizedStringKey
    var subtitle: LocalizedStringKey? = nil
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(OpenSimmerFont.titleLarge).accessibilityAddTraits(.isHeader)
                if let subtitle { EditHint(subtitle) }
            }
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct EditHint: View {
    let text: LocalizedStringKey

    init(_ text: LocalizedStringKey) { self.text = text }

    var body: some View {
        Text(text)
            .font(OpenSimmerFont.bodySmall)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
    }
}

/// An icon and its title, kept together. A `Label` in a List row takes the list's own style, which
/// spreads the two apart and drops the title inside a `FlowLayout`.
struct IconLabel: View {
    let title: Text
    let systemImage: String

    init(_ title: LocalizedStringKey, systemImage: String) {
        self.title = Text(title)
        self.systemImage = systemImage
    }

    init(verbatim title: String, systemImage: String) {
        self.title = Text(verbatim: title)
        self.systemImage = systemImage
    }

    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: systemImage).imageScale(.small).accessibilityHidden(true)
            title.lineLimit(1)
        }
    }
}

/// A row's grip. The whole row is what drags, after a touch and hold.
struct DragGrip: View {
    var body: some View {
        Image(systemName: "line.3.horizontal")
            .font(.system(size: 14))
            .foregroundStyle(OpenSimmerColor.outline)
            .frame(width: 24)
            .accessibilityHidden(true)
    }
}

/// The section heading field above ingredients or steps, with its remove button.
struct EditSectionHeading: View {
    let title: Binding<String>
    let removeLabel: LocalizedStringKey
    let onRemove: () -> Void

    var body: some View {
        HStack(spacing: 4) {
            TextField("Section name", text: title)
                .font(OpenSimmerFont.titleMedium)
                .submitLabel(.done)
                .padding(.horizontal, 12)
                .frame(minHeight: 44)
                .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 8))
            Button(action: onRemove) {
                Image(systemName: "xmark")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(removeLabel)
        }
    }
}

extension View {
    /// A row of the ingredient or step list, drawn on the screen's own background.
    func editRow(top: CGFloat = 0, bottom: CGFloat = 0) -> some View {
        listRowInsets(EdgeInsets(top: top, leading: 16, bottom: bottom, trailing: 16))
            .listRowSeparator(.hidden)
            .listRowBackground(Color.clear)
    }
}

/// Where a row dropped at `destination` (a position before the move) ends up after it.
func movedIndex(from source: IndexSet, to destination: Int) -> (from: Int32, to: Int32)? {
    guard let from = source.first else { return nil }
    let to = destination > from ? destination - 1 : destination
    return from == to ? nil : (Int32(from), Int32(to))
}
