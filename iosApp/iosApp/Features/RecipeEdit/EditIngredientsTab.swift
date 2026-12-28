import Shared
import SwiftUI

/// The ingredients as rows: tap one to edit it, hold and drag to move it. Sections are rows too.
struct EditIngredientsList: View {
    let state: RecipeEditState
    /// Beside the steps it carries its own heading; on a phone the tab names it.
    let titled: Bool
    var wide = false
    let onEvent: (RecipeEditIntent) -> Void
    let onOpenSheet: (EditSheet) -> Void

    var body: some View {
        let rows = state.ingredientRows
        List {
            Group {
                if titled {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Ingredients").font(OpenSimmerFont.titleLarge).accessibilityAddTraits(.isHeader)
                        EditHint("Touch and hold to move")
                    }
                    .editRow(top: 16, bottom: 8)
                }
                if state.draft.plainTextCount > 0 {
                    plainTextBanner.editRow(top: titled ? 0 : 16, bottom: 8)
                }
                if !titled {
                    EditHint("Tap an ingredient to edit it. Touch and hold to move it.").editRow(top: 12, bottom: 4)
                }
            }
            ForEach(Array(rows.enumerated()), id: \.element.key) { index, row in
                Group {
                    if row.isSection {
                        HStack(spacing: 8) {
                            DragGrip()
                            EditSectionHeading(
                                title: Binding(
                                    get: { row.title },
                                    set: { onEvent(RecipeEditIntent.SectionTitleChanged(key: row.key, title: $0)) }
                                ),
                                removeLabel: "Remove section",
                                onRemove: { onEvent(RecipeEditIntent.RemoveSection(key: row.key)) }
                            )
                        }
                        .editRow(top: 8)
                    } else {
                        Button { onEvent(RecipeEditIntent.OpenIngredient(index: Int32(index))) } label: { ingredient(row) }
                            .buttonStyle(.plain)
                            .editRow()
                    }
                }
                // Dragging isn't available to VoiceOver here, so moving is an action too.
                .accessibilityActions {
                    if index > 0 { Button("Move up") { move(index, index - 1) } }
                    if index < rows.count - 1 { Button("Move down") { move(index, index + 1) } }
                }
            }
            .onMove { source, destination in
                guard let moved = movedIndex(from: source, to: destination) else { return }
                onEvent(RecipeEditIntent.MoveIngredient(from: moved.from, to: moved.to))
            }
            actions.editRow(top: 16, bottom: 40)
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .scrollDismissesKeyboard(.interactively)
        .environment(\.defaultMinListRowHeight, 0)
    }

    private func move(_ from: Int, _ to: Int) {
        onEvent(RecipeEditIntent.MoveIngredient(from: Int32(from), to: Int32(to)))
    }

    private func ingredient(_ row: EditIngredientRow) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            DragGrip()
            Text(row.amount)
                .font(OpenSimmerFont.titleSmall)
                .frame(width: 96, alignment: .leading)
            VStack(alignment: .leading, spacing: 2) {
                Text(row.title).font(OpenSimmerFont.bodyMedium)
                if !row.note.isEmpty {
                    MarkdownText(markdown: row.note)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                if let substitutions = row.substitutions?.localized {
                    Text(substitutions).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                if row.isPlainText {
                    Text("Plain text")
                        .font(OpenSimmerFont.labelSmall)
                        .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 4))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Image(systemName: "chevron.right")
                .font(.system(size: 12, weight: .semibold))
                .foregroundStyle(OpenSimmerColor.outline)
                .accessibilityHidden(true)
        }
        .foregroundStyle(OpenSimmerColor.onSurface)
        .padding(.vertical, 12)
        .frame(minHeight: 52)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var plainTextBanner: some View {
        let count = Int(state.draft.plainTextCount)
        return VStack(alignment: .trailing, spacing: 0) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "textformat").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text(count == 1
                    ? "1 ingredient is plain text, so it won’t scale with servings or group on shopping lists."
                    : "\(count) ingredients are plain text, so they won’t scale with servings or group on shopping lists.")
                    .font(OpenSimmerFont.bodyMedium)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            Button(String(localized: "Match \(count) to foods")) {
                onEvent(CheckIntent.ReadPlainText(openFirst: wide))
            }
            .buttonStyle(.borderless)
            .font(OpenSimmerFont.labelLarge)
            .tint(OpenSimmerColor.primary)
            .frame(minHeight: 44)
            .disabled(state.isOffline)
        }
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 12))
    }

    private var actions: some View {
        FlowLayout(spacing: 8) {
            EditAddButton(title: "Ingredient", prominent: true) { onEvent(RecipeEditIntent.OpenIngredient(index: nil)) }
            EditAddButton(title: "Section", icon: "text.alignleft") { onEvent(RecipeEditIntent.AddSection.shared) }
            EditAddButton(title: "Paste a list", icon: "doc.on.clipboard") { onOpenSheet(.paste) }
                .disabled(state.isOffline)
        }
    }
}

/// The pill buttons that add to a list; `prominent` for the main one.
struct EditAddButton: View {
    let title: LocalizedStringKey
    var icon = "plus"
    var prominent = false
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            IconLabel(title, systemImage: icon)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(prominent ? OpenSimmerColor.onSecondaryContainer : OpenSimmerColor.primary)
                .padding(.horizontal, 16)
                .frame(height: 40)
                .background(prominent ? OpenSimmerColor.secondaryContainer : .clear, in: Capsule())
                .overlay { if !prominent { Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1) } }
                .contentShape(Capsule())
        }
        .buttonStyle(.borderless)
        .opacity(isEnabled ? 1 : 0.45)
    }
}
