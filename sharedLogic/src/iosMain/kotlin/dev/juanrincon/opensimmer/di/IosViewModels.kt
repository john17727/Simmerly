package dev.juanrincon.opensimmer.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import dev.juanrincon.opensimmer.about.presentation.FeedbackViewModel
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookViewModel
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbooksViewModel
import dev.juanrincon.opensimmer.about.presentation.LicensesViewModel
import dev.juanrincon.opensimmer.navigation.auth.AuthNavigationViewModel
import dev.juanrincon.opensimmer.profile.presentation.AppearanceViewModel
import dev.juanrincon.opensimmer.profile.presentation.EditProfileViewModel
import dev.juanrincon.opensimmer.profile.presentation.AiPromptEditViewModel
import dev.juanrincon.opensimmer.profile.presentation.AiPromptsViewModel
import dev.juanrincon.opensimmer.profile.presentation.GroupSettingsViewModel
import dev.juanrincon.opensimmer.profile.presentation.HouseholdSettingsViewModel
import dev.juanrincon.opensimmer.profile.presentation.InviteViewModel
import dev.juanrincon.opensimmer.profile.presentation.MembersViewModel
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesViewModel
import dev.juanrincon.opensimmer.settings.presentation.RemindersViewModel
import dev.juanrincon.opensimmer.profile.presentation.ProfileScreenViewModel
import dev.juanrincon.opensimmer.profile.presentation.ProfileViewModel
import dev.juanrincon.opensimmer.profile.presentation.SwitchServerViewModel
import dev.juanrincon.opensimmer.initialload.presentation.InitialLoadViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanAddViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanCartViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartArgs
import dev.juanrincon.opensimmer.recipes.edit.presentation.RecipeEditViewModel
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportHubViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportReportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.RecipeImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.presentation.comments.RecipeCommentsViewModel
import dev.juanrincon.opensimmer.server.presentation.ServerBackupsViewModel
import dev.juanrincon.opensimmer.server.presentation.ServerDetailsViewModel
import dev.juanrincon.opensimmer.server.presentation.ServerStorageViewModel
import dev.juanrincon.opensimmer.settings.presentation.AmountsViewModel
import dev.juanrincon.opensimmer.settings.presentation.AppStartViewModel
import dev.juanrincon.opensimmer.settings.presentation.StartScreenViewModel
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookSession
import dev.juanrincon.opensimmer.recipes.presentation.details.RecipeDetailsViewModel
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeListViewModel
import dev.juanrincon.opensimmer.recipes.presentation.search.RecipeSearchViewModel
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.ShoppingListDetailViewModel
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.ShoppingListsViewModel
import dev.juanrincon.opensimmer.timeline.presentation.TimelineEditViewModel
import dev.juanrincon.opensimmer.timeline.presentation.TimelineViewModel
import dev.juanrincon.opensimmer.welcome.presentation.WelcomeViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.ShareImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportArgs
import org.koin.core.parameter.parametersOf

/**
 * Resolves ViewModels from the shared Koin graph for Swift. Each instance is tracked in its own
 * [ViewModelStore] so [dispose] can invoke `onCleared()` and cancel `viewModelScope`, mirroring
 * what the Android/Compose ViewModelStoreOwner does automatically.
 */
@Suppress("unused") // Used from Swift
object OpenSimmerViewModels {

    private val stores = mutableMapOf<ViewModel, ViewModelStore>()

    private fun <T : ViewModel> track(viewModel: T): T {
        stores[viewModel] = ViewModelStore().apply { put("vm", viewModel) }
        return viewModel
    }

    fun dispose(viewModel: ViewModel) {
        stores.remove(viewModel)?.clear()
    }

    fun welcome(): WelcomeViewModel = track(openSimmerKoin.koin.get())

    fun recipeList(): RecipeListViewModel = track(openSimmerKoin.koin.get())

    /** A cookbook's own recipe list: its recipes, narrowed further by this user's chips. */
    fun cookbookRecipeList(cookbookId: String): RecipeListViewModel =
        track(openSimmerKoin.koin.get { parametersOf(cookbookId) })

    fun cookbooks(): CookbooksViewModel = track(openSimmerKoin.koin.get())

    fun cookbook(cookbookId: String): CookbookViewModel =
        track(openSimmerKoin.koin.get { parametersOf(cookbookId) })

    fun recipeDetails(recipeId: String): RecipeDetailsViewModel =
        track(openSimmerKoin.koin.get { parametersOf(recipeId) })

    fun recipeShare(recipeId: String): RecipeShareViewModel =
        track(openSimmerKoin.koin.get { parametersOf(recipeId) })

    fun recipeEdit(recipeId: String): RecipeEditViewModel =
        track(openSimmerKoin.koin.get { parametersOf(recipeId) })

    fun importHub(): ImportHubViewModel = track(openSimmerKoin.koin.get())

    fun recipeImport(args: RecipeImportArgs): RecipeImportViewModel =
        track(openSimmerKoin.koin.get { parametersOf(args) })

    fun shareImport(args: ShareImportArgs): ShareImportViewModel =
        track(openSimmerKoin.koin.get { parametersOf(args) })

    fun importReport(reportId: String): ImportReportViewModel =
        track(openSimmerKoin.koin.get { parametersOf(reportId) })

    fun recipeComments(recipeId: String): RecipeCommentsViewModel =
        track(openSimmerKoin.koin.get { parametersOf(recipeId) })

    /** Owns its own ViewModel, so nothing of it goes through [dispose]. */
    fun cookSession(): CookSession = openSimmerKoin.koin.get()

    fun recipeSearch(): RecipeSearchViewModel = track(openSimmerKoin.koin.get())

    fun authNavigation(): AuthNavigationViewModel = track(openSimmerKoin.koin.get())

    fun profile(): ProfileViewModel = track(openSimmerKoin.koin.get())

    fun profileScreen(): ProfileScreenViewModel = track(openSimmerKoin.koin.get())

    fun appearance(): AppearanceViewModel = track(openSimmerKoin.koin.get())

    fun amounts(): AmountsViewModel = track(openSimmerKoin.koin.get())

    fun startScreen(): StartScreenViewModel = track(openSimmerKoin.koin.get())

    fun appStart(): AppStartViewModel = track(openSimmerKoin.koin.get())

    fun editProfile(): EditProfileViewModel = track(openSimmerKoin.koin.get())

    fun invite(): InviteViewModel = track(openSimmerKoin.koin.get())

    fun householdSettings(): HouseholdSettingsViewModel = track(openSimmerKoin.koin.get())

    fun members(): MembersViewModel = track(openSimmerKoin.koin.get())

    fun groupSettings(): GroupSettingsViewModel = track(openSimmerKoin.koin.get())

    fun switchServer(): SwitchServerViewModel = track(openSimmerKoin.koin.get())

    fun serverDetails(): ServerDetailsViewModel = track(openSimmerKoin.koin.get())

    fun serverStorage(): ServerStorageViewModel = track(openSimmerKoin.koin.get())

    fun serverBackups(): ServerBackupsViewModel = track(openSimmerKoin.koin.get())

    fun aiPrompts(): AiPromptsViewModel = track(openSimmerKoin.koin.get())

    fun aiPromptEdit(): AiPromptEditViewModel = track(openSimmerKoin.koin.get())

    fun feedback(): FeedbackViewModel = track(openSimmerKoin.koin.get())

    fun licenses(): LicensesViewModel = track(openSimmerKoin.koin.get())

    fun reminders(): RemindersViewModel = track(openSimmerKoin.koin.get())

    fun offlineRecipes(): OfflineRecipesViewModel = track(openSimmerKoin.koin.get())

    fun initialLoad(): InitialLoadViewModel = track(openSimmerKoin.koin.get())

    fun shoppingLists(): ShoppingListsViewModel = track(openSimmerKoin.koin.get())

    fun shoppingListDetail(listId: String): ShoppingListDetailViewModel =
        track(openSimmerKoin.koin.get { parametersOf(listId) })

    fun timeline(recipeId: String): TimelineViewModel =
        track(openSimmerKoin.koin.get { parametersOf(recipeId) })

    fun timelineEdit(recipeId: String, eventId: String): TimelineEditViewModel =
        track(openSimmerKoin.koin.get { parametersOf(recipeId, eventId) })

    fun mealPlan(): MealPlanViewModel = track(openSimmerKoin.koin.get())

    fun mealPlanAdd(args: MealPlanAddArgs): MealPlanAddViewModel =
        track(openSimmerKoin.koin.get { parametersOf(args) })

    fun mealPlanCart(args: MealPlanCartArgs): MealPlanCartViewModel =
        track(openSimmerKoin.koin.get { parametersOf(args) })
}
