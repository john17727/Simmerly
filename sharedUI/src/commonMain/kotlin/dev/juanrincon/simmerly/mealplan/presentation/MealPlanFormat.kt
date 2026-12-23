package dev.juanrincon.simmerly.mealplan.presentation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import dev.juanrincon.simmerly.core.presentation.monthDayLabel
import dev.juanrincon.simmerly.mealplan.domain.MealType
import dev.juanrincon.simmerly.mealplan.presentation.orbit.PlannedMeta
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.common_servings
import simmerly.shared.generated.resources.meal_plan_breakfast
import simmerly.shared.generated.resources.meal_plan_dessert
import simmerly.shared.generated.resources.meal_plan_dinner
import simmerly.shared.generated.resources.meal_plan_drink
import simmerly.shared.generated.resources.meal_plan_lunch
import simmerly.shared.generated.resources.meal_plan_not_planned_yet
import simmerly.shared.generated.resources.meal_plan_planned
import simmerly.shared.generated.resources.meal_plan_planned_this_week
import simmerly.shared.generated.resources.meal_plan_side
import simmerly.shared.generated.resources.meal_plan_snack
import kotlin.math.abs
import kotlin.math.roundToInt

val MealType.labelRes: StringResource
    get() = when (this) {
        MealType.Breakfast -> Res.string.meal_plan_breakfast
        MealType.Lunch -> Res.string.meal_plan_lunch
        MealType.Dinner -> Res.string.meal_plan_dinner
        MealType.Side -> Res.string.meal_plan_side
        MealType.Snack -> Res.string.meal_plan_snack
        MealType.Drink -> Res.string.meal_plan_drink
        MealType.Dessert -> Res.string.meal_plan_dessert
    }

@Composable
fun MealType.label(): String = stringResource(labelRes)

fun MealType.icon(): ImageVector = when (this) {
    MealType.Breakfast -> Icons.Rounded.FreeBreakfast
    MealType.Lunch -> Icons.Rounded.LunchDining
    MealType.Dinner -> Icons.Rounded.DinnerDining
    MealType.Side -> Icons.Rounded.RiceBowl
    MealType.Snack -> Icons.Rounded.Cookie
    MealType.Drink -> Icons.Rounded.LocalDrink
    MealType.Dessert -> Icons.Rounded.Cake
}

/** "4" / "2.5": one decimal at most, and none for a whole number. */
fun formatServings(servings: Double): String {
    val rounded = (servings * 10).roundToInt() / 10.0
    return if (abs(rounded - rounded.roundToInt()) < 0.001) rounded.roundToInt().toString() else rounded.toString()
}

/** "4 servings" / "1 serving" / "2.5 servings". */
@Composable
fun servingsLabel(servings: Double): String {
    val text = formatServings(servings)
    // Plural rules only take whole numbers, so a fraction counts as many.
    return pluralStringResource(Res.plurals.common_servings, if (text == "1") 1 else 2, text)
}

@Composable
fun PlannedMeta.label(): String = when (this) {
    PlannedMeta.NotPlanned -> stringResource(Res.string.meal_plan_not_planned_yet)
    PlannedMeta.ThisWeek -> stringResource(Res.string.meal_plan_planned_this_week)
    is PlannedMeta.On -> stringResource(Res.string.meal_plan_planned, date.monthDayLabel())
}
