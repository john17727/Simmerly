package dev.juanrincon.opensimmer.recipes.edit

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.edit.domain.CheckLine
import dev.juanrincon.opensimmer.recipes.edit.domain.CheckSource
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditStep
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.FoodAlias
import dev.juanrincon.opensimmer.recipes.edit.domain.FoodBook
import dev.juanrincon.opensimmer.recipes.edit.domain.IngredientReader
import dev.juanrincon.opensimmer.recipes.edit.domain.KnownFood
import dev.juanrincon.opensimmer.recipes.edit.domain.ReadLine
import dev.juanrincon.opensimmer.recipes.edit.domain.choices
import dev.juanrincon.opensimmer.recipes.edit.domain.cleaned
import dev.juanrincon.opensimmer.recipes.edit.domain.suggestionFor
import dev.juanrincon.opensimmer.recipes.edit.domain.toLine
import dev.juanrincon.opensimmer.recipes.edit.domain.withFood
import dev.juanrincon.opensimmer.recipes.edit.presentation.after
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.opensimmer.recipes.edit.presentation.withChecked
import kotlin.test.Test

class IngredientCheckTest {

    private val butter = EditFood("butter", "Butter")
    private val chicken = EditFood("chicken", "Chicken breast", "Chicken breasts")
    private val parsley = EditFood("parsley", "Parsley")
    private val cilantro = EditFood("cilantro", "Cilantro")
    private val foods = listOf(butter, chicken, parsley, cilantro, EditFood("rice", "White rice"), EditFood("stock", "Chicken stock"))
        .map { KnownFood(it) }

    private fun read(
        confidence: Double? = 0.95, unit: EditUnit? = null, food: EditFood? = butter, substitutions: List<EditSubstitution> = emptyList(),
    ) = CheckSource("k", "text").toLine(ReadLine(confidence, "1", unit, food, "", substitutions))

    private fun flagged(key: String, food: EditFood? = butter) = CheckLine(key, "line $key", 0.5, flagged = true, quantity = "1", food = food)

    private fun check(vararg lines: CheckLine, mode: ParseMode = ParseMode.Match) =
        CheckState(mode, emptyList(), IngredientReader.Standard, CheckPhase.Ready, lines.toList(), book = FoodBook(foods, emptyList()))

    @Test
    fun aLineNeedsALookByMealiesRulesOrWithoutAFood() {
        assertThat(read(0.85).needsCheck).isFalse()
        assertThat(read(0.84).needsCheck).isTrue()
        assertThat(read(null).needsCheck).isTrue()
        assertThat(read(food = EditFood(null, "White wine")).needsCheck).isTrue()
        assertThat(read(unit = EditUnit(null, "splash")).needsCheck).isTrue()
        assertThat(read(food = null).needsCheck).isTrue()
        // A substitution that's only a note is fine.
        assertThat(read(substitutions = listOf(EditSubstitution(note = "any soft herb"))).needsCheck).isFalse()
    }

    @Test
    fun nextGoesOnRoundToTheStartAndEndsAtTheList() {
        val start = check(flagged("a"), CheckLine("sure", "sure"), flagged("b")).after(CheckIntent.Open("b"))

        val second = start.after(CheckIntent.Next)
        assertThat(second.index).isEqualTo(0)
        assertThat(second.hasNext).isFalse()
        assertThat(second.after(CheckIntent.Next).index).isNull()
        // Editing one that was fine goes straight back to the list.
        assertThat(start.after(CheckIntent.Open("sure")).after(CheckIntent.Next).index).isNull()
    }

    @Test
    fun nextLeavesALineOpenWhileItsNewFoodIsUndecided() {
        val state = check(flagged("a", food = null).copy(missingFood = "white wine"), flagged("b")).after(CheckIntent.Open("a"))

        assertThat(state.after(CheckIntent.Next).lines[0].needsCheck).isTrue()
        val created = state.after(CheckIntent.FoodCreated())
        assertThat(created.lines[0].food).isEqualTo(EditFood(null, "White wine"))
        assertThat(created.after(CheckIntent.Next).lines[0].needsCheck).isFalse()
        // The new food can be picked for other lines too.
        assertThat(created.book!!.foods.last().food.name).isEqualTo("White wine")
    }

    @Test
    fun noUnitSettlesAnUnknownOne() {
        val state = check(flagged("a").copy(missingUnit = "splash")).after(CheckIntent.Open("a"))
        assertThat(state.current!!.isUnsettled).isTrue()
        assertThat(state.after(CheckIntent.UnitPicked(null)).current!!.isUnsettled).isFalse()
    }

    @Test
    fun onlyAFoodTheNameSpellsOutIsSuggested() {
        assertThat(foods.suggestionFor("boneless skinless chicken breasts")?.food).isEqualTo(chicken)
        assertThat(foods.suggestionFor("white wine")).isNull()
        assertThat(foods.choices("", "chicken breasts").closest.map { it.food.name }).containsExactly("Chicken breast", "Chicken stock")
        assertThat(foods.choices("ars", "chicken", except = listOf(parsley)).others).isEmpty()
    }

    @Test
    fun theSuggestionOffersItsOtherNameAndTheWordsItLeavesOut() {
        val state = check(flagged("a", food = null).copy(missingFood = "boneless skinless chicken breasts", note = "sliced"))
            .after(CheckIntent.Open("a")).after(CheckIntent.SuggestionUsed)
        assertThat(state.current!!.standsInFor).isEqualTo("boneless skinless chicken breasts")
        assertThat(state.current!!.leftover).isEqualTo("boneless skinless")

        val done = state.after(CheckIntent.LeftoverAdded).after(CheckIntent.RememberToggled)
        assertThat(done.current!!.note).isEqualTo("boneless skinless, sliced")
        assertThat(done.current!!.leftover).isNull()

        val recipe = EditableRecipe(ingredients = listOf(EditIngredient.Item("a", raw = "line a")))
        // Still to be confirmed: neither the food nor the name is used.
        assertThat(recipe.withChecked(done)).isEqualTo(recipe)
        assertThat(recipe.withChecked(done.after(CheckIntent.Next)).foodAliases)
            .containsExactly(FoodAlias("chicken", "boneless skinless chicken breasts"))
    }

    @Test
    fun aSubstituteLeavesOutFoodsInUseAndANoteThatSaysTheSame() {
        val line = flagged("a", cilantro).copy(substitutions = listOf(EditSubstitution(parsley), EditSubstitution(note = "butters")))
        val state = check(line).after(CheckIntent.Open("a")).after(CheckIntent.PickerOpened(CheckPicker.Substitute(1)))

        val offered = state.foodChoices(emptyList())
        assertThat(offered.closest.map { it.food }).containsExactly(butter)
        assertThat(offered.others.any { it.food == parsley || it.food == cilantro }).isFalse()
        assertThat(state.creatableName).isNull()
        assertThat(state.after(CheckIntent.FoodPicked(butter)).current!!.substitutions[1]).isEqualTo(EditSubstitution(butter, ""))
        assertThat(listOf(EditSubstitution(note = "fresh")).withFood(0, parsley).single().note).isEqualTo("fresh")
    }

    @Test
    fun emptyRowsRepeatsAndTheIngredientItselfAreDropped() {
        val list = listOf(EditSubstitution(parsley), EditSubstitution(), EditSubstitution(parsley), EditSubstitution(cilantro), EditSubstitution(note = " dill "))
        assertThat(list.cleaned(own = cilantro)).containsExactly(EditSubstitution(parsley), EditSubstitution(note = "dill"))
    }

    @Test
    fun applyingKeepsTextForWhatWasSkippedAndDropsStepLinksOfWhatWasRemoved() {
        val rows = listOf("a", "b", "c", "d").map { EditIngredient.Item(it, raw = "line $it") }
        val recipe = EditableRecipe(ingredients = rows, steps = listOf(EditStep("s", linkedKeys = listOf("a", "b"))))
        val state = check(
            flagged("a").copy(done = true, substitutions = listOf(EditSubstitution(parsley))),
            flagged("b").copy(removed = true), flagged("c"), flagged("d").copy(asText = true),
        )

        val result = recipe.withChecked(state)

        assertThat(result.items.map { it.key }).containsExactly("a", "c", "d")
        assertThat(result.items[0].food).isEqualTo(butter)
        assertThat(result.items[0].substitutionText).isEqualTo(uiText(StringKey.SubstitutionOption, "parsley"))
        assertThat(result.items.drop(1)).isEqualTo(rows.drop(2))
        assertThat(result.steps.single().linkedKeys).containsExactly("a")
    }

    @Test
    fun keepAsTextAndRemoveCanBeTakenBack() {
        val open = check(flagged("a")).after(CheckIntent.Open("a"))
        for (choice in listOf(CheckIntent.KeepAsText, CheckIntent.Remove)) {
            val back = open.after(choice).after(CheckIntent.Open("a")).after(CheckIntent.Restore)
            assertThat(back.lines).isEqualTo(open.lines)
        }
    }
}
