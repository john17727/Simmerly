package dev.juanrincon.opensimmer.recipes.presentation.details.models

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.uiText

/** Amounts as the server has them: calories in its own words, the rest in the unit [entries] gives them. */
data class NutritionUi(
    val calories: String?,
    val carbohydrateContent: String?,
    val cholesterolContent: String?,
    val fatContent: String?,
    val fiberContent: String?,
    val proteinContent: String?,
    val saturatedFatContent: String?,
    val sodiumContent: String?,
    val sugarContent: String?,
    val transFatContent: String?,
    val unsaturatedFatContent: String?
)

enum class NutritionFact {
    Calories, Carbohydrates, Cholesterol, Fat, Fiber, Protein, SaturatedFat, Sodium, Sugar, TransFat, UnsaturatedFat
}

/** One nutrition fact with a value, ready to render: "30 grams", or "30g" where space is short. */
data class NutritionEntryUi(val fact: NutritionFact, val label: UiText, val value: UiText, val shortValue: UiText)

/**
 * The nutrition facts that actually have a value, in the order the recipe detail screens render
 * them. Mealie leaves most of these null on an unparsed recipe, so every UI would otherwise repeat
 * the same eleven null checks — as the Compose and SwiftUI detail screens both used to. Labels live
 * here next to the model for the same reason
 * [dev.juanrincon.opensimmer.recipes.presentation.details.orbit.label] does.
 */
val NutritionUi.entries: List<NutritionEntryUi>
    get() = listOfNotNull(
        calories?.takeIf { it.isNotBlank() }?.let {
            NutritionEntryUi(
                NutritionFact.Calories,
                uiText(StringKey.NutritionCalories),
                it.asUiText(),
                it.replace(KILOCALORIES, " kcal").asUiText(),
            )
        },
        grams(NutritionFact.Carbohydrates, StringKey.NutritionCarbohydrates, carbohydrateContent),
        milligrams(NutritionFact.Cholesterol, StringKey.NutritionCholesterol, cholesterolContent),
        grams(NutritionFact.Fat, StringKey.NutritionFat, fatContent),
        grams(NutritionFact.Fiber, StringKey.NutritionFiber, fiberContent),
        grams(NutritionFact.Protein, StringKey.NutritionProtein, proteinContent),
        grams(NutritionFact.SaturatedFat, StringKey.NutritionSaturatedFat, saturatedFatContent),
        milligrams(NutritionFact.Sodium, StringKey.NutritionSodium, sodiumContent),
        grams(NutritionFact.Sugar, StringKey.NutritionSugar, sugarContent),
        grams(NutritionFact.TransFat, StringKey.NutritionTransFat, transFatContent),
        grams(NutritionFact.UnsaturatedFat, StringKey.NutritionUnsaturatedFat, unsaturatedFatContent),
    )

/** "620 kilocalories", as a server may write it. */
private val KILOCALORIES = Regex("""\s*(kilocalories|calories)\b""", RegexOption.IGNORE_CASE)

private fun grams(fact: NutritionFact, label: StringKey, amount: String?): NutritionEntryUi? =
    entry(fact, label, amount, StringKey.NutritionGrams, StringKey.NutritionGramsShort)

private fun milligrams(fact: NutritionFact, label: StringKey, amount: String?): NutritionEntryUi? =
    entry(fact, label, amount, StringKey.NutritionMilligrams, StringKey.NutritionMilligramsShort)

private fun entry(fact: NutritionFact, label: StringKey, amount: String?, unit: StringKey, short: StringKey) =
    amount?.let { NutritionEntryUi(fact, uiText(label), uiText(unit, it), uiText(short, it)) }
