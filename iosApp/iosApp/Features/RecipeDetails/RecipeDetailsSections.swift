import SwiftUI
import Shared

/// Section views ported from recipes/presentation/details/RecipeDetailsSections.kt.

struct IngredientsSection: View {
    let recipe: RecipeDetailUi
    var columns = 1
    let onAddServing: () -> Void
    let onRemoveServing: () -> Void
    let onAddToList: () -> Void

    var body: some View {
        SectionCard {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 12) {
                    Text("Ingredients")
                        .font(SimmerlyFont.headlineSmall)
                    Spacer(minLength: 0)
                    StepperPill(
                        label: recipe.formattedServings,
                        showButtons: recipe.isParsed,
                        canDecrease: recipe.servings > 1,
                        onDecrease: onRemoveServing,
                        onIncrease: onAddServing
                    )
                }

                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(recipe.ingredientSections.enumerated()), id: \.offset) { index, section in
                        if let title = section.title {
                            // The darkest primary tone (lightest in dark mode), so headings stand
                            // apart from ingredient text.
                            Text(title)
                                .font(SimmerlyFont.titleMedium)
                                .foregroundStyle(SimmerlyColor.onPrimaryContainer)
                                .accessibilityAddTraits(.isHeader)
                                .padding(.top, index == 0 ? 0 : 20)
                                .padding(.bottom, 4)
                        }
                        IngredientRows(
                            ingredients: section.ingredients,
                            columns: columns,
                            dividerOnTop: section.title == nil
                        )
                    }
                }
                .padding(.top, 12)

                if !recipe.tools.isEmpty {
                    Text("Tools")
                        .font(SimmerlyFont.headlineSmall)
                        .padding(.top, 24)
                        .padding(.bottom, 8)
                    ForEach(recipe.tools, id: \.id) { tool in
                        Text(tool.name)
                            .font(SimmerlyFont.bodyMedium)
                    }
                }

                Button(action: onAddToList) {
                    HStack(spacing: 8) {
                        Image(systemName: "cart.badge.plus")
                            .font(.system(size: 17))
                        Text("Add to shopping list")
                            .font(SimmerlyFont.titleSmall)
                    }
                    .foregroundStyle(SimmerlyColor.onSurface)
                    .frame(maxWidth: .infinity, minHeight: 40)
                    .overlay(
                        Capsule().strokeBorder(SimmerlyColor.outline, lineWidth: 1)
                    )
                }
                .buttonStyle(.plain)
                .padding(.top, 16)
            }
        }
    }
}

/// Port of StepperPill: a rounded track holding a minus button, the label and a plus button. With
/// `showButtons` off (an unparsed recipe can't be scaled) only the label shows.
struct StepperPill: View {
    let label: String
    var showButtons = true
    var canDecrease = true
    var canIncrease = true
    var decreaseLabel = String(localized: "Fewer servings")
    var increaseLabel = String(localized: "More servings")
    var labelMinWidth: CGFloat = 76
    let onDecrease: () -> Void
    let onIncrease: () -> Void

    var body: some View {
        HStack(spacing: 2) {
            if showButtons {
                button("minus", decreaseLabel, enabled: canDecrease, action: onDecrease)
            }
            Text(label)
                .font(SimmerlyFont.labelLarge.weight(.semibold))
                .frame(minWidth: showButtons ? labelMinWidth : 0)
                .padding(.horizontal, showButtons ? 0 : 12)
            if showButtons {
                button("plus", increaseLabel, enabled: canIncrease, action: onIncrease)
            }
        }
        .padding(2)
        .background(SimmerlyColor.surfaceContainer, in: Capsule())
    }

    private func button(_ icon: String, _ label: String, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(SimmerlyColor.onSurface.opacity(enabled ? 1 : 0.38))
                .frame(width: 32, height: 32)
                .background(SimmerlyColor.surface, in: Circle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel(label)
    }
}

/// One section's ingredients, filled row by row, so with several columns they read left to right.
private struct IngredientRows: View {
    let ingredients: [IngredientUi]
    let columns: Int
    /// Off under a section heading, which already sets its first row apart.
    let dividerOnTop: Bool

    var body: some View {
        let rows = stride(from: 0, to: ingredients.count, by: columns).map {
            Array(ingredients[$0..<min($0 + columns, ingredients.count)])
        }
        ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
            HStack(alignment: .top, spacing: 24) {
                ForEach(row, id: \.referenceId) { ingredient in
                    IngredientEntry(ingredient: ingredient, hasDivider: index != 0 || dividerOnTop)
                }
                ForEach(0..<(columns - row.count), id: \.self) { _ in
                    Color.clear.frame(maxWidth: .infinity)
                }
            }
        }
    }
}

/// Two columns: the quantity in a fixed-width gutter so every ingredient name starts on the same
/// vertical line, then the name with its note underneath. Matches IngredientEntry in
/// recipes/presentation/details/RecipeDetailsSections.kt.
private struct IngredientEntry: View {
    let ingredient: IngredientUi
    let hasDivider: Bool

    /// Wider than the design's 78px: that artboard used abbreviated units ("1 tbsp"), but Mealie
    /// spells them out when a unit has useAbbreviation off, and "2 tablespoons" has to fit.
    private static let quantityWidth: CGFloat = 104

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if hasDivider { Divider().overlay(SimmerlyColor.surfaceContainer) }
            HStack(alignment: .top, spacing: 10) {
                Text(ingredient.formattedQuantity(format: AppSettings.shared.amountFormat) ?? "")
                    .font(SimmerlyFont.titleSmall)
                    .foregroundStyle(SimmerlyColor.secondary)
                    .frame(width: Self.quantityWidth, alignment: .leading)
                VStack(alignment: .leading, spacing: 0) {
                    // A line Mealie couldn't parse shows as typed, markdown included.
                    MarkdownText(markdown: ingredient.formattedDisplay)
                        .font(SimmerlyFont.recipeBodyMedium)
                    if let note = ingredient.note, !note.isEmpty {
                        MarkdownText(markdown: note)
                            .font(SimmerlyFont.bodySmall)
                            .foregroundStyle(SimmerlyPalette.neutral500)
                    }
                    if let substitutions = ingredient.substitutionText {
                        Text(substitutions)
                            .font(SimmerlyFont.bodySmall)
                            .foregroundStyle(SimmerlyPalette.neutral500)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.vertical, 9)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct InstructionsSection: View {
    let instructions: [InstructionUi]
    let ingredients: [IngredientUi]
    /// Wide layouts put step photos in a column beside the text, as Android does.
    var imagesOnSide = false

    private var ingredientsById: [String: IngredientUi] {
        Dictionary(uniqueKeysWithValues: ingredients.map { ($0.referenceId, $0) })
    }

    var body: some View {
        SectionCard {
            VStack(alignment: .leading, spacing: 0) {
                Text("Instructions")
                    .font(SimmerlyFont.headlineSmall)

                ForEach(Array(instructions.enumerated()), id: \.element.id) { index, instruction in
                    // A step's title is the heading of the section it starts, the same way Mealie
                    // stores ingredient sections on their first ingredient.
                    let section = instruction.title?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                    if !section.isEmpty {
                        if index != 0 { Divider().overlay(SimmerlyColor.outlineVariant) }
                        Text(section)
                            .font(SimmerlyFont.titleMedium)
                            .foregroundStyle(SimmerlyColor.secondary)
                            .accessibilityAddTraits(.isHeader)
                            .padding(.top, index == 0 ? 16 : 24)
                    }
                    InstructionEntry(
                        stepNumber: index + 1,
                        instruction: instruction,
                        ingredients: instruction.ingredientIds.compactMap { ingredientsById[$0] },
                        imagesOnSide: imagesOnSide,
                        hasDivider: section.isEmpty
                    )
                    // Only the first step clears the heading; the rest butt up against the
                    // divider that closes the step above them. A section heading already draws it.
                    .padding(.top, index == 0 && section.isEmpty ? 12 : 0)
                }
            }
        }
    }
}

private struct InstructionEntry: View {
    let stepNumber: Int
    let instruction: InstructionUi
    let ingredients: [IngredientUi]
    let imagesOnSide: Bool
    let hasDivider: Bool

    /// Step photos are cropped to a consistent band rather than each taking whatever height its
    /// aspect ratio implies, matching the design.
    private static let imageHeight: CGFloat = 260

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if hasDivider { Divider().overlay(SimmerlyColor.outlineVariant) }
            HStack(alignment: .top, spacing: 20) {
                Text("\(stepNumber)")
                    .font(SimmerlyFont.titleSmall)
                    .fontWeight(.bold)
                    .foregroundStyle(SimmerlyColor.secondary)
                    .frame(width: 36, height: 36)
                    .background(SimmerlyColor.primaryContainer, in: Circle())

                VStack(alignment: .leading, spacing: 16) {
                    // Skip the generated "Step N" heading — the badge to the left already says it.
                    if instruction.hasOwnSummary && !instruction.summary.isEmpty {
                        Text(instruction.summary)
                            .font(SimmerlyFont.titleLarge)
                            .foregroundStyle(SimmerlyColor.secondary)
                    }

                    if !ingredients.isEmpty {
                        FlowLayout(spacing: 8) {
                            ForEach(ingredients, id: \.referenceId) { ingredient in
                                IngredientChip(ingredient: ingredient)
                            }
                        }
                    }

                    if imagesOnSide && !instruction.images.isEmpty {
                        HStack(alignment: .top, spacing: 20) {
                            stepText
                            VStack(spacing: 12) { stepImages }
                                .frame(width: 240)
                        }
                    } else {
                        stepText
                        stepImages
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.vertical, 20)
        }
    }

    private var stepText: some View {
        MarkdownBlocks(markdown: instruction.text)
            .font(SimmerlyFont.recipeBodyLarge)
            .lineSpacing(3)
            .frame(maxWidth: 640, alignment: .leading)
    }

    @ViewBuilder
    private var stepImages: some View {
        ForEach(instruction.images, id: \.self) { image in
                                // The image goes in an overlay over a fixed-size spacer rather than
                                // being sized directly: `.aspectRatio(.fill)` reports whatever width it
                                // needs to cover the height, and `.frame(maxWidth: .infinity)` does not
                                // clamp that, so sizing it directly widens the whole card off-screen.
                                Color.clear
                                    .frame(maxWidth: .infinity)
                                    .frame(height: Self.imageHeight)
                                    .overlay {
                                        RemoteImage(url: image) {
                                            Rectangle().fill(SimmerlyColor.surfaceContainer)
                                        }
                                        .aspectRatio(contentMode: .fill)
                                    }
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                            }
    }
}

private struct IngredientChip: View {
    let ingredient: IngredientUi

    var body: some View {
        HStack(spacing: 4) {
            if let quantity = ingredient.formattedQuantity(format: AppSettings.shared.amountFormat) {
                Text(quantity)
                    .fontWeight(.bold)
            }
            Text(ingredient.chipLabel)
        }
        .font(SimmerlyFont.bodySmall)
        .foregroundStyle(SimmerlyColor.onTertiaryContainer)
        .padding(.vertical, 4)
        .padding(.horizontal, 8)
        .background(SimmerlyColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
    }
}

struct NotesSection: View {
    let notes: [Note]
    var columns = 1

    var body: some View {
        SectionCard {
            VStack(alignment: .leading, spacing: 24) {
                Text("Notes")
                    .font(SimmerlyFont.headlineSmall)

                let rows = stride(from: 0, to: notes.count, by: columns).map {
                    Array(notes[$0..<min($0 + columns, notes.count)])
                }
                ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                    HStack(alignment: .top, spacing: 24) {
                        ForEach(row, id: \.id) { note in
                            VStack(alignment: .leading, spacing: 6) {
                                if !note.title.isEmpty {
                                    Text(note.title)
                                        .font(SimmerlyFont.titleLarge)
                                        .foregroundStyle(SimmerlyColor.secondary)
                                }
                                MarkdownBlocks(markdown: note.text)
                                    .font(SimmerlyFont.bodyMedium)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        ForEach(0..<(columns - row.count), id: \.self) { _ in
                            Color.clear.frame(maxWidth: .infinity)
                        }
                    }
                }
            }
        }
    }
}

struct NutritionSection: View {
    let nutrition: NutritionUi
    /// Headline-fact tiles per row: 2 on a phone, 4 on wider layouts.
    var tileColumns = 2

    /// Headline facts shown as tiles: the label sharedLogic gives an entry, to the short form shown.
    private static let tileLabels = [
        ("Calories", String(localized: "Cal")),
        ("Protein", String(localized: "Protein")),
        ("Carbohydrates", String(localized: "Carbs")),
        ("Fat", String(localized: "Fat")),
    ]

    var body: some View {
        let entries = nutrition.entries
        let tiles: [(String, String)] = Self.tileLabels.compactMap { label, short in
            entries.first { $0.label == label }.map { (short, Self.abbreviateUnit($0.value)) }
        }
        let rest = entries.filter { entry in !Self.tileLabels.contains { $0.0 == entry.label } }
        SectionCard {
            VStack(alignment: .leading, spacing: 12) {
                Text("Nutrition")
                    .font(SimmerlyFont.titleLarge)

                ForEach(Array(chunks(tiles, size: tileColumns).enumerated()), id: \.offset) { _, row in
                    HStack(spacing: 12) {
                        ForEach(row, id: \.0) { short, value in
                            VStack(alignment: .leading, spacing: 4) {
                                Text(short)
                                    .font(SimmerlyFont.bodySmall)
                                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                                Text(value)
                                    .font(SimmerlyFont.headlineMedium)
                                    .minimumScaleFactor(0.7)
                                    .lineLimit(1)
                            }
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(SimmerlyColor.surface, in: RoundedRectangle(cornerRadius: 12))
                            .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
                        }
                        ForEach(0..<(tileColumns - row.count), id: \.self) { _ in
                            Color.clear.frame(maxWidth: .infinity)
                        }
                    }
                }

                // The remaining facts as a two-column list. The label list and its order live in
                // NutritionUi.kt so both platforms render the same facts.
                ForEach(Array(chunks(rest, size: 2).enumerated()), id: \.offset) { _, row in
                    HStack(alignment: .top, spacing: 24) {
                        ForEach(row, id: \.label) { entry in
                            VStack(alignment: .leading, spacing: 0) {
                                Divider().overlay(SimmerlyColor.surfaceContainer)
                                HStack {
                                    Text(entry.label)
                                        .font(SimmerlyFont.bodySmall)
                                    Spacer()
                                    Text(entry.value)
                                        .font(SimmerlyFont.bodySmall)
                                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                                }
                                .padding(.vertical, 7)
                            }
                            .frame(maxWidth: .infinity)
                        }
                        ForEach(0..<(2 - row.count), id: \.self) { _ in
                            Color.clear.frame(maxWidth: .infinity)
                        }
                    }
                }
                .padding(.top, -4)
            }
        }
    }

    private func chunks<T>(_ items: [T], size: Int) -> [[T]] {
        stride(from: 0, to: items.count, by: size).map { Array(items[$0..<min($0 + size, items.count)]) }
    }

    /// "30 grams" -> "30g", "400 milligrams" -> "400mg", "620 calories" -> "620 kcal".
    private static func abbreviateUnit(_ value: String) -> String {
        value
            .replacingOccurrences(of: #"\s*milligrams?\b"#, with: "mg", options: [.regularExpression, .caseInsensitive])
            .replacingOccurrences(of: #"\s*grams?\b"#, with: "g", options: [.regularExpression, .caseInsensitive])
            .replacingOccurrences(of: #"\s*(kilocalories|calories)\b"#, with: " kcal", options: [.regularExpression, .caseInsensitive])
    }
}

struct RecipeSettingsSheet: View {
    let settings: Settings
    let onSettingChanged: (Settings) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Recipe Settings")
                .font(SimmerlyFont.headlineSmall)

            Toggle(
                "Public Recipe",
                isOn: Binding(
                    get: { settings.`public` },
                    set: {
                        onSettingChanged(settings.copy(
                            public: $0,
                            showNutrition: settings.showNutrition,
                            showAssets: settings.showAssets,
                            landscapeView: settings.landscapeView,
                            disableComments: settings.disableComments,
                            locked: settings.locked
                        ))
                    }
                )
            )
            Toggle(
                "Show Nutrition Values",
                isOn: Binding(
                    get: { settings.showNutrition },
                    set: {
                        onSettingChanged(settings.copy(
                            public: settings.`public`,
                            showNutrition: $0,
                            showAssets: settings.showAssets,
                            landscapeView: settings.landscapeView,
                            disableComments: settings.disableComments,
                            locked: settings.locked
                        ))
                    }
                )
            )
            Toggle(
                "Disable Comments",
                isOn: Binding(
                    get: { settings.disableComments },
                    set: {
                        onSettingChanged(settings.copy(
                            public: settings.`public`,
                            showNutrition: settings.showNutrition,
                            showAssets: settings.showAssets,
                            landscapeView: settings.landscapeView,
                            disableComments: $0,
                            locked: settings.locked
                        ))
                    }
                )
            )
            Toggle(
                "Locked",
                isOn: Binding(
                    get: { settings.locked },
                    set: {
                        onSettingChanged(settings.copy(
                            public: settings.`public`,
                            showNutrition: settings.showNutrition,
                            showAssets: settings.showAssets,
                            landscapeView: settings.landscapeView,
                            disableComments: settings.disableComments,
                            locked: $0
                        ))
                    }
                )
            )

            Spacer()
        }
        .padding(16)
        .tint(SimmerlyColor.primary)
    }
}
