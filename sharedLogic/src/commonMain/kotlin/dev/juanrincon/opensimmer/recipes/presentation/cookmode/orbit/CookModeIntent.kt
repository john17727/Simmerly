package dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit

import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.StepTimerUi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

sealed interface CookModeIntent {
    data class ToggleIngredient(val referenceId: String) : CookModeIntent
    data object AddServing : CookModeIntent
    data object RemoveServing : CookModeIntent
    data object SkipMiseEnPlace : CookModeIntent
    data object BeginSteps : CookModeIntent

    data object NextStep : CookModeIntent
    data object PreviousStep : CookModeIntent
    data class JumpToStep(val index: Int) : CookModeIntent

    /** Starts one of the times a step names, for the length picked on it. */
    data class StartStepTimer(val timer: StepTimerUi) : CookModeIntent

    /** Picks a length out of a time range on the current step, without starting it yet. [slot] is
     * [StepTimerUi.slot]. */
    data class SelectRangeOption(val slot: Int, val duration: Duration) : CookModeIntent
    data object ShowNewTimerSheet : CookModeIntent
    data class UpdateTimerDraft(val draft: NewTimerDraft) : CookModeIntent
    data object ConfirmNewTimer : CookModeIntent
    data object DismissNewTimerSheet : CookModeIntent
    data class PauseTimer(val id: String) : CookModeIntent
    data class ResumeTimer(val id: String) : CookModeIntent

    /** One more minute. A finished timer goes back on for that minute. */
    data class AddMinute(val id: String) : CookModeIntent

    /** Clears a finished timer right away; any other can still be brought back for a few seconds. */
    data class RemoveTimer(val id: String) : CookModeIntent
    data class UndoRemoveTimer(val id: String) : CookModeIntent
    data object ShowTimerList : CookModeIntent
    data object DismissTimerList : CookModeIntent

    data class SetRating(val rating: Int) : CookModeIntent
    data class UpdateNote(val text: String) : CookModeIntent

    /** The Done button: records last-made and a "Cooked" timeline event (the note as its
     * message, if any) unconditionally, and the rating only if one was actually tapped. */
    data object FinishCooking : CookModeIntent

    data object Exit : CookModeIntent
}

/** [CookModeIntent.SelectRangeOption] takes a `Duration`, which bridges to Swift as an opaque raw
 * Long (Kotlin's internal encoding, not a millisecond count) that Swift can't construct
 * arithmetic on. iOS selects by milliseconds instead — exact, since suggested options
 * ([StepTimerUi.optionsMillis]) are always whole seconds or minutes. */
@Suppress("unused") // Used from Swift
fun selectRangeOptionMillis(slot: Int, millis: Long): CookModeIntent =
    CookModeIntent.SelectRangeOption(slot, millis.milliseconds)
