import Shared
import SwiftUI

struct EditDetailsTab: View {
    let state: RecipeEditState
    /// The foldable's two columns, each scrolling on its own.
    let columns: Bool
    let pickedPhoto: UIImage?
    let onEvent: (RecipeEditIntent) -> Void
    let onPhoto: @MainActor (UIImage) -> Void
    let onOpenSheet: (EditSheet) -> Void

    var body: some View {
        if columns {
            HStack(alignment: .top, spacing: 0) {
                scroll(.leading)
                scroll(.trailing)
            }
        } else {
            scroll(.stacked)
        }
    }

    private func scroll(_ arrangement: EditDetails.Arrangement) -> some View {
        ScrollView {
            EditDetails(state: state, arrangement: arrangement, pickedPhoto: pickedPhoto, onEvent: onEvent, onPhoto: onPhoto, onOpenSheet: onOpenSheet)
                .frame(maxWidth: 640)
                .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
    }
}

/// The recipe's own fields, in the order each layout reads them (EditDetailsTab.kt).
struct EditDetails: View {
    enum Arrangement {
        /// Phone: everything in one column.
        case stacked
        /// Desktop and iPad: the column always on screen.
        case aside
        /// Foldable: photo, name, description and link; then servings, time and organize.
        case leading, trailing
    }

    let state: RecipeEditState
    let arrangement: Arrangement
    let pickedPhoto: UIImage?
    let onEvent: (RecipeEditIntent) -> Void
    let onPhoto: @MainActor (UIImage) -> Void
    let onOpenSheet: (EditSheet) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            if arrangement != .trailing {
                EditPhotoBlock(state: state, pickedPhoto: pickedPhoto, onEvent: onEvent, onPhoto: onPhoto)
                name
                description
                if arrangement != .stacked { originalLink }
            }
            if arrangement != .leading {
                servings
                time
                organize
                if arrangement == .stacked { originalLink }
            }
        }
        .padding(.horizontal, arrangement == .stacked ? 16 : 24)
        .padding(.top, 16)
        .padding(.bottom, 40)
    }

    private func text(_ value: String, _ intent: @escaping (String) -> RecipeEditIntent) -> Binding<String> {
        Binding(get: { value }, set: { onEvent(intent($0)) })
    }

    private var name: some View {
        OutlinedInput(
            label: String(localized: "Name"),
            text: text(state.draft.name) { RecipeEditIntent.NameChanged(text: $0) },
            error: state.nameMissing ? String(localized: "A recipe needs a name before it can be saved.") : nil
        )
    }

    private var description: some View {
        OutlinedInput(
            label: String(localized: "Description"),
            text: text(state.draft.descriptionText) { RecipeEditIntent.DescriptionChanged(text: $0) },
            minLines: 3
        )
    }

    private var originalLink: some View {
        OutlinedInput(
            label: String(localized: "Original recipe link"),
            text: text(state.draft.originalUrl) { RecipeEditIntent.OriginalUrlChanged(text: $0) },
            placeholder: "https://",
            keyboard: .URL,
            autocapitalize: false
        )
    }

    private var servings: some View {
        let count = Int(state.draft.servings)
        return EditSection(title: "Servings and yield") {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Servings").font(OpenSimmerFont.bodyLarge)
                    EditHint("Ingredients scale from this number")
                }
                Spacer()
                StepperPill(
                    label: "\(count)",
                    canDecrease: count > 1,
                    labelMinWidth: 48,
                    onDecrease: { changeServings(-1) },
                    onIncrease: { changeServings(1) }
                )
            }
            HStack(alignment: .top, spacing: 8) {
                OutlinedInput(
                    label: String(localized: "Makes"),
                    text: text(state.draft.yieldQuantity) { RecipeEditIntent.YieldQuantityChanged(text: $0) },
                    keyboard: .numbersAndPunctuation,
                    autocapitalize: false
                )
                .frame(width: 104)
                OutlinedInput(
                    label: String(localized: "What it makes (optional)"),
                    text: text(state.draft.yieldText) { RecipeEditIntent.YieldTextChanged(text: $0) },
                    autocapitalize: false
                )
            }
        }
    }

    private func changeServings(_ delta: Int32) {
        AppHaptics.tick()
        onEvent(RecipeEditIntent.ServingsChanged(delta: delta))
    }

    /// Prep and cook side by side with total below on a phone; all three in a row beside the rest.
    private var time: some View {
        EditSection(title: "Time") {
            HStack(alignment: .top, spacing: 8) {
                timeField(String(localized: "Prep"), text(state.draft.prepTime) { RecipeEditIntent.PrepTimeChanged(text: $0) })
                timeField(String(localized: "Cook"), text(state.draft.cookTime) { RecipeEditIntent.CookTimeChanged(text: $0) })
                if arrangement != .stacked { totalTime }
            }
            if arrangement == .stacked {
                totalTime
                EditHint("Leave empty to use prep plus cook. Fill it in when there’s resting or chilling time.")
            } else {
                EditHint("Leave Total empty to use prep plus cook. Fill it in when there’s resting or chilling time.")
            }
        }
    }

    private var totalTime: some View {
        timeField(String(localized: "Total"), text(state.draft.totalTime) { RecipeEditIntent.TotalTimeChanged(text: $0) })
    }

    private func timeField(_ label: String, _ value: Binding<String>) -> some View {
        OutlinedInput(label: label, text: value, placeholder: arrangement == .stacked ? String(localized: "e.g. 20 min") : String(localized: "20 min"), autocapitalize: false)
    }

    private var organize: some View {
        EditSection(title: "Organize") {
            ForEach(OrganizerKind.allCases, id: \.self) { kind in
                if kind != .Categories { Divider().overlay(OpenSimmerColor.outlineVariant) }
                organizers(kind)
            }
        }
    }

    private func organizers(_ kind: OrganizerKind) -> some View {
        let chosen = state.chosenOrganizers(kind: kind)
        return VStack(alignment: .leading, spacing: 8) {
            Text(kind.title)
                .font(OpenSimmerFont.labelMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            FlowLayout(spacing: 8) {
                ForEach(chosen, id: \.name) { organizer in
                    HStack(spacing: 0) {
                        Text(organizer.name).font(OpenSimmerFont.labelLarge).lineLimit(1)
                        Button {
                            onEvent(RecipeEditIntent.OrganizerRemoved(kind: kind, organizer: organizer))
                        } label: {
                            Image(systemName: "xmark")
                                .font(.system(size: 11, weight: .semibold))
                                .frame(width: 32, height: 32)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Remove \(organizer.name)")
                    }
                    .padding(.leading, 12)
                    .foregroundStyle(kind.chipText)
                    .background(kind.chipFill, in: RoundedRectangle(cornerRadius: 8))
                }
                Button { onOpenSheet(.organizer(kind)) } label: {
                    RailChip(
                        label: chosen.isEmpty ? kind.addLabel : String(localized: "Add"),
                        systemImage: "plus",
                        toggles: false
                    )
                }
                .buttonStyle(.plain)
                .accessibilityLabel(kind.addLabel)
            }
        }
    }
}

extension OrganizerKind {
    var title: String {
        switch self {
        case .Categories: String(localized: "Categories")
        case .Tags: String(localized: "Tags")
        case .Tools: String(localized: "Tools")
        }
    }

    var addLabel: String {
        switch self {
        case .Categories: String(localized: "Add category")
        case .Tags: String(localized: "Add tag")
        case .Tools: String(localized: "Add tool")
        }
    }

    var searchPrompt: String {
        switch self {
        case .Categories: String(localized: "Search or add categories")
        case .Tags: String(localized: "Search or add tags")
        case .Tools: String(localized: "Search or add tools")
        }
    }

    func createLabel(_ name: String) -> String {
        switch self {
        case .Categories: String(localized: "Add “\(name)” as a new category")
        case .Tags: String(localized: "Add “\(name)” as a new tag")
        case .Tools: String(localized: "Add “\(name)” as a new tool")
        }
    }

    @MainActor fileprivate var chipFill: Color {
        switch self {
        case .Categories: OpenSimmerColor.secondaryContainer
        case .Tags: OpenSimmerColor.tertiaryContainer
        case .Tools: OpenSimmerColor.surfaceContainerHigh
        }
    }

    @MainActor fileprivate var chipText: Color {
        switch self {
        case .Categories: OpenSimmerColor.onSecondaryContainer
        case .Tags: OpenSimmerColor.onTertiaryContainer
        case .Tools: OpenSimmerColor.onSurface
        }
    }
}

/// Pick, or make, the recipe's categories, tags or tools. New ones reach the server on Save.
struct EditOrganizerSheet: View {
    let kind: OrganizerKind
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var query = ""

    var body: some View {
        let name = query.trimmingCharacters(in: .whitespacesAndNewlines)
        NavigationStack {
            ThemedList {
                if state.canCreateOrganizer(kind: kind, name: name) {
                    Button(kind.createLabel(name), systemImage: "plus.circle") {
                        onEvent(RecipeEditIntent.OrganizerCreated(kind: kind, name: name))
                        query = ""
                    }
                }
                ForEach(state.organizerRows(kind: kind, query: query), id: \.id) { row in
                    Button {
                        AppHaptics.toggle(!row.isChosen)
                        onEvent(RecipeEditIntent.OrganizerToggled(kind: kind, organizer: row.organizer))
                    } label: {
                        CheckRow(label: row.organizer.name, detail: row.isNew ? String(localized: "New") : "", checked: row.isChosen)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(row.isChosen ? .isSelected : [])
                }
            }
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(kind.searchPrompt))
            .navigationTitle(kind.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", systemImage: "checkmark") { dismiss() }
                }
            }
        }
    }
}

/// A checkbox, a name and a quiet detail at the end.
struct CheckRow: View {
    let label: String
    let detail: String
    let checked: Bool

    var body: some View {
        HStack(spacing: 12) {
            OpenSimmerCheckbox(checked: checked)
            Text(label).foregroundStyle(OpenSimmerColor.onSurface)
            Spacer()
            if !detail.isEmpty {
                Text(detail).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
        .contentShape(Rectangle())
    }
}
