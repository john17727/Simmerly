package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.AiPrompts
import dev.juanrincon.simmerly.profile.domain.GroupRepository
import dev.juanrincon.simmerly.profile.domain.PROMPT_MAX_LENGTH
import dev.juanrincon.simmerly.profile.domain.PromptMode
import dev.juanrincon.simmerly.profile.presentation.orbit.AiPromptEditIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.AiPromptEditState
import dev.juanrincon.simmerly.profile.presentation.orbit.AiPromptsIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.AiPromptsState
import dev.juanrincon.simmerly.profile.presentation.orbit.PromptNotice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** The list of the group's AI prompts. */
class AiPromptsViewModel(
    private val group: GroupRepository,
) : OrbitContainerHost<AiPromptsState, AiPromptsState, Nothing>, ViewModel() {

    override val container: OrbitContainer<AiPromptsState, AiPromptsState, Nothing> =
        orbitContainer(initialState = AiPromptsState()) { observe() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<AiPromptsState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: AiPromptsIntent) {
        when (event) {
            AiPromptsIntent.Opened, AiPromptsIntent.RetryClicked -> refresh()
        }
    }

    private fun observe() = intent {
        combine(group.observePrompts(), group.observe()) { prompts, details -> prompts to details?.name.orEmpty() }
            .collect { [prompts, name] -> reduce { state.copy(prompts = prompts, groupName = name) } }
    }

    private fun refresh() = intent {
        reduce { state.copy(loading = true, failed = false) }
        val failed = group.refreshPrompts().isLeft()
        reduce { state.copy(loading = false, failed = failed) }
    }
}

private typealias EditSyntax = Syntax<AiPromptEditState, Nothing>

/** One prompt, or the instructions for every recipe prompt. Saves only on Save; closing discards. */
class AiPromptEditViewModel(
    private val group: GroupRepository,
) : OrbitContainerHost<AiPromptEditState, AiPromptEditState, Nothing>, ViewModel() {

    override val container: OrbitContainer<AiPromptEditState, AiPromptEditState, Nothing> =
        orbitContainer(initialState = AiPromptEditState())

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<AiPromptEditState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: AiPromptEditIntent) {
        when (event) {
            is AiPromptEditIntent.Opened -> intent {
                // Each opening starts from what Mealie has; unsaved text from before is dropped.
                reduce { AiPromptEditState(name = event.name) }
                val cached = group.observePrompts().first()
                if (cached != null) fill(cached, reopen = true) else load()
            }
            AiPromptEditIntent.RetryClicked -> intent {
                reduce { state.copy(loading = true, loadFailed = false) }
                load()
            }
            is AiPromptEditIntent.ModePicked -> intent {
                if (state.isGlobal || state.saving) return@intent
                reduce {
                    state.copy(
                        mode = event.mode,
                        // Going back to what's saved shows the saved text again.
                        text = if (event.mode == state.savedMode) state.savedText else state.text,
                    )
                }
            }
            is AiPromptEditIntent.TextChanged -> intent {
                if (!state.saving) reduce { state.copy(text = event.text.take(PROMPT_MAX_LENGTH)) }
            }
            AiPromptEditIntent.DefaultToggled -> intent { reduce { state.copy(defaultOpen = !state.defaultOpen) } }
            AiPromptEditIntent.SaveClicked -> intent { save() }
            AiPromptEditIntent.ClearClicked -> intent {
                if (!state.isGlobal || state.saving || state.loading) return@intent
                reduce { state.copy(text = "") }
                save()
            }
            AiPromptEditIntent.NoticeShown -> intent { reduce { state.copy(notice = null) } }
        }
    }

    private suspend fun EditSyntax.load() {
        group.refreshPrompts()
            .onLeft { reduce { state.copy(loading = false, loadFailed = true) } }
            .onRight { fill(it, reopen = true) }
    }

    private suspend fun EditSyntax.save() {
        if (!state.canSave) return
        val name = state.name
        val content = state.text.trim()
        val reset = if (state.isGlobal) content.isEmpty() else state.mode == null
        reduce { state.copy(saving = true) }
        val mode = state.mode ?: PromptMode.Append
        (if (reset) group.resetPrompt(name) else group.savePrompt(name, mode, content))
            .onLeft { reduce { state.copy(saving = false, notice = PromptNotice.SaveFailed) } }
            .onRight { prompts ->
                fill(prompts, reopen = false)
                reduce { state.copy(saving = false, notice = if (reset) PromptNotice.Reset else PromptNotice.Saved) }
            }
    }

    /** Takes what Mealie has for this prompt; [reopen] also resets the editing fields. */
    private suspend fun EditSyntax.fill(prompts: AiPrompts, reopen: Boolean) {
        reduce {
            if (state.isGlobal) {
                val saved = prompts.globalInstructions.orEmpty()
                state.copy(
                    loading = false,
                    loadFailed = false,
                    savedMode = PromptMode.Append.takeIf { saved.isNotEmpty() },
                    savedText = saved,
                    mode = PromptMode.Append,
                    text = if (reopen) saved else state.text.trim(),
                )
            } else {
                val prompt = prompts.prompts.firstOrNull { it.name == state.name }
                    ?: return@reduce state.copy(loading = false, loadFailed = true)
                val saved = prompt.content.orEmpty()
                state.copy(
                    loading = false,
                    loadFailed = false,
                    isSystem = prompt.isSystem,
                    defaultContent = prompt.defaultContent,
                    defaultChanged = prompt.defaultChanged,
                    savedMode = prompt.mode,
                    savedText = saved,
                    mode = if (reopen) prompt.mode else state.mode,
                    text = if (reopen) saved else state.text.trim(),
                    defaultOpen = if (reopen) {
                        prompt.isSystem || (prompt.defaultChanged && prompt.mode == PromptMode.Override)
                    } else {
                        state.defaultOpen
                    },
                )
            }
        }
    }
}
