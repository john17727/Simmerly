package dev.juanrincon.opensimmer.profile

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.domain.AiPrompt
import dev.juanrincon.opensimmer.profile.domain.AiPrompts
import dev.juanrincon.opensimmer.profile.domain.AiProvider
import dev.juanrincon.opensimmer.profile.domain.AiProviderDraft
import dev.juanrincon.opensimmer.profile.domain.AiProviderSummary
import dev.juanrincon.opensimmer.profile.domain.AiRole
import dev.juanrincon.opensimmer.profile.domain.AiSettings
import dev.juanrincon.opensimmer.profile.domain.AiTestResult
import dev.juanrincon.opensimmer.profile.domain.GLOBAL_PROMPT
import dev.juanrincon.opensimmer.profile.domain.GroupDetails
import dev.juanrincon.opensimmer.profile.domain.GroupPreferences
import dev.juanrincon.opensimmer.profile.domain.GroupRepository
import dev.juanrincon.opensimmer.profile.domain.PromptMode
import dev.juanrincon.opensimmer.profile.presentation.GroupSettingsViewModel
import dev.juanrincon.opensimmer.profile.presentation.orbit.GroupChange
import dev.juanrincon.opensimmer.profile.presentation.orbit.GroupSettingsIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.GroupSettingsState
import dev.juanrincon.opensimmer.profile.presentation.orbit.KeyValueKind
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProviderField
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProviderTest
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState

private typealias GroupCtx =
    OrbitScopedTestContextInternal<GroupSettingsState, GroupSettingsState, Nothing, GroupSettingsViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class GroupSettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var group: FakeGroupRepository
    private lateinit var profile: FakeProfileRepository
    private lateinit var viewModel: GroupSettingsViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        group = FakeGroupRepository()
        profile = FakeProfileRepository()
        viewModel = GroupSettingsViewModel(group, profile)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun user(manage: Boolean = true, admin: Boolean = false) = User(
        id = "u1", username = "juan", admin = admin, fullName = "Juan", image = "",
        permissions = UserPermissions(canManage = manage),
    )

    private fun test(block: suspend GroupCtx.() -> Unit) = runTest(dispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(GroupSettingsIntent.Opened)
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun GroupCtx.loaded() = awaitStateMatching { it.loaded && it.canManage == group.expectManage }

    private fun send(intent: GroupSettingsIntent) = viewModel.onEvent(intent)

    @Test
    fun membersOnlyViewAndNeverSeeProviders() {
        group.expectManage = false
        profile.emitUser(user(manage = false))
        test {
            val state = loaded()
            assertThat(state.canEdit).isFalse()
            assertThat(state.showProviders).isFalse()
            send(GroupSettingsIntent.PrivateToggled(true))
            send(GroupSettingsIntent.RoleClicked(AiRole.Main))
            send(GroupSettingsIntent.AddProviderClicked)
            assertThat(group.saves).isEqualTo(0)
            assertThat(viewModel.container.stateFlow.value.pickerRole).isNull()
            assertThat(viewModel.container.stateFlow.value.editor).isNull()
            // Details need "Manage group", so they're not even asked for.
            assertThat(group.detailFetches).isEqualTo(0)
        }
    }

    @Test
    fun managersGetEachProvidersModel() {
        profile.emitUser(user())
        test {
            val state = awaitStateMatching { it.providerDetails.size == 2 }
            assertThat(state.showProviders).isTrue()
            assertThat(state.providerDetails["openai"]?.model).isEqualTo("gpt-5")
        }
    }

    @Test
    fun managersGetThePromptsSummary() {
        profile.emitUser(user())
        test {
            val state = awaitStateMatching { it.prompts != null }
            assertThat(state.prompts?.changedCount).isEqualTo(2)
            assertThat(state.prompts?.globalInstructions).isEqualTo("Always use metric units.")
        }
    }

    @Test
    fun aRefusedToggleGoesBackAndCanBeRetried() {
        profile.emitUser(user())
        group.saveError = DataError.NetworkError.ServerError
        test {
            loaded()
            send(GroupSettingsIntent.PrivateToggled(true))
            val failed = awaitStateMatching { it.failedChange != null }
            assertThat(failed.failedChange).isEqualTo(GroupChange.PrivateGroup(true))
            assertThat(failed.preferences.privateGroup).isFalse()

            group.saveError = null
            send(GroupSettingsIntent.RetryClicked)
            val retried = awaitStateMatching { it.preferences.privateGroup }
            assertThat(retried.failedChange).isNull()
        }
    }

    @Test
    fun pickingARoleSavesItAndRemembersTheOldNameOnFailure() {
        profile.emitUser(user())
        test {
            loaded()
            send(GroupSettingsIntent.RoleClicked(AiRole.Videos))
            assertThat(awaitStateMatching { it.pickerRole != null }.pickerRole).isEqualTo(AiRole.Videos)
            send(GroupSettingsIntent.RolePicked("ollama"))
            assertThat(awaitStateMatching { it.ai?.videos == "ollama" }.pickerRole).isNull()

            group.saveError = DataError.NetworkError.ServerError
            send(GroupSettingsIntent.RoleClicked(AiRole.Main))
            send(GroupSettingsIntent.RolePicked(null))
            val failed = awaitStateMatching { it.failedChange != null }
            assertThat(failed.failedChange).isEqualTo(GroupChange.Role(AiRole.Main, null, "OpenAI"))
            assertThat(failed.ai?.main).isEqualTo("openai")
        }
    }

    @Test
    fun withoutAMainProviderOnlyMainCanBePickedAndTidyUpIsLocked() {
        profile.emitUser(user())
        group.ai = AiSettings(providers = FakeGroupRepository.Summaries)
        test {
            val state = loaded()
            assertThat(state.aiEnabled).isFalse()
            assertThat(state.canPick(AiRole.Photos)).isFalse()
            assertThat(state.canPick(AiRole.Main)).isTrue()
            send(GroupSettingsIntent.EnrichToggled(true))
            send(GroupSettingsIntent.RoleClicked(AiRole.Photos))
            assertThat(group.saves).isEqualTo(0)
            assertThat(viewModel.container.stateFlow.value.pickerRole).isNull()
        }
    }

    @Test
    fun aNewProviderNeedsANameModelAndKey() {
        profile.emitUser(user())
        test {
            loaded()
            send(GroupSettingsIntent.AddProviderClicked)
            send(GroupSettingsIntent.SaveClicked)
            val editor = awaitStateMatching { it.editor?.showErrors == true }.editor!!
            assertThat(editor.errors).isEqualTo(setOf(ProviderField.Name, ProviderField.Model, ProviderField.ApiKey))
            assertThat(group.savedDrafts).isEqualTo(emptyList())

            send(GroupSettingsIntent.FieldChanged(ProviderField.Name, "Ollama"))
            send(GroupSettingsIntent.FieldChanged(ProviderField.BaseUrl, "http://ollama:11434/v1"))
            send(GroupSettingsIntent.FieldChanged(ProviderField.ApiKey, "ollama"))
            send(GroupSettingsIntent.FieldChanged(ProviderField.Model, "llama3.2"))
            send(GroupSettingsIntent.SaveClicked)
            awaitStateMatching { it.editor == null }
            assertThat(group.savedDrafts.single().first).isNull()
            assertThat(group.savedDrafts.single().second.model).isEqualTo("llama3.2")
        }
    }

    @Test
    fun editingKeepsTheSavedKeyAndHiddenValuesUntilTheAddressChanges() {
        profile.emitUser(user())
        test {
            awaitStateMatching { it.providerDetails.size == 2 }
            send(GroupSettingsIntent.ProviderClicked("openai"))
            val editor = awaitStateMatching { it.editor?.id == "openai" }.editor!!
            assertThat(editor.headers.single().saved).isTrue()
            assertThat(editor.isValid).isTrue()
            assertThat(editor.toDraft().headers).isEqualTo(mapOf("OpenAI-Organization" to null))

            send(GroupSettingsIntent.FieldChanged(ProviderField.BaseUrl, "https://elsewhere/v1"))
            val moved = awaitStateMatching { it.editor?.baseUrlChanged == true }.editor!!
            assertThat(moved.errors).isEqualTo(setOf(ProviderField.ApiKey))
            assertThat(moved.needsValue(moved.headers.single())).isTrue()

            send(GroupSettingsIntent.FieldChanged(ProviderField.ApiKey, "sk-new"))
            send(GroupSettingsIntent.RowChanged(KeyValueKind.Header, 0, "ignored", "org-2"))
            val ready = awaitStateMatching { it.editor?.isValid == true }.editor!!
            assertThat(ready.toDraft().headers).isEqualTo(mapOf("OpenAI-Organization" to "org-2"))
        }
    }

    @Test
    fun testResultsShowInTheEditor() {
        profile.emitUser(user())
        test {
            awaitStateMatching { it.providerDetails.size == 2 }
            send(GroupSettingsIntent.ProviderClicked("openai"))
            group.testResult = AiTestResult(success = true, message = null, supportsImages = true).right()
            send(GroupSettingsIntent.TestClicked)
            val ok = awaitStateMatching { it.editor?.test is ProviderTest.Connected }.editor!!.test
            assertThat(ok).isEqualTo(ProviderTest.Connected("gpt-5", supportsImages = true))

            group.testResult = AiTestResult(success = false, message = "Connection refused", supportsImages = null).right()
            send(GroupSettingsIntent.TestClicked)
            val failed = awaitStateMatching { it.editor?.test is ProviderTest.Failed }.editor!!.test
            assertThat(failed).isEqualTo(ProviderTest.Failed("Connection refused"))

            group.testResult = DataError.NetworkError.NoInternet.left()
            send(GroupSettingsIntent.FieldChanged(ProviderField.Model, "gpt-5-mini"))
            send(GroupSettingsIntent.TestClicked)
            val unreachable = awaitStateMatching { it.editor?.test is ProviderTest.Failed && it.editor.model == "gpt-5-mini" }
            assertThat(unreachable.editor!!.test).isEqualTo(ProviderTest.Failed(null))
        }
    }

    @Test
    fun deletingAsksFirstAndClosesTheEditor() {
        profile.emitUser(user())
        test {
            awaitStateMatching { it.providerDetails.size == 2 }
            send(GroupSettingsIntent.ProviderClicked("openai"))
            send(GroupSettingsIntent.DeleteClicked)
            assertThat(awaitStateMatching { it.editor?.confirmDelete == true }.editor).isNotNull()
            send(GroupSettingsIntent.DeleteConfirmed)
            val after = awaitStateMatching { it.editor == null && it.ai?.main == null }
            assertThat(group.deleted).containsExactly("openai")
            assertThat(after.ai?.main).isNull()
        }
    }

    @Test
    fun onlyAdminsRename() {
        profile.emitUser(user(admin = false))
        test {
            loaded()
            send(GroupSettingsIntent.RenameClicked)
            assertThat(viewModel.container.stateFlow.value.renameDialog).isNull()
            profile.emitUser(user(admin = true))
            awaitStateMatching { it.isAdmin }
            send(GroupSettingsIntent.RenameClicked)
            send(GroupSettingsIntent.RenameChanged("Casa"))
            send(GroupSettingsIntent.RenameConfirmed)
            assertThat(awaitStateMatching { it.name == "Casa" }.renameDialog).isNull()
        }
    }

    @Test
    fun offlineLocksEverything() {
        profile.emitUser(user())
        group.refreshError = DataError.NetworkError.NoInternet
        test {
            val state = awaitStateMatching { it.isOffline }
            assertThat(state.canEdit).isFalse()
            assertThat(state.showProviders).isFalse()
            assertThat(state.loaded).isTrue()
        }
    }
}

class FakeGroupRepository : GroupRepository {
    var ai: AiSettings
        get() = flow.value!!.ai!!
        set(value) {
            flow.value = flow.value!!.copy(ai = value)
        }

    private val flow = MutableStateFlow<GroupDetails?>(
        GroupDetails(
            id = "g1", name = "Rincon family", householdCount = 2, memberCount = 5,
            preferences = GroupPreferences(privateGroup = false),
            ai = AiSettings(main = "openai", photos = "openai", enrichNonAiImports = true, providers = Summaries),
            lastSyncedAt = null,
        )
    )

    /** Test hook: whether the user the test emits can manage the group. */
    var expectManage = true
    var refreshError: DataError.NetworkError<Unit>? = null
    var saveError: DataError.NetworkError<Unit>? = null
    var testResult: Either<DataError.NetworkError<Unit>, AiTestResult> = AiTestResult(true, null, false).right()
    var saves = 0
        private set
    var detailFetches = 0
        private set
    val savedDrafts = mutableListOf<Pair<String?, AiProviderDraft>>()
    val deleted = mutableListOf<String>()

    override fun observe(): Flow<GroupDetails?> = flow

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> =
        refreshError?.left() ?: Unit.right()

    override suspend fun updatePreferences(
        change: (GroupPreferences) -> GroupPreferences,
    ): Either<DataError.NetworkError<Unit>, Unit> = optimistic { it.copy(preferences = change(it.preferences)) }

    override suspend fun updateAi(change: (AiSettings) -> AiSettings): Either<DataError.NetworkError<Unit>, Unit> =
        optimistic { it.copy(ai = change(it.ai!!)) }

    private fun optimistic(change: (GroupDetails) -> GroupDetails): Either<DataError.NetworkError<Unit>, Unit> {
        saves++
        val saved = flow.value ?: return DataError.NetworkError.Unknown.left()
        flow.value = change(saved)
        return saveError?.let {
            flow.value = saved
            it.left()
        } ?: Unit.right()
    }

    override suspend fun provider(id: String): Either<DataError.NetworkError<Unit>, AiProvider> {
        detailFetches++
        return Providers[id]?.right() ?: DataError.NetworkError.Unknown.left()
    }

    override suspend fun saveProvider(
        id: String?,
        draft: AiProviderDraft,
    ): Either<DataError.NetworkError<Unit>, AiProvider> {
        savedDrafts += id to draft
        return AiProvider(id ?: "new", draft.name, draft.baseUrl, draft.model, draft.timeout, emptyList(), emptyList()).right()
    }

    override suspend fun deleteProvider(id: String): Either<DataError.NetworkError<Unit>, Unit> {
        deleted += id
        val ai = ai
        this.ai = ai.copy(
            main = ai.main.takeIf { it != id },
            photos = ai.photos.takeIf { it != id },
            videos = ai.videos.takeIf { it != id },
            providers = ai.providers.filter { it.id != id },
        )
        return Unit.right()
    }

    override suspend fun testProvider(
        id: String?,
        draft: AiProviderDraft,
    ): Either<DataError.NetworkError<Unit>, AiTestResult> = testResult

    /** What Mealie has; refreshPrompts hands it out. */
    var serverPrompts = Prompts
    val prompts = MutableStateFlow<AiPrompts?>(null)
    var promptsError: DataError.NetworkError<Unit>? = null
    var promptSaveError: DataError.NetworkError<Unit>? = null
    /** "save name mode content" or "reset name", in order. */
    val promptCalls = mutableListOf<String>()

    override fun observePrompts(): Flow<AiPrompts?> = prompts

    override suspend fun refreshPrompts(): Either<DataError.NetworkError<Unit>, AiPrompts> =
        promptsError?.left() ?: serverPrompts.also { prompts.value = it }.right()

    override suspend fun savePrompt(
        name: String,
        mode: PromptMode,
        content: String,
    ): Either<DataError.NetworkError<Unit>, AiPrompts> {
        promptCalls += "save $name $mode $content"
        promptSaveError?.let { return it.left() }
        serverPrompts = if (name == GLOBAL_PROMPT) {
            serverPrompts.copy(globalInstructions = content)
        } else {
            serverPrompts.copy(
                prompts = serverPrompts.prompts.map { if (it.name == name) it.copy(mode = mode, content = content) else it },
            )
        }
        return serverPrompts.also { prompts.value = it }.right()
    }

    override suspend fun resetPrompt(name: String): Either<DataError.NetworkError<Unit>, AiPrompts> {
        promptCalls += "reset $name"
        promptSaveError?.let { return it.left() }
        serverPrompts = if (name == GLOBAL_PROMPT) {
            serverPrompts.copy(globalInstructions = null)
        } else {
            serverPrompts.copy(
                prompts = serverPrompts.prompts.map {
                    if (it.name == name) it.copy(mode = null, content = null, defaultChanged = false) else it
                },
            )
        }
        return serverPrompts.also { prompts.value = it }.right()
    }

    override suspend fun rename(name: String): Either<DataError.NetworkError<Unit>, Unit> {
        flow.value = flow.value?.copy(name = name)
        return Unit.right()
    }

    companion object {
        val Prompts = AiPrompts(
            globalInstructions = "Always use metric units.",
            prompts = listOf(
                AiPrompt("recipes.build-recipe", false, "Turn the source into a recipe.", PromptMode.Override, "Mine.", defaultChanged = true),
                AiPrompt("recipes.parse-recipe-ingredients", false, "Split each line.", PromptMode.Append, "Cloves are a unit."),
                AiPrompt("recipes.translate-recipe", false, "Translate it."),
                AiPrompt("system.compile-source", true, "Copy everything."),
            ),
        )
        val Summaries = listOf(AiProviderSummary("openai", "OpenAI"), AiProviderSummary("ollama", "Ollama at home"))
        val Providers = mapOf(
            "openai" to AiProvider("openai", "OpenAI", null, "gpt-5", 300, listOf("OpenAI-Organization"), emptyList()),
            "ollama" to AiProvider("ollama", "Ollama at home", "http://ollama.home.lan:11434/v1", "llama3.2", 300, emptyList(), emptyList()),
        )
    }
}
