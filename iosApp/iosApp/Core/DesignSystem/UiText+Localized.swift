import Foundation
import Shared

extension StringKey {
    var localizationKey: String.LocalizationValue {
        switch self {
        case .LoginFailed: return "login_failed"
        case .SomethingWentWrong: return "something_went_wrong"
        case .UnreachableServerAddress: return "unreachable_server_address"
        case .SsoFailed: return "sso_failed"
        case .Recipes: return "recipes"
        case .MealPlan: return "meal_plan"
        case .ShoppingList: return "shopping_list"
        case .Profile: return "profile"
        case .ShoppingListLoadFailed: return "shopping_list_load_failed"
        case .RecipeDeleteFailed: return "recipe_delete_failed"
        case .RecipeMadeToday: return "recipe_made_today"
        case .RecipeMadeFailed: return "recipe_made_failed"
        case .RecipeMadeUndoFailed: return "recipe_made_undo_failed"
        case .CommentPostFailed: return "comment_post_failed"
        case .CookSaveFailed: return "cook_save_failed"
        case .RecipeDuplicateOffline: return "recipe_duplicate_offline"
        case .ShoppingListUpdateFailed: return "shopping_list_update_failed"
        case .ItemAddedToList: return "item_added_to_list"
        case .ItemsAddedToList: return "items_added_to_list"
        case .ListCreatedWithItem: return "list_created_with_item"
        case .ListCreatedWithItems: return "list_created_with_items"
        case .TimelineLoadFailed: return "timeline_load_failed"
        case .TimelineSaveFailed: return "timeline_save_failed"
        case .TimelineDeleteFailed: return "timeline_delete_failed"
        case .MealPlanLoadFailed: return "meal_plan_load_failed"
        case .MealPlanSaveFailed: return "meal_plan_save_failed"
        case .MealPlanRemoved: return "meal_plan_removed"
        case .MealPlanMoved: return "meal_plan_moved"
        case .ListAnd: return "list_and"
        case .ListOr: return "list_or"
        case .SubstitutionOption: return "substitution_option"
        case .CookbookPublic: return "cookbook_public"
        case .CookbookOtherHousehold: return "cookbook_other_household"
        case .CookbookSetUpInMealie: return "cookbook_set_up_in_mealie"
        case .CookbookCounting: return "cookbook_counting"
        case .CookbookWouldHold: return "cookbook_would_hold"
        case .CookbookWouldHoldNow: return "cookbook_would_hold_now"
        case .ImportNoRecipeInPhotos: return "import_no_recipe_in_photos"
        case .ImportNoRecipeInText: return "import_no_recipe_in_text"
        case .ImportNoRecipeInFile: return "import_no_recipe_in_file"
        case .ImportNoRecipeThere: return "import_no_recipe_there"
        case .ImportSiteUnreachable: return "import_site_unreachable"
        case .ImportPhotosTooLarge: return "import_photos_too_large"
        case .ImportTooLarge: return "import_too_large"
        case .ImportNotAllowed: return "import_not_allowed"
        case .ImportUnsupported: return "import_unsupported"
        case .ImportLost: return "import_lost"
        case .ImportServerUnreachable: return "import_server_unreachable"
        case .ImportServerSaid: return "import_server_said"
        case .ImportFailed: return "import_failed"
        case .ImportSending: return "import_sending"
        case .ImportReconnecting: return "import_reconnecting"
        case .ImportFinishing: return "import_finishing"
        case .ShowingCategory: return "showing_category"
        case .ShowingTagged: return "showing_tagged"
        case .LeftCookbook: return "left_cookbook"
        case .FilterAnyTime: return "filter_any_time"
        case .FilterWithin15Minutes: return "filter_within_15_minutes"
        case .FilterWithin30Minutes: return "filter_within_30_minutes"
        case .FilterWithinAnHour: return "filter_within_an_hour"
        case .FilterOverAnHour: return "filter_over_an_hour"
        case .FilterAnyRating: return "filter_any_rating"
        case .FilterThreeStars: return "filter_three_stars"
        case .FilterFourStars: return "filter_four_stars"
        case .FilterFiveStars: return "filter_five_stars"
        case .FilterNeverMade: return "filter_never_made"
        case .FilterNotInTheLastMonth: return "filter_not_in_the_last_month"
        case .FilterCategories: return "filter_categories"
        case .FilterIngredients: return "filter_ingredients"
        case .FilterTags: return "filter_tags"
        case .FilterTools: return "filter_tools"
        case .FilterCategoryOne: return "filter_category_one"
        case .FilterIngredientOne: return "filter_ingredient_one"
        case .FilterTagOne: return "filter_tag_one"
        case .FilterToolOne: return "filter_tool_one"
        case .FilterIngredientsHint: return "filter_ingredients_hint"
        case .FilterToolsHint: return "filter_tools_hint"
        case .SortDateAdded: return "sort_date_added"
        case .SortName: return "sort_name"
        case .SortRating: return "sort_rating"
        case .SortTotalTime: return "sort_total_time"
        case .SortLastMade: return "sort_last_made"
        case .SortLastEdited: return "sort_last_edited"
        case .SortRandom: return "sort_random"
        case .SortNewestFirst: return "sort_newest_first"
        case .SortOldestFirst: return "sort_oldest_first"
        case .SortAToZ: return "sort_a_to_z"
        case .SortZToA: return "sort_z_to_a"
        case .SortHighestFirst: return "sort_highest_first"
        case .SortLowestFirst: return "sort_lowest_first"
        case .SortQuickestFirst: return "sort_quickest_first"
        case .SortLongestFirst: return "sort_longest_first"
        case .SortLongestAgo: return "sort_longest_ago"
        case .SortMostRecent: return "sort_most_recent"
        case .SortRecentlyEdited: return "sort_recently_edited"
        case .SortLeastRecent: return "sort_least_recent"
        case .SortShuffled: return "sort_shuffled"
        case .SortMadeMostRecently: return "sort_made_most_recently"
        case .SortLongestSinceMade: return "sort_longest_since_made"
        case .ShortcutFavorites: return "shortcut_favorites"
        case .ShortcutNotLately: return "shortcut_not_lately"
        case .ShortcutWhyPinned: return "shortcut_why_pinned"
        case .ShortcutWhyStarter: return "shortcut_why_starter"
        case .ShortcutWhyLearned: return "shortcut_why_learned"
        case .ShortcutGoesAway: return "shortcut_goes_away"
        case .ShortcutPinned: return "shortcut_pinned"
        case .ShortcutStarter: return "shortcut_starter"
        case .ShortcutLearned: return "shortcut_learned"
        case .FilterRemove: return "filter_remove"
        case .FilterRemoveAddedBy: return "filter_remove_added_by"
        case .FilterMatchAny: return "filter_match_any"
        case .FilterShowRecipes: return "filter_show_recipes"
        case .FilterNoRecipesMatch: return "filter_no_recipes_match"
        case .SummaryRecipes: return "summary_recipes"
        case .SummaryCategoryRecipes: return "summary_category_recipes"
        case .SummaryFavoriteRecipes: return "summary_favorite_recipes"
        case .SummaryFavoriteCategoryRecipes: return "summary_favorite_category_recipes"
        case .SummaryWith: return "summary_with"
        case .SummaryTagged: return "summary_tagged"
        case .SummaryUsing: return "summary_using"
        case .SummaryOverAnHour: return "summary_over_an_hour"
        case .SummaryWithinAnHour: return "summary_within_an_hour"
        case .SummaryWithinMinutes: return "summary_within_minutes"
        case .SummaryRatedFive: return "summary_rated_five"
        case .SummaryRatedAtLeast: return "summary_rated_at_least"
        case .SummaryNeverMade: return "summary_never_made"
        case .SummaryNotMadeLately: return "summary_not_made_lately"
        case .SummaryAddedBy: return "summary_added_by"
        case .SummaryPlain: return "summary_plain"
        case .SummaryDetailed: return "summary_detailed"
        case .MadeToday: return "made_today"
        case .MadeYesterday: return "made_yesterday"
        case .RecipeTabOverview: return "recipe_tab_overview"
        case .RecipeTabIngredients: return "recipe_tab_ingredients"
        case .RecipeTabInstructions: return "recipe_tab_instructions"
        case .RecipeTabNotes: return "recipe_tab_notes"
        case .RecipeTabNutrition: return "recipe_tab_nutrition"
        case .RecipeServing: return "recipe_serving"
        case .RecipeServings: return "recipe_servings"
        case .RecipeStepNumber: return "recipe_step_number"
        case .JustNow: return "just_now"
        case .NutritionCalories: return "nutrition_calories"
        case .NutritionCarbohydrates: return "nutrition_carbohydrates"
        case .NutritionCholesterol: return "nutrition_cholesterol"
        case .NutritionFat: return "nutrition_fat"
        case .NutritionFiber: return "nutrition_fiber"
        case .NutritionProtein: return "nutrition_protein"
        case .NutritionSaturatedFat: return "nutrition_saturated_fat"
        case .NutritionSodium: return "nutrition_sodium"
        case .NutritionSugar: return "nutrition_sugar"
        case .NutritionTransFat: return "nutrition_trans_fat"
        case .NutritionUnsaturatedFat: return "nutrition_unsaturated_fat"
        case .NutritionGrams: return "nutrition_grams"
        case .NutritionMilligrams: return "nutrition_milligrams"
        case .NutritionGramsShort: return "nutrition_grams_short"
        case .NutritionMilligramsShort: return "nutrition_milligrams_short"
        case .ShareTextIngredients: return "share_text_ingredients"
        case .ShareTextSteps: return "share_text_steps"
        case .ShareTextOriginal: return "share_text_original"
        case .ShareLinkCreatedToday: return "share_link_created_today"
        case .ShareLinkCreatedOn: return "share_link_created_on"
        case .PrintServes: return "print_serves"
        case .PrintPrep: return "print_prep"
        case .PrintCook: return "print_cook"
        case .PrintTotal: return "print_total"
        case .DurationMinutes: return "duration_minutes"
        case .DurationHours: return "duration_hours"
        case .DurationHoursMinutes: return "duration_hours_minutes"
        case .DurationSeconds: return "duration_seconds"
        case .DurationMinutesSeconds: return "duration_minutes_seconds"
        case .TimerDefaultName: return "timer_default_name"
        case .TimerFinishedTitle: return "timer_finished_title"
        case .MealBreakfastInline: return "meal_breakfast_inline"
        case .MealLunchInline: return "meal_lunch_inline"
        case .MealDinnerInline: return "meal_dinner_inline"
        case .MealSideInline: return "meal_side_inline"
        case .MealSnackInline: return "meal_snack_inline"
        case .MealDrinkInline: return "meal_drink_inline"
        case .MealDessertInline: return "meal_dessert_inline"
        case .TodayInline: return "today_inline"
        case .CartItemFor: return "cart_item_for"
        case .ReminderEmptyBreakfastTitle: return "reminder_empty_breakfast_title"
        case .ReminderEmptyLunchTitle: return "reminder_empty_lunch_title"
        case .ReminderEmptyDinnerTitle: return "reminder_empty_dinner_title"
        case .ReminderEmptyBreakfastBody: return "reminder_empty_breakfast_body"
        case .ReminderEmptyLunchBody: return "reminder_empty_lunch_body"
        case .ReminderEmptyDinnerBody: return "reminder_empty_dinner_body"
        case .ReminderBreakfastTitle: return "reminder_breakfast_title"
        case .ReminderLunchTitle: return "reminder_lunch_title"
        case .ReminderDinnerTitle: return "reminder_dinner_title"
        case .ReminderMoreMeals: return "reminder_more_meals"
        case .ReminderReadyIn: return "reminder_ready_in"
        case .ReminderServes: return "reminder_serves"
        case .ReminderAlsoPlanned: return "reminder_also_planned"
        case .ReminderPlannedBreakfast: return "reminder_planned_breakfast"
        case .ReminderPlannedLunch: return "reminder_planned_lunch"
        case .ReminderPlannedDinner: return "reminder_planned_dinner"
        case .ReminderCookTitle: return "reminder_cook_title"
        case .ReminderCookBody: return "reminder_cook_body"
        case .ReminderPlanTitle: return "reminder_plan_title"
        case .ReminderPlanEmpty: return "reminder_plan_empty"
        case .ReminderPlanFull: return "reminder_plan_full"
        case .ReminderPlanSoFar: return "reminder_plan_so_far"
        case .ProfileErrorServer: return "profile_error_server"
        case .ProfileErrorNoConnection: return "profile_error_no_connection"
        case .ProfileErrorTimedOut: return "profile_error_timed_out"
        case .ProfileErrorSignedOut: return "profile_error_signed_out"
        case .ProfileErrorUnexpected: return "profile_error_unexpected"
        case .SingleSignOn: return "single_sign_on"
        case .LicenseUsedForIcons: return "license_used_for_icons"
        case .LicenseUsedForBodyText: return "license_used_for_body_text"
        case .LicenseUsedForHeadings: return "license_used_for_headings"
        }
    }
}

private extension PluralKey {
    /// `NSLocalizedString` keeps the plural rules for `String(format:)` to pick from.
    var localizedFormat: String {
        switch self {
        case .RecipeCount: return NSLocalizedString("recipe_count", comment: "")
        case .CategoryCount: return NSLocalizedString("category_count", comment: "")
        case .IngredientCount: return NSLocalizedString("ingredient_count", comment: "")
        case .TagCount: return NSLocalizedString("tag_count", comment: "")
        case .ToolCount: return NSLocalizedString("tool_count", comment: "")
        case .ShowRecipeCount: return NSLocalizedString("show_recipe_count", comment: "")
        case .MadeDaysAgo: return NSLocalizedString("made_days_ago", comment: "")
        case .MadeWeeksAgo: return NSLocalizedString("made_weeks_ago", comment: "")
        case .MadeMonthsAgo: return NSLocalizedString("made_months_ago", comment: "")
        case .MinutesAgo: return NSLocalizedString("minutes_ago", comment: "")
        case .HoursAgo: return NSLocalizedString("hours_ago", comment: "")
        case .DaysAgo: return NSLocalizedString("days_ago", comment: "")
        case .WeeksAgo: return NSLocalizedString("weeks_ago", comment: "")
        }
    }
}

extension UiText {
    /// Resolves this `UiText` against `Localizable.xcstrings`, mirroring the Compose-side
    /// `UiText.asString()` in core/presentation/UiTextResolver.kt.
    var localized: String {
        switch self.sealedType() {
        case .dynamic(let dynamicBox):
            let dynamic = dynamicBox.value
            return dynamic.text
        case .resource(let resourceBox):
            let resource = resourceBox.value
            let format = String(localized: resource.key.localizationKey)
            return resource.args.isEmpty ? format : String(format: format, arguments: resource.args.map(\.localized))
        case .plural(let pluralBox):
            let plural = pluralBox.value
            return String(format: plural.key.localizedFormat, locale: .current, Int(plural.count))
        case .joined(let joinedBox):
            let joined = joinedBox.value
            return joined.parts.map(\.localized).joined(separator: joined.separator)
        }
    }
}
