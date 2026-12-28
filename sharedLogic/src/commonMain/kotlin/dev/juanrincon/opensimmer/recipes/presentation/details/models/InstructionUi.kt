package dev.juanrincon.opensimmer.recipes.presentation.details.models

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.domain.markdownToPlainText

data class InstructionUi(
    val id: String,
    val title: String?,
    val summary: UiText,
    val text: String,
    val images: List<String> = emptyList(),
    /**
     * Whether the recipe actually named this step. When it didn't, [summary] holds the generated
     * "Step N" fallback, which Cook Mode wants as a heading but the recipe detail screen must not
     * show — it already draws the number in the step's badge.
     */
    val hasOwnSummary: Boolean = false,
    /**
     * Ids of the ingredients this step uses. They are resolved against the recipe's ingredient list
     * at render time so the quantities stay in sync when the servings are scaled.
     */
    val ingredientIds: List<String> = emptyList(),
    /** The timer set on this step in the editor. Null when there is none. */
    val timerSeconds: Int? = null,
) {
    /** [text] without its markdown, for short previews of the step. */
    val plainText: String get() = text.markdownToPlainText()

    /** What the recipe calls this step; null when it didn't name it. */
    val ownSummary: String? get() = (summary as? UiText.Dynamic)?.text?.takeIf { hasOwnSummary }
}
