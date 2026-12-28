package dev.juanrincon.opensimmer.recipes.edit

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.opensimmer.recipes.edit.data.formatSeconds
import dev.juanrincon.opensimmer.recipes.edit.data.mergeRecipeJson
import dev.juanrincon.opensimmer.recipes.edit.data.toEditable
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditOrganizer
import dev.juanrincon.opensimmer.recipes.edit.domain.EditStep
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import dev.juanrincon.opensimmer.recipes.edit.domain.EditableRecipe
import dev.juanrincon.opensimmer.recipes.edit.domain.Nutrient
import kotlin.test.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class RecipeJsonMergeTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val server: JsonObject = json.parseToJsonElement(EDIT_SERVER_RECIPE).jsonObject
    private val original: EditableRecipe = json.decodeFromJsonElement(RecipeDetailDto.serializer(), server).toEditable()

    private fun merge(change: EditableRecipe.() -> EditableRecipe) = mergeRecipeJson(server, original, original.change())

    @Test
    fun theServerCopyBecomesTheEditorsStartingPoint() {
        assertThat(original.name).isEqualTo("Sheet Pan Chicken")
        assertThat(original.prepTime).isEqualTo("10 minutes")
        assertThat(original.servings).isEqualTo(4)
        // The title on the first ingredient becomes a section row before it.
        assertThat(original.ingredients[0]).isEqualTo(EditIngredient.Section("s-ref-1", "Chicken"))
        val pepper = original.ingredients[1] as EditIngredient.Item
        assertThat(pepper.quantity).isEqualTo("¾")
        assertThat(pepper.food?.name).isEqualTo("Black pepper")
        // A line with no food, unit or amount is plain text.
        val rice = original.ingredients[2] as EditIngredient.Item
        assertThat(rice.isPlainText).isTrue()
        assertThat(rice.raw).isEqualTo("3 cups cooked rice")
        assertThat(original.steps[0].timerMinutes).isEqualTo(30)
        assertThat(original.steps[0].linkedKeys).isEqualTo(listOf("ref-1"))
        assertThat(original.nutrition[Nutrient.Calories]).isEqualTo("412")
    }

    @Test
    fun timesKeptOnlyAsSecondsStillShowInTheEditor() {
        val secondsOnly = JsonObject(server + mapOf(
            "prepTime" to JsonNull, "performTime" to JsonPrimitive(""), "totalTime" to JsonNull,
            "prepTimeSeconds" to JsonPrimitive(900), "performTimeSeconds" to JsonPrimitive(1500),
            "totalTimeSeconds" to JsonPrimitive(4200),
        ))
        val editable = json.decodeFromJsonElement(RecipeDetailDto.serializer(), secondsOnly).toEditable()

        assertThat(editable.prepTime).isEqualTo("15 min")
        assertThat(editable.cookTime).isEqualTo("25 min")
        assertThat(editable.totalTime).isEqualTo("1 hr 10 min")
        // Shown but untouched, they aren't written back.
        assertThat(mergeRecipeJson(secondsOnly, editable, editable)).isEqualTo(secondsOnly)
    }

    @Test
    fun nothingChangedSendsTheServerCopyBack() {
        assertThat(mergeRecipeJson(server, original, original)).isEqualTo(server)
    }

    @Test
    fun onlyChangedFieldsAreWrittenAndUnknownFieldsSurvive() {
        val body = merge { copy(name = "  Better Chicken ") }

        assertThat(body["name"]).isEqualTo(JsonPrimitive("Better Chicken"))
        assertThat(body["extras"]).isEqualTo(server["extras"])
        assertThat(body["settings"]).isEqualTo(server["settings"])
        assertThat(body["recipeIngredient"]).isEqualTo(server["recipeIngredient"])
        assertThat(body["prepTime"]).isEqualTo(JsonPrimitive("10 minutes"))
    }

    @Test
    fun editedIngredientsKeepTheirSubstitutionsAndOtherUnknownFields() {
        val body = merge {
            copy(ingredients = ingredients.map {
                if (it is EditIngredient.Item && it.key == "ref-1") it.copy(quantity = "1", note = "coarse") else it
            })
        }
        val pepper = body["recipeIngredient"]!!.jsonArray[0].jsonObject

        assertThat(pepper["quantity"]).isEqualTo(JsonPrimitive(1.0))
        assertThat(pepper["note"]).isEqualTo(JsonPrimitive("coarse"))
        assertThat(pepper["substitutions"]).isEqualTo(server.ingredient(0)["substitutions"])
        assertThat(pepper["food"]).isEqualTo(server.ingredient(0)["food"])
        assertThat(pepper["title"]).isEqualTo(JsonPrimitive("Chicken"))
        // Mealie writes the display line again itself.
        assertThat(pepper.containsKey("display")).isFalse()
    }

    @Test
    fun changedSubstitutionsAreSentAndUnknownOnesLeftAlone() {
        val white = original.items[0].substitutions!!.single()
        assertThat(white.food).isEqualTo(EditFood("food-2", "White pepper"))
        fun with(list: List<EditSubstitution>?) = original.copy(ingredients = original.ingredients.map {
            if (it is EditIngredient.Item && it.key == "ref-1") it.copy(quantity = "1", substitutions = list) else it
        })
        fun sent(draft: EditableRecipe, from: EditableRecipe = original) = mergeRecipeJson(server, from, draft).ingredient(0)["substitutions"]!!.jsonArray

        val added = sent(with(listOf(white, EditSubstitution(note = "paprika"))))
        assertThat(added[0]).isEqualTo(server.ingredient(0)["substitutions"]!!.jsonArray[0])
        assertThat(added[1]).isEqualTo(JsonObject(mapOf("substituteFoodId" to JsonNull, "note" to JsonPrimitive("paprika"))))
        assertThat(sent(with(emptyList())).size).isEqualTo(0)
        // A draft from before the app read them knows of none.
        assertThat(sent(with(null), from = with(null).copy(name = "Old"))).isEqualTo(server.ingredient(0)["substitutions"])
        assertThat(sent(with(null))).isEqualTo(server.ingredient(0)["substitutions"])
    }

    @Test
    fun aDraftStoredByAnOlderVersionStillOpens() {
        val stored = """{"name":"Soup","ingredients":[{"type":"item","key":"a","raw":"salt"}]}"""
        val draft = json.decodeFromString(EditableRecipe.serializer(), stored)
        assertThat(draft.items.single().substitutions).isEqualTo(null)
        assertThat(draft.foodAliases).isEqualTo(emptyList())
    }

    @Test
    fun aLinkedRecipeIsNotPlainTextAndGoesBackAsItWas() {
        val linked = json.parseToJsonElement(
            """{"quantity": 0.0, "unit": null, "food": null, "note": "", "display": "", "title": null, "originalText": null,
                "referenceId": "ref-3", "substitutions": [], "referencedRecipe": {"id": "recipe-2", "name": "Pizza Dough"}}"""
        ).jsonObject
        val withLink = JsonObject(server + ("recipeIngredient" to JsonArray(server["recipeIngredient"]!!.jsonArray + linked)))
        val editable = json.decodeFromJsonElement(RecipeDetailDto.serializer(), withLink).toEditable()
        val row = editable.items.last()

        assertThat(row.isPlainText).isFalse()
        assertThat(row.label).isEqualTo("Pizza Dough")
        // Another ingredient changed, so the whole list is written again.
        val edited = editable.copy(ingredients = editable.ingredients.map {
            if (it is EditIngredient.Item && it.key == "ref-1") it.copy(quantity = "1") else it
        })
        assertThat(mergeRecipeJson(withLink, editable, edited).ingredient(2)).isEqualTo(JsonObject(linked - "display"))
    }

    @Test
    fun sectionsFoldBackOntoTheirFirstIngredient() {
        val body = merge {
            // Move the section below pepper, so it now heads the rice.
            copy(ingredients = listOf(ingredients[1], ingredients[0], ingredients[2]))
        }
        val list = body["recipeIngredient"]!!.jsonArray
        assertThat(list[0].jsonObject["title"]).isEqualTo(JsonNull)
        assertThat(list[1].jsonObject["title"]).isEqualTo(JsonPrimitive("Chicken"))
    }

    @Test
    fun plainTextIsStoredAsTheNoteAlone() {
        val body = merge {
            copy(ingredients = ingredients + EditIngredient.Item(key = "new-ref", raw = "salt to taste"))
        }
        val salt = body["recipeIngredient"]!!.jsonArray.last().jsonObject
        assertThat(salt["note"]).isEqualTo(JsonPrimitive("salt to taste"))
        assertThat(salt["food"]).isEqualTo(JsonNull)
        assertThat(salt["unit"]).isEqualTo(JsonNull)
        assertThat(salt["referenceId"]).isEqualTo(JsonPrimitive("new-ref"))
    }

    @Test
    fun aNewFoodGoesAsIdAndName() {
        val body = merge {
            copy(ingredients = ingredients.map {
                if (it is EditIngredient.Item && it.key == "ref-2") it.copy(raw = "", quantity = "3", food = EditFood("food-rice", "Rice")) else it
            })
        }
        val rice = body["recipeIngredient"]!!.jsonArray[1].jsonObject
        assertThat(rice["food"]!!.jsonObject["id"]).isEqualTo(JsonPrimitive("food-rice"))
        assertThat(rice["quantity"]).isEqualTo(JsonPrimitive(3.0))
    }

    @Test
    fun stepsMergeByIdAndKeepNoteReferences() {
        val body = merge {
            copy(steps = steps.map { it.copy(text = "Bake until done.", timerMinutes = 0) } + EditStep(key = "new", text = "Rest."))
        }
        val steps = body["recipeInstructions"]!!.jsonArray
        val first = steps[0].jsonObject
        assertThat(first["text"]).isEqualTo(JsonPrimitive("Bake until done."))
        assertThat(first["noteReferences"]).isEqualTo(server.step(0)["noteReferences"])
        assertThat(first["durationSeconds"]).isEqualTo(JsonNull)
        val added = steps[1].jsonObject
        assertThat(added.containsKey("id")).isFalse()
        assertThat(added["text"]).isEqualTo(JsonPrimitive("Rest."))
    }

    @Test
    fun aStepTitleIsSentAsItsSummary() {
        val body = merge {
            copy(steps = steps.map { it.copy(summary = " Roast ") } + EditStep(key = "new", summary = "Rest"))
        }
        assertThat(body.step(0)["summary"]).isEqualTo(JsonPrimitive("Roast"))
        assertThat(body.step(0)["title"]).isEqualTo(JsonPrimitive(""))
        assertThat(body.step(1)["summary"]).isEqualTo(JsonPrimitive("Rest"))
    }

    @Test
    fun aStepTitleCanBeCleared() {
        val titled = original.copy(steps = original.steps.map { it.copy(summary = "Roast") })
        val cleared = titled.copy(steps = titled.steps.map { it.copy(summary = "") })
        assertThat(mergeRecipeJson(serverWithStepTitle("Roast"), titled, cleared).step(0)["summary"])
            .isEqualTo(JsonPrimitive(""))
    }

    /** Drafts stored before the editor had step titles read back with none. */
    @Test
    fun aDraftWithoutStepTitlesKeepsTheServers() {
        val draft = original.copy(steps = original.steps.map { it.copy(text = "Bake until done.") })
        val step = mergeRecipeJson(serverWithStepTitle("Roast"), original, draft).step(0)
        assertThat(step["text"]).isEqualTo(JsonPrimitive("Bake until done."))
        assertThat(step["summary"]).isEqualTo(JsonPrimitive("Roast"))
    }

    @Test
    fun aStepTimerIsSentInSeconds() {
        val body = merge { copy(steps = steps.map { it.copy(timerMinutes = 45) }) }
        assertThat(body.step(0)["durationSeconds"]).isEqualTo(JsonPrimitive(2700))
    }

    @Test
    fun timesFillTheirSecondsAndAnEmptyTotalIsPrepPlusCook() {
        val body = merge { copy(prepTime = "15 min", cookTime = "1 hr 10 min", totalTime = "") }
        assertThat(body["prepTimeSeconds"]).isEqualTo(JsonPrimitive(900))
        assertThat(body["performTime"]).isEqualTo(JsonPrimitive("1 hr 10 min"))
        assertThat(body["totalTime"]).isEqualTo(JsonPrimitive("1 hr 25 min"))
        assertThat(body["totalTimeSeconds"]).isEqualTo(JsonPrimitive(5100))
    }

    @Test
    fun organizersThatStayKeepTheServerObject() {
        val body = merge { copy(tags = tags + EditOrganizer("tag-2", "Weeknight")) }
        val tags = body["tags"]!!.jsonArray
        assertThat(tags[0]).isEqualTo(server["tags"]!!.jsonArray[0])
        assertThat(tags[1].jsonObject["id"]).isEqualTo(JsonPrimitive("tag-2"))
    }

    @Test
    fun nutritionAndNotesMergeInPlace() {
        val body = merge {
            copy(nutrition = nutrition - Nutrient.Calories + (Nutrient.Protein to "36"), notes = notes.map { it.copy(text = "Keeps 3 days.") })
        }
        val nutrition = body["nutrition"]!!.jsonObject
        assertThat(nutrition["calories"]).isEqualTo(JsonNull)
        assertThat(nutrition["proteinContent"]).isEqualTo(JsonPrimitive("36"))
        val note = body["notes"]!!.jsonArray[0].jsonObject
        assertThat(note["text"]).isEqualTo(JsonPrimitive("Keeps 3 days."))
        assertThat(note["referenceId"]).isEqualTo(JsonPrimitive("note-ref"))
    }

    @Test
    fun durationsAreWrittenTheWayTheDesignDoes() {
        assertThat(formatSeconds(2400)).isEqualTo("40 min")
        assertThat(formatSeconds(4200)).isEqualTo("1 hr 10 min")
        assertThat(formatSeconds(7200)).isEqualTo("2 hr")
    }

    private fun JsonObject.ingredient(i: Int) = this["recipeIngredient"]!!.jsonArray[i].jsonObject
    private fun serverWithStepTitle(summary: String) = JsonObject(
        server + ("recipeInstructions" to JsonArray(listOf(JsonObject(server.step(0) + ("summary" to JsonPrimitive(summary))))))
    )

    private fun JsonObject.step(i: Int) = this["recipeInstructions"]!!.jsonArray[i].jsonObject
}
