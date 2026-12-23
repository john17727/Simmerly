package dev.juanrincon.simmerly.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import dev.juanrincon.simmerly.about.presentation.FeedbackViewModel
import dev.juanrincon.simmerly.cookbooks.presentation.CookbookViewModel
import dev.juanrincon.simmerly.cookbooks.presentation.CookbooksViewModel
import dev.juanrincon.simmerly.about.presentation.LicensesViewModel
import dev.juanrincon.simmerly.navigation.auth.AuthNavigationViewModel
import dev.juanrincon.simmerly.profile.presentation.AppearanceViewModel
import dev.juanrincon.simmerly.profile.presentation.EditProfileViewModel
import dev.juanrincon.simmerly.profile.presentation.AiPromptEditViewModel
import dev.juanrincon.simmerly.profile.presentation.AiPromptsViewModel
import dev.juanrincon.simmerly.profile.presentation.GroupSettingsViewModel
import dev.juanrincon.simmerly.profile.presentation.HouseholdSettingsViewModel
import dev.juanrincon.simmerly.profile.presentation.InviteViewModel
import dev.juanrincon.simmerly.profile.presentation.MembersViewModel
import dev.juanrincon.simmerly.settings.presentation.OfflineRecipesViewModel
import dev.juanrincon.simmerly.settings.presentation.RemindersViewModel
import dev.juanrincon.simmerly.profile.presentation.ProfileScreenViewModel
import dev.juanrincon.simmerly.profile.presentation.ProfileViewModel
import dev.juanrincon.simmerly.profile.presentation.SwitchServerViewModel
import dev.juanrincon.simmerly.initialload.presentation.InitialLoadViewModel
import dev.juanrincon.simmerly.mealplan.presentation.MealPlanAddViewModel
import dev.juanrincon.simmerly.mealplan.presentation.MealPlanCartViewModel
import dev.juanrincon.simmerly.mealplan.presentation.MealPlanViewModel
import dev.juanrincon.simmerly.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.simmerly.mealplan.presentation.orbit.MealPlanCartArgs
import dev.juanrincon.simmerly.recipes.edit.presentation.RecipeEditViewModel
import dev.juanrincon.simmerly.recipes.share.presentation.RecipeShareViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.ImportHubViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.ImportReportViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.RecipeImportViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.simmerly.recipes.presentation.comments.RecipeCommentsViewModel
import dev.juanrincon.simmerly.server.presentation.ServerBackupsViewModel
import dev.juanrincon.simmerly.server.presentation.ServerDetailsViewModel
import dev.juanrincon.simmerly.server.presentation.ServerStorageViewModel
import dev.juanrincon.simmerly.settings.presentation.AmountsViewModel
import dev.juanrincon.simmerly.settings.presentation.AppStartViewModel
import dev.juanrincon.simmerly.settings.presentation.StartScreenViewModel
import dev.juanrincon.simmerly.recipes.presentation.cookmode.CookModeViewModel
import dev.juanrincon.simmerly.recipes.presentation.details.RecipeDetailsViewModel
import dev.juanrincon.simmerly.recipes.presentation.list.RecipeListViewModel
import dev.juanrincon.simmerly.recipes.presentation.search.RecipeSearchViewModel
import dev.juanrincon.simmerly.shoppinglists.presentation.detail.ShoppingListDetailViewModel
import dev.juanrincon.simmerly.shoppinglists.presentation.list.ShoppingListsViewModel
import dev.juanrincon.simmerly.timeline.presentation.TimelineEditViewModel
import dev.juanrincon.simmerly.timeline.presentation.TimelineViewModel
import dev.juanrincon.simmerly.welcome.presentation.WelcomeViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.ShareImportViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ShareImportArgs
import org.koin.core.parameter.parametersOf

/**
 * Resolves ViewModels from the shared Koin graph for Swift. Each instance is tracked in its own
 * [ViewModelStore] so [dispose] can invoke `onCleared()` and cancel `viewModelScope`, mirroring
 * what the Android/Compose ViewModelStoreOwner does automatically.
 */
@Suppress("unused") // Used from Swift
object SimmerlyViewModels {

    private val stores = mutableMapOf<ViewModel, ViewModelStore>()

    private fun <T : ViewModel> track(viewModel: T): T {
        stores[viewModel] = ViewModelStore().apply { put("vm", viewModel) }
        return viewModel
    }

    fun dispose(viewModel: ViewModel) {
        stores.remove(viewModel)?.clear()
    }

    fun welcome(): WelcomeViewModel = track(simmerlyKoin.koin.get())

    fun recipeList(): RecipeListViewModel = track(simmerlyKoin.koin.get())

    /** A cookbook's own recipe list: its recipes, narrowed further by this user's chips. */
    fun cookbookRecipeList(cookbookId: String): RecipeListViewModel =
        track(simmerlyKoin.koin.get { parametersOf(cookbookId) })

    fun cookbooks(): CookbooksViewModel = track(simmerlyKoin.koin.get())

    fun cookbook(cookbookId: String): CookbookViewModel =
        track(simmerlyKoin.koin.get { parametersOf(cookbookId) })

    fun recipeDetails(recipeId: String): RecipeDetailsViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId) })

    fun recipeShare(recipeId: String): RecipeShareViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId) })

    fun recipeEdit(recipeId: String): RecipeEditViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId) })

    fun importHub(): ImportHubViewModel = track(simmerlyKoin.koin.get())

    fun recipeImport(args: RecipeImportArgs): RecipeImportViewModel =
        track(simmerlyKoin.koin.get { parametersOf(args) })

    fun shareImport(args: ShareImportArgs): ShareImportViewModel =
        track(simmerlyKoin.koin.get { parametersOf(args) })

    fun importReport(reportId: String): ImportReportViewModel =
        track(simmerlyKoin.koin.get { parametersOf(reportId) })

    fun recipeComments(recipeId: String): RecipeCommentsViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId) })

    fun cookMode(recipeId: String): CookModeViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId) })

    fun recipeSearch(): RecipeSearchViewModel = track(simmerlyKoin.koin.get())

    fun authNavigation(): AuthNavigationViewModel = track(simmerlyKoin.koin.get())

    fun profile(): ProfileViewModel = track(simmerlyKoin.koin.get())

    fun profileScreen(): ProfileScreenViewModel = track(simmerlyKoin.koin.get())

    fun appearance(): AppearanceViewModel = track(simmerlyKoin.koin.get())

    fun amounts(): AmountsViewModel = track(simmerlyKoin.koin.get())

    fun startScreen(): StartScreenViewModel = track(simmerlyKoin.koin.get())

    fun appStart(): AppStartViewModel = track(simmerlyKoin.koin.get())

    fun editProfile(): EditProfileViewModel = track(simmerlyKoin.koin.get())

    fun invite(): InviteViewModel = track(simmerlyKoin.koin.get())

    fun householdSettings(): HouseholdSettingsViewModel = track(simmerlyKoin.koin.get())

    fun members(): MembersViewModel = track(simmerlyKoin.koin.get())

    fun groupSettings(): GroupSettingsViewModel = track(simmerlyKoin.koin.get())

    fun switchServer(): SwitchServerViewModel = track(simmerlyKoin.koin.get())

    fun serverDetails(): ServerDetailsViewModel = track(simmerlyKoin.koin.get())

    fun serverStorage(): ServerStorageViewModel = track(simmerlyKoin.koin.get())

    fun serverBackups(): ServerBackupsViewModel = track(simmerlyKoin.koin.get())

    fun aiPrompts(): AiPromptsViewModel = track(simmerlyKoin.koin.get())

    fun aiPromptEdit(): AiPromptEditViewModel = track(simmerlyKoin.koin.get())

    fun feedback(): FeedbackViewModel = track(simmerlyKoin.koin.get())

    fun licenses(): LicensesViewModel = track(simmerlyKoin.koin.get())

    fun reminders(): RemindersViewModel = track(simmerlyKoin.koin.get())

    fun offlineRecipes(): OfflineRecipesViewModel = track(simmerlyKoin.koin.get())

    fun initialLoad(): InitialLoadViewModel = track(simmerlyKoin.koin.get())

    fun shoppingLists(): ShoppingListsViewModel = track(simmerlyKoin.koin.get())

    fun shoppingListDetail(listId: String): ShoppingListDetailViewModel =
        track(simmerlyKoin.koin.get { parametersOf(listId) })

    fun timeline(recipeId: String): TimelineViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId) })

    fun timelineEdit(recipeId: String, eventId: String): TimelineEditViewModel =
        track(simmerlyKoin.koin.get { parametersOf(recipeId, eventId) })

    fun mealPlan(): MealPlanViewModel = track(simmerlyKoin.koin.get())

    fun mealPlanAdd(args: MealPlanAddArgs): MealPlanAddViewModel =
        track(simmerlyKoin.koin.get { parametersOf(args) })

    fun mealPlanCart(args: MealPlanCartArgs): MealPlanCartViewModel =
        track(simmerlyKoin.koin.get { parametersOf(args) })
}
