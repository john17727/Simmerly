package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.profile.domain.AiPrompt
import dev.juanrincon.opensimmer.profile.domain.AiPrompts
import dev.juanrincon.opensimmer.profile.domain.GLOBAL_PROMPT
import dev.juanrincon.opensimmer.profile.domain.PromptMode

/** The group's AI prompts, for people who can manage the group. */
data class AiPromptsState(
    val prompts: AiPrompts? = null,
    val loading: Boolean = false,
    /** The last fetch failed; with nothing fetched yet, the list can't show. */
    val failed: Boolean = false,
    val groupName: String = "",
) {
    val recipePrompts: List<AiPrompt> get() = prompts?.prompts.orEmpty().filterNot { it.isSystem }
    val systemPrompts: List<AiPrompt> get() = prompts?.prompts.orEmpty().filter { it.isSystem }
}

sealed interface AiPromptsIntent {
    data object Opened : AiPromptsIntent
    data object RetryClicked : AiPromptsIntent
}

/** One prompt, or the instructions for every recipe prompt when [name] is [GLOBAL_PROMPT]. */
data class AiPromptEditState(
    val name: String = "",
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val isSystem: Boolean = false,
    val defaultContent: String = "",
    /** Mealie's prompt changed after the group replaced it. */
    val defaultChanged: Boolean = false,
    /** As Mealie has it. */
    val savedMode: PromptMode? = null,
    val savedText: String = "",
    /** Null is Default: Mealie's prompt as is. */
    val mode: PromptMode? = null,
    val text: String = "",
    val defaultOpen: Boolean = false,
    val saving: Boolean = false,
    val notice: PromptNotice? = null,
) {
    val isGlobal: Boolean get() = name == GLOBAL_PROMPT

    /** The text box: always for the global instructions, otherwise once Add to it or Replace is picked. */
    val showText: Boolean get() = isGlobal || mode != null

    val showChangedBanner: Boolean get() = defaultChanged && mode == PromptMode.Override

    val isDirty: Boolean
        get() = if (isGlobal) {
            text.trim() != savedText.trim()
        } else {
            mode != savedMode || (showText && text.trim() != savedText.trim())
        }

    /** Mealie refuses blank text, so Add to it and Replace need some; blank global instructions clear them. */
    val canSave: Boolean get() = !loading && !loadFailed && !saving && isDirty && (isGlobal || mode == null || text.isNotBlank())
}

enum class PromptNotice { Saved, Reset, SaveFailed }

sealed interface AiPromptEditIntent {
    data class Opened(val name: String) : AiPromptEditIntent
    data object RetryClicked : AiPromptEditIntent
    data class ModePicked(val mode: PromptMode?) : AiPromptEditIntent
    data class TextChanged(val text: String) : AiPromptEditIntent
    data object DefaultToggled : AiPromptEditIntent
    data object SaveClicked : AiPromptEditIntent

    /** Global instructions only: clears and saves at once. */
    data object ClearClicked : AiPromptEditIntent
    data object NoticeShown : AiPromptEditIntent
}
