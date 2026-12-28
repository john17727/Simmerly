package dev.juanrincon.opensimmer.profile

import app.tracktion.core.domain.util.DataError
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.domain.AccountError
import dev.juanrincon.opensimmer.profile.domain.AccountExtras
import dev.juanrincon.opensimmer.profile.domain.ApiToken
import dev.juanrincon.opensimmer.profile.presentation.EditProfileViewModel
import dev.juanrincon.opensimmer.profile.presentation.orbit.AccountPermission
import dev.juanrincon.opensimmer.profile.presentation.orbit.DetailsError
import dev.juanrincon.opensimmer.profile.presentation.orbit.EditProfileIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.EditProfileState
import dev.juanrincon.opensimmer.profile.presentation.orbit.PasswordError
import dev.juanrincon.opensimmer.profile.presentation.orbit.SignInMethod
import dev.juanrincon.opensimmer.profile.presentation.orbit.TokenDialog
import dev.juanrincon.opensimmer.profile.presentation.orbit.passwordStrength
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias EditCtx =
    OrbitScopedTestContextInternal<EditProfileState, EditProfileState, Nothing, EditProfileViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class EditProfileViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeProfileRepository
    private lateinit var viewModel: EditProfileViewModel

    private val homeAssistant = ApiToken(1, "Home Assistant", null)
    private val shortcuts = ApiToken(2, "iOS Shortcuts", null)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = FakeProfileRepository()
        viewModel = EditProfileViewModel(repo)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun test(block: suspend EditCtx.() -> Unit) = runTest(dispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(EditProfileIntent.Opened)
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private fun cached(
        authMethod: String = "Mealie",
        provider: String = "",
        admin: Boolean = false,
        permissions: UserPermissions = UserPermissions(),
        advanced: Boolean = false,
        tokens: List<ApiToken> = listOf(homeAssistant, shortcuts),
    ) {
        repo.emitUser(
            User(
                id = "u1", username = "juan", admin = admin, fullName = "Juan Rincon", image = "",
                email = "juan@example.com", authMethod = authMethod, permissions = permissions,
            )
        )
        repo.emitAccount(AccountExtras(advanced = advanced, tokens = tokens, ssoProvider = provider))
    }

    private suspend fun EditCtx.loaded() = awaitStateMatching { it.loaded && it.tokens.isNotEmpty() }

    // region Loading

    @Test
    fun opensWithTheCachedUser() {
        cached()
        test {
            val state = loaded()
            assertThat(state.fullName).isEqualTo("Juan Rincon")
            assertThat(state.username).isEqualTo("juan")
            assertThat(state.email).isEqualTo("juan@example.com")
            assertThat(state.initials).isEqualTo("JR")
            assertThat(state.tokens).containsExactly(homeAssistant, shortcuts)
            assertThat(state.canEdit).isTrue()
            assertThat(state.canSaveDetails).isFalse()
            assertThat(repo.refreshAccountCount).isEqualTo(1)
        }
    }

    @Test
    fun unreachableServerIsOfflineAndReadOnly() {
        cached()
        repo.refreshAccountError = DataError.NetworkError.NoInternet
        test {
            val state = awaitStateMatching { it.loaded && it.isOffline }
            assertThat(state.canEdit).isFalse()
            viewModel.onEvent(EditProfileIntent.FullNameChanged("Juan R"))
            assertThat(awaitStateMatching { it.fullName == "Juan R" }.canSaveDetails).isFalse()
            viewModel.onEvent(EditProfileIntent.CreateTokenClicked)
            viewModel.onEvent(EditProfileIntent.DeleteTokenClicked(homeAssistant))
            assertThat(viewModel.container.stateFlow.value.tokenDialog).isNull()
            assertThat(viewModel.container.stateFlow.value.confirmDelete).isNull()
        }
    }

    @Test
    fun ssoAccountsLockUsernameEmailAndPassword() {
        cached(authMethod = "OIDC", provider = "Authentik")
        test {
            val state = loaded()
            assertThat(state.signIn).isEqualTo(SignInMethod.Oidc("Authentik"))
            assertThat(state.isManagedElsewhere).isTrue()
            viewModel.onEvent(EditProfileIntent.FullNameChanged("Juan R"))
            awaitStateMatching { it.fullName == "Juan R" }
            viewModel.onEvent(EditProfileIntent.SaveDetails)
            awaitStateMatching { it.detailsSaved }
            // Only the name is sent; the provider owns the rest.
            assertThat(repo.savedDetails).isEqualTo(Triple("Juan R", null, null))
        }
    }

    @Test
    fun permissionsBecomeChips() {
        cached(admin = true, permissions = UserPermissions(canInvite = true, canOrganize = true))
        test {
            assertThat(loaded().permissions).containsExactly(
                AccountPermission.Admin, AccountPermission.Invite, AccountPermission.Organize,
            )
        }
    }

    @Test
    fun noPermissionsMeansNoChips() {
        cached()
        test { assertThat(loaded().permissions).isEmpty() }
    }

    // endregion

    // region Details

    @Test
    fun savingSendsOnlyChangedFields() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.EmailChanged("new@example.com"))
            assertThat(awaitStateMatching { it.email == "new@example.com" }.canSaveDetails).isTrue()
            viewModel.onEvent(EditProfileIntent.SaveDetails)
            val state = awaitStateMatching { it.detailsSaved && it.savedEmail == "new@example.com" }
            assertThat(repo.savedDetails).isEqualTo(Triple(null, null, "new@example.com"))
            assertThat(state.savedEmail).isEqualTo("new@example.com")
            assertThat(state.detailsChanged).isFalse()
        }
    }

    @Test
    fun invalidEmailCannotBeSaved() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.EmailChanged("not-an-email"))
            assertThat(awaitStateMatching { it.email == "not-an-email" }.canSaveDetails).isFalse()
        }
    }

    @Test
    fun refusedUsernameChangeIsTaken() {
        cached()
        repo.writeError = AccountError.Rejected
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.UsernameChanged("admin"))
            viewModel.onEvent(EditProfileIntent.SaveDetails)
            awaitStateMatching { it.detailsError == DetailsError.UsernameTaken }
            // Typing in the field clears its error.
            viewModel.onEvent(EditProfileIntent.UsernameChanged("admin2"))
            awaitStateMatching { it.username == "admin2" && it.detailsError == null }
        }
    }

    @Test
    fun noResponseKeepsTheDraftAndOffersRetry() {
        cached()
        repo.writeError = AccountError.Network(DataError.NetworkError.RequestTimeout)
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.FullNameChanged("Juan R"))
            viewModel.onEvent(EditProfileIntent.SaveDetails)
            val failed = awaitStateMatching { it.detailsError == DetailsError.NoResponse }
            assertThat(failed.fullName).isEqualTo("Juan R")
            repo.writeError = null
            viewModel.onEvent(EditProfileIntent.SaveDetails)
            awaitStateMatching { it.detailsSaved && it.detailsError == null }
        }
    }

    // endregion

    // region Password

    @Test
    fun passwordNeedsEightCharactersAndAMatch() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.CurrentPasswordChanged("old"))
            viewModel.onEvent(EditProfileIntent.NewPasswordChanged("short"))
            viewModel.onEvent(EditProfileIntent.ConfirmPasswordChanged("short"))
            assertThat(awaitStateMatching { it.confirmPassword == "short" }.canUpdatePassword).isFalse()
            viewModel.onEvent(EditProfileIntent.NewPasswordChanged("new-passphrase"))
            viewModel.onEvent(EditProfileIntent.ConfirmPasswordChanged("new-passphrase"))
            assertThat(awaitStateMatching { it.confirmPassword == "new-passphrase" }.canUpdatePassword).isTrue()
        }
    }

    @Test
    fun wrongCurrentPasswordIsShownOnThatField() {
        cached()
        repo.writeError = AccountError.Rejected
        test {
            loaded()
            enterPassword()
            viewModel.onEvent(EditProfileIntent.UpdatePassword)
            awaitStateMatching { it.passwordError == PasswordError.WrongCurrent && !it.savingPassword }
        }
    }

    @Test
    fun updatedPasswordClearsTheForm() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.TogglePassword)
            enterPassword()
            viewModel.onEvent(EditProfileIntent.UpdatePassword)
            val state = awaitStateMatching { it.passwordChanged }
            assertThat(repo.changedPassword).isEqualTo("old-password" to "new-passphrase")
            assertThat(state.passwordOpen).isFalse()
            assertThat(state.currentPassword).isEqualTo("")
            assertThat(state.newPassword).isEqualTo("")
        }
    }

    private fun enterPassword() {
        viewModel.onEvent(EditProfileIntent.CurrentPasswordChanged("old-password"))
        viewModel.onEvent(EditProfileIntent.NewPasswordChanged("new-passphrase"))
        viewModel.onEvent(EditProfileIntent.ConfirmPasswordChanged("new-passphrase"))
    }

    @Test
    fun strengthGrowsWithLengthAndVariety() {
        assertThat(passwordStrength("")).isEqualTo(0)
        assertThat(passwordStrength("abc")).isEqualTo(1)
        assertThat(passwordStrength("password")).isEqualTo(1)
        assertThat(passwordStrength("Password1")).isEqualTo(2)
        assertThat(passwordStrength("new-passphrase")).isEqualTo(3)
        assertThat(passwordStrength("Correct-Horse-Battery-9")).isEqualTo(4)
    }

    // endregion

    // region Preferences and tokens

    @Test
    fun advancedTogglePutsItselfBackWhenSavingFails() {
        cached(advanced = false)
        repo.writeError = AccountError.Network(DataError.NetworkError.ServerError)
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.AdvancedToggled(true))
            // The optimistic "on" can be conflated away; what matters is where it ends up.
            assertThat(viewModel.container.stateFlow.value.advanced).isFalse()
        }
    }

    @Test
    fun advancedToggleSaves() {
        cached(advanced = false)
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.AdvancedToggled(true))
            awaitStateMatching { it.advanced }
            assertThat(repo.advancedWrites).containsExactly(true)
        }
    }

    @Test
    fun creatingATokenRevealsItOnce() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.CreateTokenClicked)
            awaitStateMatching { it.tokenDialog is TokenDialog.Naming }
            viewModel.onEvent(EditProfileIntent.TokenNameChanged("Grocery widget"))
            viewModel.onEvent(EditProfileIntent.CreateTokenConfirmed)
            val created = awaitStateMatching { it.tokenDialog is TokenDialog.Created }.tokenDialog
            assertThat(created).isEqualTo(TokenDialog.Created(name = "Grocery widget", token = "eyJ.token"))
            viewModel.onEvent(EditProfileIntent.TokenDialogDismissed)
            awaitStateMatching { it.tokenDialog == null }
        }
    }

    @Test
    fun failedTokenCreationStaysOnTheNameStep() {
        cached()
        repo.writeError = AccountError.Network(DataError.NetworkError.ServerError)
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.CreateTokenClicked)
            viewModel.onEvent(EditProfileIntent.TokenNameChanged("Widget"))
            viewModel.onEvent(EditProfileIntent.CreateTokenConfirmed)
            val dialog = awaitStateMatching { (it.tokenDialog as? TokenDialog.Naming)?.failed == true }.tokenDialog
            assertThat(dialog is TokenDialog.Naming).isTrue()
        }
    }

    @Test
    fun deletingATokenAsksFirst() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.DeleteTokenClicked(homeAssistant))
            awaitStateMatching { it.confirmDelete == homeAssistant }
            viewModel.onEvent(EditProfileIntent.DeleteTokenConfirmed)
            val state = awaitStateMatching { it.confirmDelete == null && it.tokens.size == 1 }
            assertThat(repo.deletedTokenId).isEqualTo(1)
            assertThat(state.tokens).containsExactly(shortcuts)
        }
    }

    @Test
    fun reopeningStartsFromTheSavedValues() {
        cached()
        test {
            loaded()
            viewModel.onEvent(EditProfileIntent.FullNameChanged("Draft"))
            viewModel.onEvent(EditProfileIntent.TogglePassword)
            awaitStateMatching { it.passwordOpen }
            viewModel.onEvent(EditProfileIntent.Opened)
            val state = awaitStateMatching { !it.passwordOpen }
            assertThat(state.fullName).isEqualTo("Juan Rincon")
        }
    }

    // endregion
}
