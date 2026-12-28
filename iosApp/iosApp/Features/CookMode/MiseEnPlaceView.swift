import SwiftUI
import Shared

/// Mirrors recipes/presentation/cookmode/MiseEnPlaceView.kt (design frame 02): every ingredient
/// gets checked off, and tools are called out, before a cook moves into the timed steps. "Add
/// missing" is drawn per the design but intentionally inert — there is no shopping-list feature
/// in the app for it to add to.
struct MiseEnPlaceView: View {
    let state: CookModeState
    let onEvent: (CookModeIntent) -> Void
    let onExit: () -> Void

    private var recipe: RecipeDetailUi { state.recipe }
    private var readyCount: Int { Int(state.readyIngredientCount) }
    private var totalCount: Int { recipe.ingredients.count }
    private var progress: Double { totalCount == 0 ? 0 : Double(readyCount) / Double(totalCount) }
    private var allIngredientsChecked: Bool { totalCount == 0 || readyCount == totalCount }
    private var canStartCooking: Bool { !recipe.instructions.isEmpty && allIngredientsChecked }

    var body: some View {
        VStack(spacing: 0) {
            header
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0) {
                    ForEach(recipe.ingredients, id: \.referenceId) { ingredient in
                        CheckableIngredientRow(
                            ingredient: ingredient,
                            checked: state.checkedIngredientIds.contains(ingredient.referenceId),
                            onToggle: { onEvent(CookModeIntent.ToggleIngredient(referenceId: ingredient.referenceId)) }
                        )
                    }
                    if !recipe.tools.isEmpty {
                        ToolsSection(tools: recipe.tools)
                    }
                }
            }
            bottomBar
        }
        .background(OpenSimmerColor.background)
    }

    private var header: some View {
        VStack(spacing: 0) {
            HStack {
                Button(action: onExit) {
                    Image(systemName: "xmark")
                        .foregroundStyle(OpenSimmerColor.onSurface)
                }
                Text("Mise en place")
                    .font(OpenSimmerFont.headlineSmall)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Button("Skip") { onEvent(CookModeIntent.SkipMiseEnPlace.shared) }
            }
            .padding(.horizontal, 24)
            .frame(height: 64)

            HStack(spacing: 12) {
                Text(recipe.title.localized)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)

                if recipe.isParsed {
                    HStack(spacing: 2) {
                        ServingStepperButton(
                            systemImage: "minus",
                            enabled: recipe.servings > 1,
                            action: { onEvent(CookModeIntent.RemoveServing.shared) }
                        )
                        Text(recipe.formattedServings.localized)
                            .font(OpenSimmerFont.labelMedium)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .frame(minWidth: 76)
                            .multilineTextAlignment(.center)
                        ServingStepperButton(
                            systemImage: "plus",
                            enabled: true,
                            action: { onEvent(CookModeIntent.AddServing.shared) }
                        )
                    }
                } else {
                    Text(recipe.formattedServings.localized)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 4)

            HStack {
                Text("\(readyCount) OF \(totalCount) READY")
                    .font(OpenSimmerFont.labelSmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Spacer()
                HStack(spacing: 6) {
                    Image(systemName: "basket")
                        .font(.system(size: 14))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Text("Add missing")
                        .font(OpenSimmerFont.labelMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(OpenSimmerColor.surfaceContainer, in: Capsule())
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 8)

            ProgressView(value: progress)
                .tint(OpenSimmerColor.primary)
                .padding(.horizontal, 24)
                .padding(.bottom, 8)
        }
    }

    private var bottomBar: some View {
        VStack(spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "eye")
                    .font(.system(size: 14))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text("Screen stays awake while you cook.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            Button {
                onEvent(CookModeIntent.BeginSteps.shared)
            } label: {
                Text("Start cooking")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .disabled(!canStartCooking)
            .controlSize(.large)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }
}

private struct CheckableIngredientRow: View {
    let ingredient: IngredientUi
    let checked: Bool
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack(alignment: .top, spacing: 16) {
                OpenSimmerCheckbox(checked: checked)

                VStack(alignment: .leading, spacing: 2) {
                    HStack(alignment: .top, spacing: 4) {
                        if let quantity = ingredient.formattedQuantity(format: AppSettings.shared.amountFormat) {
                            Text(quantity)
                                .fontWeight(.bold)
                                .strikethrough(checked)
                                .foregroundStyle(checked ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.primary)
                        }
                        Text(ingredient.plainDisplay)
                            .strikethrough(checked)
                            .foregroundStyle(checked ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
                    }
                    .font(OpenSimmerFont.recipeBodyLarge)

                    if let note = ingredient.plainNote, !note.isEmpty {
                        Text(note)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    if let substitutions = ingredient.substitutionText?.localized {
                        Text(substitutions)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 10)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

private struct ToolsSection: View {
    let tools: [Tool]

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("TOOLS")
                .font(OpenSimmerFont.labelSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            FlowLayout(spacing: 8) {
                ForEach(tools, id: \.id) { tool in
                    TagChip(name: tool.name)
                }
            }
        }
        .padding(.horizontal, 24)
        .padding(.vertical, 16)
    }
}

private struct ServingStepperButton: View {
    let systemImage: String
    let enabled: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: 14))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant.opacity(enabled ? 1 : 0.4))
                .frame(width: 32, height: 32)
                .background(OpenSimmerColor.surfaceContainer, in: Circle())
        }
        .disabled(!enabled)
    }
}

// MARK: - Previews
// Mirrors the preview data in recipes/presentation/cookmode/CookStepView.kt (previewCookRecipe)
// and MiseEnPlaceView.kt (previewMiseEnPlaceState) — five ingredients, two checked, three tools.

@MainActor private let previewCookRecipe = RecipeDetailUi(
    id: "preview-recipe",
    title: UiText.Dynamic(text: "Spaghetti Carbonara"),
    image: "",
    descriptionText: UiText.Dynamic(
        text: "A classic Roman pasta dish made with eggs, Pecorino Romano, guanciale, and black pepper."
    ),
    rating: 4.8,
    totalTime: "30 min",
    prepTime: "10 min",
    performTime: "20 min",
    servings: 2.0,
    favorite: false,
    link: nil,
    tags: [],
    categories: [],
    ingredients: [
        IngredientUi(
            referenceId: "ingredient-1",
            quantity: 200.0,
            display: "200 g Spaghetti",
            food: FoodUi(name: "spaghetti", pluralName: "spaghetti"),
            unit: UnitUi(
                name: "gram",
                pluralName: "grams",
                fraction: false,
                abbreviation: "g",
                pluralAbbreviation: "g",
                useAbbreviation: true
            ),
            note: nil,
            baseQuantity: 200.0,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
        IngredientUi(
            referenceId: "ingredient-2",
            quantity: 100.0,
            display: "100 g Guanciale",
            food: nil,
            unit: nil,
            note: "cut into lardons",
            baseQuantity: 100.0,
            scaled: false,
            title: nil,
            substitutionText: UiText.Dynamic(text: "or pancetta, or any fatty bacon"),
            linkedRecipe: nil
        ),
        IngredientUi(
            referenceId: "ingredient-3",
            quantity: 2.0,
            display: "2 Large eggs",
            food: nil,
            unit: nil,
            note: nil,
            baseQuantity: 2.0,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
        IngredientUi(
            referenceId: "ingredient-4",
            quantity: 50.0,
            display: "50 g Pecorino Romano",
            food: nil,
            unit: nil,
            note: nil,
            baseQuantity: 50.0,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
    ],
    instructions: [
        InstructionUi(
            id: "step-1",
            title: nil,
            summary: UiText.Dynamic(text: "Step 1"),
            text: "Bring a large pot of salted water to a boil. Cook the spaghetti for 15–17 minutes, until al dente.",
            images: [],
            hasOwnSummary: false,
            ingredientIds: ["ingredient-1"],
            timerSeconds: nil
        ),
        InstructionUi(
            id: "step-2",
            title: nil,
            summary: UiText.Dynamic(text: "Step 2"),
            text: "Cut the guanciale into short batons. Cook for 8 minutes, until the fat has run clear and the edges are crisp.",
            images: [],
            hasOwnSummary: false,
            ingredientIds: ["ingredient-2"],
            timerSeconds: nil
        ),
        InstructionUi(
            id: "step-3",
            title: nil,
            summary: UiText.Dynamic(text: "Step 3"),
            text: "Whisk the eggs and grated pecorino into a thick paste. Grind in the pepper.",
            images: [],
            hasOwnSummary: false,
            ingredientIds: ["ingredient-3", "ingredient-4"],
            timerSeconds: nil
        ),
    ],
    tools: [
        Tool(id: "tool-1", groupId: "", name: "Large pot"),
        Tool(id: "tool-2", groupId: "", name: "Heavy skillet"),
        Tool(id: "tool-3", groupId: "", name: "Mixing bowl"),
    ],
    nutrition: NutritionUi(
        calories: "620 kcal",
        carbohydrateContent: "72g",
        cholesterolContent: "210mg",
        fatContent: "24g",
        fiberContent: "3g",
        proteinContent: "28g",
        saturatedFatContent: "9g",
        sodiumContent: "580mg",
        sugarContent: "2g",
        transFatContent: "0g",
        unsaturatedFatContent: "13g"
    ),
    notes: [],
    settings: Settings(
        public: true,
        showNutrition: false,
        showAssets: false,
        landscapeView: false,
        disableComments: false,
        locked: false
    ),
    baseServings: 2.0
        )

@MainActor private func previewMiseEnPlaceState(checkedAll: Bool = false) -> CookModeState {
    let checked: Set<String> = checkedAll
        ? Set(previewCookRecipe.ingredients.map(\.referenceId))
        : ["ingredient-1", "ingredient-2"]
    return CookModeState(
        loading: false,
        recipe: previewCookRecipe,
        error: nil,
        phase: .MISE_EN_PLACE,
        stepIndex: 0,
        checkedIngredientIds: checked,
        timers: [],
        notifiedFinishedTimerIds: [],
        nowMillis: 0,
        cookingStartedAtMillis: nil,
        cookingFinishedAtMillis: nil,
        showTimerList: false,
        newTimerDraft: nil,
        selectedRangeOption: nil,
        rating: 0,
        noteDraft: "",
        isSaving: false
    )
}

#Preview {
    MiseEnPlaceView(state: previewMiseEnPlaceState(), onEvent: { _ in }, onExit: {})
}

#Preview("All Checked") {
    MiseEnPlaceView(state: previewMiseEnPlaceState(checkedAll: true), onEvent: { _ in }, onExit: {})
}
