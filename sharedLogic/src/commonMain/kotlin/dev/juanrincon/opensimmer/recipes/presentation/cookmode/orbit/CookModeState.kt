package dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit

import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.suggestedTimerOptions
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.StepTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.TimerPreset
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.inDisplayOrder
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toCookSteps
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

enum class CookPhase { MISE_EN_PLACE, STEPS, DONE }

data class NewTimerDraft(
    val hours: Int = 0,
    val minutes: Int = 5,
    val seconds: Int = 0,
    val label: String = ""
) {
    val total: Duration get() = hours.hours + minutes.minutes + seconds.seconds

    /**
     * This draft with a preset's length and [name] (blank for a quick pick). A name the cook typed
     * survives a quick pick; one that came from another preset ([presetNames]) doesn't.
     */
    fun withPreset(preset: TimerPreset, name: String, presetNames: List<String>): NewTimerDraft =
        preset.duration.toComponents { hours, minutes, seconds, _ ->
            NewTimerDraft(
                hours = hours.toInt(),
                minutes = minutes,
                seconds = seconds,
                label = name.ifBlank { label.takeUnless { it in presetNames }.orEmpty() },
            )
        }

    /** Whether tapping the preset with this [name] would change nothing. */
    fun matches(preset: TimerPreset, name: String): Boolean = total == preset.duration && label == name
}

/** The length picked on one of the current step's time ranges. [slot] is [StepTimerUi.slot]. */
data class PickedRangeOption(val slot: Int, val duration: Duration)

data class CookModeState(
    val loading: Boolean = true,
    val recipe: RecipeDetailUi = RecipeDetailUi.emptyRecipe,
    val error: RecipesError? = null,
    val phase: CookPhase = CookPhase.MISE_EN_PLACE,
    val stepIndex: Int = 0,
    val checkedIngredientIds: Set<String> = emptySet(),
    val timers: List<CookTimerUi> = emptyList(),
    val notifiedFinishedTimerIds: Set<String> = emptySet(),
    val nowMillis: Long = 0L,
    val cookingStartedAtMillis: Long? = null,
    val cookingFinishedAtMillis: Long? = null,
    val showTimerList: Boolean = false,
    val newTimerDraft: NewTimerDraft? = null,
    /** What the cook picked on the current step's time ranges, see [currentStepTimers]. Cleared
     * whenever the step changes, since the options belong to that step. */
    val pickedRangeOptions: List<PickedRangeOption> = emptyList(),
    val rating: Int = 0,
    val noteDraft: String = "",
    /** Done was tapped and the cook is being saved; the screen closes once it is. */
    val isSaving: Boolean = false,
) {
    val steps get() = recipe.toCookSteps()

    val currentStep get() = steps.getOrNull(stepIndex)

    /** A timer for each time the current step names, without the ones already started from it. */
    val currentStepTimers: List<StepTimerUi>
        get() {
            val step = currentStep ?: return emptyList()
            return step.detectedDurations.mapIndexedNotNull { slot, time ->
                if (timers.any { it.stepId == step.instruction.id && it.slot == slot }) {
                    return@mapIndexedNotNull null
                }
                val options = time.suggestedTimerOptions()
                val picked = pickedRangeOptions.firstOrNull { it.slot == slot }?.duration
                StepTimerUi(
                    stepId = step.instruction.id,
                    slot = slot,
                    label = step.instruction.summary,
                    time = time,
                    setByHand = slot == 0 && step.hasSetTimer,
                    options = options,
                    selected = picked?.takeIf { it in options } ?: options.first(),
                )
            }
        }

    /** The timers for the cooking bar: the one to show first, then the rest. */
    val barTimers: List<CookTimerUi>
        get() = timers.filterNot { it.isRemoved }.inDisplayOrder(nowMillis)

    val readyIngredientCount get() = recipe.ingredients.count { it.referenceId in checkedIngredientIds }

    /**
     * How long the cook has been at it: from [cookingStartedAtMillis] to [cookingFinishedAtMillis],
     * or to now while still cooking. Zero before the steps phase begins, since the clock starts at
     * [CookModeIntent.BeginSteps].
     *
     * Note this only advances as fast as [nowMillis] is refreshed by the ViewModel's ticker.
     */
    val elapsedCookingMillis: Long
        get() {
            val started = cookingStartedAtMillis ?: return 0L
            return ((cookingFinishedAtMillis ?: nowMillis) - started).coerceAtLeast(0L)
        }

    /** This state with [nowMillis] zeroed out, so Swift can diff two states while ignoring the
     * 4Hz ticker field — see [dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookModeViewModel]'s
     * `runTicker`. Rendering off `==` on the full state would rebuild the whole screen on every
     * tick instead of just the timer countdowns. */
    @Suppress("unused") // Used from Swift
    fun withoutNow(): CookModeState = copy(nowMillis = 0L)
}
