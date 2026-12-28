package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.item_added_to_list
import opensimmer.shared.generated.resources.items_added_to_list
import opensimmer.shared.generated.resources.list_created_with_item
import opensimmer.shared.generated.resources.list_created_with_items
import opensimmer.shared.generated.resources.login_failed
import opensimmer.shared.generated.resources.meal_plan
import opensimmer.shared.generated.resources.meal_plan_load_failed
import opensimmer.shared.generated.resources.meal_plan_moved
import opensimmer.shared.generated.resources.meal_plan_removed
import opensimmer.shared.generated.resources.meal_plan_save_failed
import opensimmer.shared.generated.resources.profile
import opensimmer.shared.generated.resources.recipes
import opensimmer.shared.generated.resources.shopping_list
import opensimmer.shared.generated.resources.shopping_list_load_failed
import opensimmer.shared.generated.resources.recipe_delete_failed
import opensimmer.shared.generated.resources.recipe_made_today
import opensimmer.shared.generated.resources.comment_post_failed
import opensimmer.shared.generated.resources.cook_save_failed
import opensimmer.shared.generated.resources.showing_category
import opensimmer.shared.generated.resources.showing_tagged
import opensimmer.shared.generated.resources.left_cookbook
import opensimmer.shared.generated.resources.recipe_made_failed
import opensimmer.shared.generated.resources.recipe_made_undo_failed
import opensimmer.shared.generated.resources.recipe_duplicate_offline
import opensimmer.shared.generated.resources.shopping_list_update_failed
import opensimmer.shared.generated.resources.something_went_wrong
import opensimmer.shared.generated.resources.sso_failed
import opensimmer.shared.generated.resources.timeline_delete_failed
import opensimmer.shared.generated.resources.timeline_load_failed
import opensimmer.shared.generated.resources.timeline_save_failed
import opensimmer.shared.generated.resources.unreachable_server_address
import opensimmer.shared.generated.resources.list_and
import opensimmer.shared.generated.resources.list_or
import opensimmer.shared.generated.resources.substitution_option
import opensimmer.shared.generated.resources.cookbook_public
import opensimmer.shared.generated.resources.cookbook_other_household
import opensimmer.shared.generated.resources.cookbook_set_up_in_mealie
import opensimmer.shared.generated.resources.cookbook_counting
import opensimmer.shared.generated.resources.cookbook_would_hold
import opensimmer.shared.generated.resources.cookbook_would_hold_now
import opensimmer.shared.generated.resources.import_no_recipe_in_photos
import opensimmer.shared.generated.resources.import_no_recipe_in_text
import opensimmer.shared.generated.resources.import_no_recipe_in_file
import opensimmer.shared.generated.resources.import_no_recipe_there
import opensimmer.shared.generated.resources.import_site_unreachable
import opensimmer.shared.generated.resources.import_photos_too_large
import opensimmer.shared.generated.resources.import_too_large
import opensimmer.shared.generated.resources.import_not_allowed
import opensimmer.shared.generated.resources.import_unsupported
import opensimmer.shared.generated.resources.import_lost
import opensimmer.shared.generated.resources.import_server_unreachable
import opensimmer.shared.generated.resources.import_server_said
import opensimmer.shared.generated.resources.import_failed
import opensimmer.shared.generated.resources.import_sending
import opensimmer.shared.generated.resources.import_reconnecting
import opensimmer.shared.generated.resources.import_finishing
import opensimmer.shared.generated.resources.filter_any_time
import opensimmer.shared.generated.resources.filter_within_15_minutes
import opensimmer.shared.generated.resources.filter_within_30_minutes
import opensimmer.shared.generated.resources.filter_within_an_hour
import opensimmer.shared.generated.resources.filter_over_an_hour
import opensimmer.shared.generated.resources.filter_any_rating
import opensimmer.shared.generated.resources.filter_three_stars
import opensimmer.shared.generated.resources.filter_four_stars
import opensimmer.shared.generated.resources.filter_five_stars
import opensimmer.shared.generated.resources.filter_never_made
import opensimmer.shared.generated.resources.filter_not_in_the_last_month
import opensimmer.shared.generated.resources.filter_categories
import opensimmer.shared.generated.resources.filter_ingredients
import opensimmer.shared.generated.resources.filter_tags
import opensimmer.shared.generated.resources.filter_tools
import opensimmer.shared.generated.resources.filter_category_one
import opensimmer.shared.generated.resources.filter_ingredient_one
import opensimmer.shared.generated.resources.filter_tag_one
import opensimmer.shared.generated.resources.filter_tool_one
import opensimmer.shared.generated.resources.filter_ingredients_hint
import opensimmer.shared.generated.resources.filter_tools_hint
import opensimmer.shared.generated.resources.sort_date_added
import opensimmer.shared.generated.resources.sort_name
import opensimmer.shared.generated.resources.sort_rating
import opensimmer.shared.generated.resources.sort_total_time
import opensimmer.shared.generated.resources.sort_last_made
import opensimmer.shared.generated.resources.sort_last_edited
import opensimmer.shared.generated.resources.sort_random
import opensimmer.shared.generated.resources.sort_newest_first
import opensimmer.shared.generated.resources.sort_oldest_first
import opensimmer.shared.generated.resources.sort_a_to_z
import opensimmer.shared.generated.resources.sort_z_to_a
import opensimmer.shared.generated.resources.sort_highest_first
import opensimmer.shared.generated.resources.sort_lowest_first
import opensimmer.shared.generated.resources.sort_quickest_first
import opensimmer.shared.generated.resources.sort_longest_first
import opensimmer.shared.generated.resources.sort_longest_ago
import opensimmer.shared.generated.resources.sort_most_recent
import opensimmer.shared.generated.resources.sort_recently_edited
import opensimmer.shared.generated.resources.sort_least_recent
import opensimmer.shared.generated.resources.sort_shuffled
import opensimmer.shared.generated.resources.sort_made_most_recently
import opensimmer.shared.generated.resources.sort_longest_since_made
import opensimmer.shared.generated.resources.shortcut_favorites
import opensimmer.shared.generated.resources.shortcut_not_lately
import opensimmer.shared.generated.resources.shortcut_why_pinned
import opensimmer.shared.generated.resources.shortcut_why_starter
import opensimmer.shared.generated.resources.shortcut_why_learned
import opensimmer.shared.generated.resources.shortcut_goes_away
import opensimmer.shared.generated.resources.shortcut_pinned
import opensimmer.shared.generated.resources.shortcut_starter
import opensimmer.shared.generated.resources.shortcut_learned
import opensimmer.shared.generated.resources.filter_remove
import opensimmer.shared.generated.resources.filter_added_by_person
import opensimmer.shared.generated.resources.filter_remove_added_by
import opensimmer.shared.generated.resources.filter_match_any
import opensimmer.shared.generated.resources.filter_show_recipes
import opensimmer.shared.generated.resources.filter_no_recipes_match
import opensimmer.shared.generated.resources.summary_recipes
import opensimmer.shared.generated.resources.summary_category_recipes
import opensimmer.shared.generated.resources.summary_favorite_recipes
import opensimmer.shared.generated.resources.summary_favorite_category_recipes
import opensimmer.shared.generated.resources.summary_with
import opensimmer.shared.generated.resources.summary_tagged
import opensimmer.shared.generated.resources.summary_using
import opensimmer.shared.generated.resources.summary_over_an_hour
import opensimmer.shared.generated.resources.summary_within_an_hour
import opensimmer.shared.generated.resources.summary_within_minutes
import opensimmer.shared.generated.resources.summary_rated_five
import opensimmer.shared.generated.resources.summary_rated_at_least
import opensimmer.shared.generated.resources.summary_never_made
import opensimmer.shared.generated.resources.summary_not_made_lately
import opensimmer.shared.generated.resources.summary_added_by
import opensimmer.shared.generated.resources.summary_plain
import opensimmer.shared.generated.resources.summary_detailed
import opensimmer.shared.generated.resources.made_today
import opensimmer.shared.generated.resources.made_yesterday
import opensimmer.shared.generated.resources.recipe_tab_overview
import opensimmer.shared.generated.resources.recipe_tab_ingredients
import opensimmer.shared.generated.resources.recipe_tab_instructions
import opensimmer.shared.generated.resources.recipe_tab_notes
import opensimmer.shared.generated.resources.recipe_tab_nutrition
import opensimmer.shared.generated.resources.recipe_serving
import opensimmer.shared.generated.resources.recipe_servings
import opensimmer.shared.generated.resources.recipe_step_number
import opensimmer.shared.generated.resources.just_now
import opensimmer.shared.generated.resources.nutrition_calories
import opensimmer.shared.generated.resources.nutrition_carbohydrates
import opensimmer.shared.generated.resources.nutrition_cholesterol
import opensimmer.shared.generated.resources.nutrition_fat
import opensimmer.shared.generated.resources.nutrition_fiber
import opensimmer.shared.generated.resources.nutrition_protein
import opensimmer.shared.generated.resources.nutrition_saturated_fat
import opensimmer.shared.generated.resources.nutrition_sodium
import opensimmer.shared.generated.resources.nutrition_sugar
import opensimmer.shared.generated.resources.nutrition_trans_fat
import opensimmer.shared.generated.resources.nutrition_unsaturated_fat
import opensimmer.shared.generated.resources.nutrition_grams
import opensimmer.shared.generated.resources.nutrition_milligrams
import opensimmer.shared.generated.resources.nutrition_grams_short
import opensimmer.shared.generated.resources.nutrition_milligrams_short
import opensimmer.shared.generated.resources.share_text_ingredients
import opensimmer.shared.generated.resources.share_text_steps
import opensimmer.shared.generated.resources.share_text_original
import opensimmer.shared.generated.resources.share_link_created_today
import opensimmer.shared.generated.resources.share_link_created_on
import opensimmer.shared.generated.resources.print_serves
import opensimmer.shared.generated.resources.print_prep
import opensimmer.shared.generated.resources.print_cook
import opensimmer.shared.generated.resources.print_total
import opensimmer.shared.generated.resources.duration_minutes
import opensimmer.shared.generated.resources.duration_hours
import opensimmer.shared.generated.resources.duration_hours_minutes
import opensimmer.shared.generated.resources.duration_seconds
import opensimmer.shared.generated.resources.duration_minutes_seconds
import opensimmer.shared.generated.resources.timer_default_name
import opensimmer.shared.generated.resources.timer_finished_title
import opensimmer.shared.generated.resources.meal_breakfast_inline
import opensimmer.shared.generated.resources.meal_lunch_inline
import opensimmer.shared.generated.resources.meal_dinner_inline
import opensimmer.shared.generated.resources.meal_side_inline
import opensimmer.shared.generated.resources.meal_snack_inline
import opensimmer.shared.generated.resources.meal_drink_inline
import opensimmer.shared.generated.resources.meal_dessert_inline
import opensimmer.shared.generated.resources.today_inline
import opensimmer.shared.generated.resources.cart_item_for
import opensimmer.shared.generated.resources.reminder_empty_breakfast_title
import opensimmer.shared.generated.resources.reminder_empty_lunch_title
import opensimmer.shared.generated.resources.reminder_empty_dinner_title
import opensimmer.shared.generated.resources.reminder_empty_breakfast_body
import opensimmer.shared.generated.resources.reminder_empty_lunch_body
import opensimmer.shared.generated.resources.reminder_empty_dinner_body
import opensimmer.shared.generated.resources.reminder_breakfast_title
import opensimmer.shared.generated.resources.reminder_lunch_title
import opensimmer.shared.generated.resources.reminder_dinner_title
import opensimmer.shared.generated.resources.reminder_more_meals
import opensimmer.shared.generated.resources.reminder_ready_in
import opensimmer.shared.generated.resources.reminder_serves
import opensimmer.shared.generated.resources.reminder_also_planned
import opensimmer.shared.generated.resources.reminder_planned_breakfast
import opensimmer.shared.generated.resources.reminder_planned_lunch
import opensimmer.shared.generated.resources.reminder_planned_dinner
import opensimmer.shared.generated.resources.reminder_cook_title
import opensimmer.shared.generated.resources.reminder_cook_body
import opensimmer.shared.generated.resources.reminder_plan_title
import opensimmer.shared.generated.resources.reminder_plan_empty
import opensimmer.shared.generated.resources.reminder_plan_full
import opensimmer.shared.generated.resources.reminder_plan_so_far
import opensimmer.shared.generated.resources.profile_error_server
import opensimmer.shared.generated.resources.profile_error_no_connection
import opensimmer.shared.generated.resources.profile_error_timed_out
import opensimmer.shared.generated.resources.profile_error_signed_out
import opensimmer.shared.generated.resources.profile_error_unexpected
import opensimmer.shared.generated.resources.single_sign_on
import opensimmer.shared.generated.resources.license_used_for_icons
import opensimmer.shared.generated.resources.license_used_for_body_text
import opensimmer.shared.generated.resources.license_used_for_headings
import opensimmer.shared.generated.resources.recipe_count
import opensimmer.shared.generated.resources.category_count
import opensimmer.shared.generated.resources.ingredient_count
import opensimmer.shared.generated.resources.tag_count
import opensimmer.shared.generated.resources.tool_count
import opensimmer.shared.generated.resources.show_recipe_count
import opensimmer.shared.generated.resources.made_days_ago
import opensimmer.shared.generated.resources.made_weeks_ago
import opensimmer.shared.generated.resources.made_months_ago
import opensimmer.shared.generated.resources.minutes_ago
import opensimmer.shared.generated.resources.hours_ago
import opensimmer.shared.generated.resources.days_ago
import opensimmer.shared.generated.resources.weeks_ago

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Dynamic -> text
    is UiText.Resource -> stringResource(key.toStringResource(), *args.map { it.asString() }.toTypedArray())
    is UiText.Plural -> pluralStringResource(key.toPluralResource(), count, count)
    is UiText.Joined -> parts.map { it.asString() }.joinToString(separator)
}

suspend fun UiText.asStringSuspend(): String = when (this) {
    is UiText.Dynamic -> text
    is UiText.Resource -> getString(key.toStringResource(), *args.map { it.asStringSuspend() }.toTypedArray())
    is UiText.Plural -> getPluralString(key.toPluralResource(), count, count)
    is UiText.Joined -> parts.map { it.asStringSuspend() }.joinToString(separator)
}

private fun StringKey.toStringResource(): StringResource = when (this) {
    StringKey.LoginFailed -> Res.string.login_failed
    StringKey.SomethingWentWrong -> Res.string.something_went_wrong
    StringKey.UnreachableServerAddress -> Res.string.unreachable_server_address
    StringKey.SsoFailed -> Res.string.sso_failed
    StringKey.Recipes -> Res.string.recipes
    StringKey.MealPlan -> Res.string.meal_plan
    StringKey.ShoppingList -> Res.string.shopping_list
    StringKey.Profile -> Res.string.profile
    StringKey.ShoppingListLoadFailed -> Res.string.shopping_list_load_failed
    StringKey.RecipeDeleteFailed -> Res.string.recipe_delete_failed
    StringKey.RecipeMadeToday -> Res.string.recipe_made_today
    StringKey.RecipeMadeFailed -> Res.string.recipe_made_failed
    StringKey.CommentPostFailed -> Res.string.comment_post_failed
    StringKey.CookSaveFailed -> Res.string.cook_save_failed
    StringKey.ShowingCategory -> Res.string.showing_category
    StringKey.ShowingTagged -> Res.string.showing_tagged
    StringKey.LeftCookbook -> Res.string.left_cookbook
    StringKey.RecipeMadeUndoFailed -> Res.string.recipe_made_undo_failed
    StringKey.RecipeDuplicateOffline -> Res.string.recipe_duplicate_offline
    StringKey.TimelineLoadFailed -> Res.string.timeline_load_failed
    StringKey.TimelineSaveFailed -> Res.string.timeline_save_failed
    StringKey.TimelineDeleteFailed -> Res.string.timeline_delete_failed
    StringKey.MealPlanLoadFailed -> Res.string.meal_plan_load_failed
    StringKey.MealPlanSaveFailed -> Res.string.meal_plan_save_failed
    StringKey.MealPlanRemoved -> Res.string.meal_plan_removed
    StringKey.MealPlanMoved -> Res.string.meal_plan_moved
    StringKey.ShoppingListUpdateFailed -> Res.string.shopping_list_update_failed
    StringKey.ItemAddedToList -> Res.string.item_added_to_list
    StringKey.ItemsAddedToList -> Res.string.items_added_to_list
    StringKey.ListCreatedWithItem -> Res.string.list_created_with_item
    StringKey.ListCreatedWithItems -> Res.string.list_created_with_items
    StringKey.ListAnd -> Res.string.list_and
    StringKey.ListOr -> Res.string.list_or
    StringKey.SubstitutionOption -> Res.string.substitution_option
    StringKey.CookbookPublic -> Res.string.cookbook_public
    StringKey.CookbookOtherHousehold -> Res.string.cookbook_other_household
    StringKey.CookbookSetUpInMealie -> Res.string.cookbook_set_up_in_mealie
    StringKey.CookbookCounting -> Res.string.cookbook_counting
    StringKey.CookbookWouldHold -> Res.string.cookbook_would_hold
    StringKey.CookbookWouldHoldNow -> Res.string.cookbook_would_hold_now
    StringKey.ImportNoRecipeInPhotos -> Res.string.import_no_recipe_in_photos
    StringKey.ImportNoRecipeInText -> Res.string.import_no_recipe_in_text
    StringKey.ImportNoRecipeInFile -> Res.string.import_no_recipe_in_file
    StringKey.ImportNoRecipeThere -> Res.string.import_no_recipe_there
    StringKey.ImportSiteUnreachable -> Res.string.import_site_unreachable
    StringKey.ImportPhotosTooLarge -> Res.string.import_photos_too_large
    StringKey.ImportTooLarge -> Res.string.import_too_large
    StringKey.ImportNotAllowed -> Res.string.import_not_allowed
    StringKey.ImportUnsupported -> Res.string.import_unsupported
    StringKey.ImportLost -> Res.string.import_lost
    StringKey.ImportServerUnreachable -> Res.string.import_server_unreachable
    StringKey.ImportServerSaid -> Res.string.import_server_said
    StringKey.ImportFailed -> Res.string.import_failed
    StringKey.ImportSending -> Res.string.import_sending
    StringKey.ImportReconnecting -> Res.string.import_reconnecting
    StringKey.ImportFinishing -> Res.string.import_finishing
    StringKey.FilterAnyTime -> Res.string.filter_any_time
    StringKey.FilterWithin15Minutes -> Res.string.filter_within_15_minutes
    StringKey.FilterWithin30Minutes -> Res.string.filter_within_30_minutes
    StringKey.FilterWithinAnHour -> Res.string.filter_within_an_hour
    StringKey.FilterOverAnHour -> Res.string.filter_over_an_hour
    StringKey.FilterAnyRating -> Res.string.filter_any_rating
    StringKey.FilterThreeStars -> Res.string.filter_three_stars
    StringKey.FilterFourStars -> Res.string.filter_four_stars
    StringKey.FilterFiveStars -> Res.string.filter_five_stars
    StringKey.FilterNeverMade -> Res.string.filter_never_made
    StringKey.FilterNotInTheLastMonth -> Res.string.filter_not_in_the_last_month
    StringKey.FilterCategories -> Res.string.filter_categories
    StringKey.FilterIngredients -> Res.string.filter_ingredients
    StringKey.FilterTags -> Res.string.filter_tags
    StringKey.FilterTools -> Res.string.filter_tools
    StringKey.FilterCategoryOne -> Res.string.filter_category_one
    StringKey.FilterIngredientOne -> Res.string.filter_ingredient_one
    StringKey.FilterTagOne -> Res.string.filter_tag_one
    StringKey.FilterToolOne -> Res.string.filter_tool_one
    StringKey.FilterIngredientsHint -> Res.string.filter_ingredients_hint
    StringKey.FilterToolsHint -> Res.string.filter_tools_hint
    StringKey.SortDateAdded -> Res.string.sort_date_added
    StringKey.SortName -> Res.string.sort_name
    StringKey.SortRating -> Res.string.sort_rating
    StringKey.SortTotalTime -> Res.string.sort_total_time
    StringKey.SortLastMade -> Res.string.sort_last_made
    StringKey.SortLastEdited -> Res.string.sort_last_edited
    StringKey.SortRandom -> Res.string.sort_random
    StringKey.SortNewestFirst -> Res.string.sort_newest_first
    StringKey.SortOldestFirst -> Res.string.sort_oldest_first
    StringKey.SortAToZ -> Res.string.sort_a_to_z
    StringKey.SortZToA -> Res.string.sort_z_to_a
    StringKey.SortHighestFirst -> Res.string.sort_highest_first
    StringKey.SortLowestFirst -> Res.string.sort_lowest_first
    StringKey.SortQuickestFirst -> Res.string.sort_quickest_first
    StringKey.SortLongestFirst -> Res.string.sort_longest_first
    StringKey.SortLongestAgo -> Res.string.sort_longest_ago
    StringKey.SortMostRecent -> Res.string.sort_most_recent
    StringKey.SortRecentlyEdited -> Res.string.sort_recently_edited
    StringKey.SortLeastRecent -> Res.string.sort_least_recent
    StringKey.SortShuffled -> Res.string.sort_shuffled
    StringKey.SortMadeMostRecently -> Res.string.sort_made_most_recently
    StringKey.SortLongestSinceMade -> Res.string.sort_longest_since_made
    StringKey.ShortcutFavorites -> Res.string.shortcut_favorites
    StringKey.ShortcutNotLately -> Res.string.shortcut_not_lately
    StringKey.ShortcutWhyPinned -> Res.string.shortcut_why_pinned
    StringKey.ShortcutWhyStarter -> Res.string.shortcut_why_starter
    StringKey.ShortcutWhyLearned -> Res.string.shortcut_why_learned
    StringKey.ShortcutGoesAway -> Res.string.shortcut_goes_away
    StringKey.ShortcutPinned -> Res.string.shortcut_pinned
    StringKey.ShortcutStarter -> Res.string.shortcut_starter
    StringKey.ShortcutLearned -> Res.string.shortcut_learned
    StringKey.FilterRemove -> Res.string.filter_remove
    StringKey.FilterRemoveAddedBy -> Res.string.filter_remove_added_by
    StringKey.FilterAddedByPerson -> Res.string.filter_added_by_person
    StringKey.FilterMatchAny -> Res.string.filter_match_any
    StringKey.FilterShowRecipes -> Res.string.filter_show_recipes
    StringKey.FilterNoRecipesMatch -> Res.string.filter_no_recipes_match
    StringKey.SummaryRecipes -> Res.string.summary_recipes
    StringKey.SummaryCategoryRecipes -> Res.string.summary_category_recipes
    StringKey.SummaryFavoriteRecipes -> Res.string.summary_favorite_recipes
    StringKey.SummaryFavoriteCategoryRecipes -> Res.string.summary_favorite_category_recipes
    StringKey.SummaryWith -> Res.string.summary_with
    StringKey.SummaryTagged -> Res.string.summary_tagged
    StringKey.SummaryUsing -> Res.string.summary_using
    StringKey.SummaryOverAnHour -> Res.string.summary_over_an_hour
    StringKey.SummaryWithinAnHour -> Res.string.summary_within_an_hour
    StringKey.SummaryWithinMinutes -> Res.string.summary_within_minutes
    StringKey.SummaryRatedFive -> Res.string.summary_rated_five
    StringKey.SummaryRatedAtLeast -> Res.string.summary_rated_at_least
    StringKey.SummaryNeverMade -> Res.string.summary_never_made
    StringKey.SummaryNotMadeLately -> Res.string.summary_not_made_lately
    StringKey.SummaryAddedBy -> Res.string.summary_added_by
    StringKey.SummaryPlain -> Res.string.summary_plain
    StringKey.SummaryDetailed -> Res.string.summary_detailed
    StringKey.MadeToday -> Res.string.made_today
    StringKey.MadeYesterday -> Res.string.made_yesterday
    StringKey.RecipeTabOverview -> Res.string.recipe_tab_overview
    StringKey.RecipeTabIngredients -> Res.string.recipe_tab_ingredients
    StringKey.RecipeTabInstructions -> Res.string.recipe_tab_instructions
    StringKey.RecipeTabNotes -> Res.string.recipe_tab_notes
    StringKey.RecipeTabNutrition -> Res.string.recipe_tab_nutrition
    StringKey.RecipeServing -> Res.string.recipe_serving
    StringKey.RecipeServings -> Res.string.recipe_servings
    StringKey.RecipeStepNumber -> Res.string.recipe_step_number
    StringKey.JustNow -> Res.string.just_now
    StringKey.NutritionCalories -> Res.string.nutrition_calories
    StringKey.NutritionCarbohydrates -> Res.string.nutrition_carbohydrates
    StringKey.NutritionCholesterol -> Res.string.nutrition_cholesterol
    StringKey.NutritionFat -> Res.string.nutrition_fat
    StringKey.NutritionFiber -> Res.string.nutrition_fiber
    StringKey.NutritionProtein -> Res.string.nutrition_protein
    StringKey.NutritionSaturatedFat -> Res.string.nutrition_saturated_fat
    StringKey.NutritionSodium -> Res.string.nutrition_sodium
    StringKey.NutritionSugar -> Res.string.nutrition_sugar
    StringKey.NutritionTransFat -> Res.string.nutrition_trans_fat
    StringKey.NutritionUnsaturatedFat -> Res.string.nutrition_unsaturated_fat
    StringKey.NutritionGrams -> Res.string.nutrition_grams
    StringKey.NutritionMilligrams -> Res.string.nutrition_milligrams
    StringKey.NutritionGramsShort -> Res.string.nutrition_grams_short
    StringKey.NutritionMilligramsShort -> Res.string.nutrition_milligrams_short
    StringKey.ShareTextIngredients -> Res.string.share_text_ingredients
    StringKey.ShareTextSteps -> Res.string.share_text_steps
    StringKey.ShareTextOriginal -> Res.string.share_text_original
    StringKey.ShareLinkCreatedToday -> Res.string.share_link_created_today
    StringKey.ShareLinkCreatedOn -> Res.string.share_link_created_on
    StringKey.PrintServes -> Res.string.print_serves
    StringKey.PrintPrep -> Res.string.print_prep
    StringKey.PrintCook -> Res.string.print_cook
    StringKey.PrintTotal -> Res.string.print_total
    StringKey.DurationMinutes -> Res.string.duration_minutes
    StringKey.DurationHours -> Res.string.duration_hours
    StringKey.DurationHoursMinutes -> Res.string.duration_hours_minutes
    StringKey.DurationSeconds -> Res.string.duration_seconds
    StringKey.DurationMinutesSeconds -> Res.string.duration_minutes_seconds
    StringKey.TimerDefaultName -> Res.string.timer_default_name
    StringKey.TimerFinishedTitle -> Res.string.timer_finished_title
    StringKey.MealBreakfastInline -> Res.string.meal_breakfast_inline
    StringKey.MealLunchInline -> Res.string.meal_lunch_inline
    StringKey.MealDinnerInline -> Res.string.meal_dinner_inline
    StringKey.MealSideInline -> Res.string.meal_side_inline
    StringKey.MealSnackInline -> Res.string.meal_snack_inline
    StringKey.MealDrinkInline -> Res.string.meal_drink_inline
    StringKey.MealDessertInline -> Res.string.meal_dessert_inline
    StringKey.TodayInline -> Res.string.today_inline
    StringKey.CartItemFor -> Res.string.cart_item_for
    StringKey.ReminderEmptyBreakfastTitle -> Res.string.reminder_empty_breakfast_title
    StringKey.ReminderEmptyLunchTitle -> Res.string.reminder_empty_lunch_title
    StringKey.ReminderEmptyDinnerTitle -> Res.string.reminder_empty_dinner_title
    StringKey.ReminderEmptyBreakfastBody -> Res.string.reminder_empty_breakfast_body
    StringKey.ReminderEmptyLunchBody -> Res.string.reminder_empty_lunch_body
    StringKey.ReminderEmptyDinnerBody -> Res.string.reminder_empty_dinner_body
    StringKey.ReminderBreakfastTitle -> Res.string.reminder_breakfast_title
    StringKey.ReminderLunchTitle -> Res.string.reminder_lunch_title
    StringKey.ReminderDinnerTitle -> Res.string.reminder_dinner_title
    StringKey.ReminderMoreMeals -> Res.string.reminder_more_meals
    StringKey.ReminderReadyIn -> Res.string.reminder_ready_in
    StringKey.ReminderServes -> Res.string.reminder_serves
    StringKey.ReminderAlsoPlanned -> Res.string.reminder_also_planned
    StringKey.ReminderPlannedBreakfast -> Res.string.reminder_planned_breakfast
    StringKey.ReminderPlannedLunch -> Res.string.reminder_planned_lunch
    StringKey.ReminderPlannedDinner -> Res.string.reminder_planned_dinner
    StringKey.ReminderCookTitle -> Res.string.reminder_cook_title
    StringKey.ReminderCookBody -> Res.string.reminder_cook_body
    StringKey.ReminderPlanTitle -> Res.string.reminder_plan_title
    StringKey.ReminderPlanEmpty -> Res.string.reminder_plan_empty
    StringKey.ReminderPlanFull -> Res.string.reminder_plan_full
    StringKey.ReminderPlanSoFar -> Res.string.reminder_plan_so_far
    StringKey.ProfileErrorServer -> Res.string.profile_error_server
    StringKey.ProfileErrorNoConnection -> Res.string.profile_error_no_connection
    StringKey.ProfileErrorTimedOut -> Res.string.profile_error_timed_out
    StringKey.ProfileErrorSignedOut -> Res.string.profile_error_signed_out
    StringKey.ProfileErrorUnexpected -> Res.string.profile_error_unexpected
    StringKey.SingleSignOn -> Res.string.single_sign_on
    StringKey.LicenseUsedForIcons -> Res.string.license_used_for_icons
    StringKey.LicenseUsedForBodyText -> Res.string.license_used_for_body_text
    StringKey.LicenseUsedForHeadings -> Res.string.license_used_for_headings
}

private fun PluralKey.toPluralResource(): PluralStringResource = when (this) {
    PluralKey.RecipeCount -> Res.plurals.recipe_count
    PluralKey.CategoryCount -> Res.plurals.category_count
    PluralKey.IngredientCount -> Res.plurals.ingredient_count
    PluralKey.TagCount -> Res.plurals.tag_count
    PluralKey.ToolCount -> Res.plurals.tool_count
    PluralKey.ShowRecipeCount -> Res.plurals.show_recipe_count
    PluralKey.MadeDaysAgo -> Res.plurals.made_days_ago
    PluralKey.MadeWeeksAgo -> Res.plurals.made_weeks_ago
    PluralKey.MadeMonthsAgo -> Res.plurals.made_months_ago
    PluralKey.MinutesAgo -> Res.plurals.minutes_ago
    PluralKey.HoursAgo -> Res.plurals.hours_ago
    PluralKey.DaysAgo -> Res.plurals.days_ago
    PluralKey.WeeksAgo -> Res.plurals.weeks_ago
}
