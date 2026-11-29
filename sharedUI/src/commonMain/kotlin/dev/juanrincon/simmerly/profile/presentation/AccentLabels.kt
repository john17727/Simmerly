package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.runtime.Composable
import dev.juanrincon.simmerly.settings.domain.AccentColor
import dev.juanrincon.simmerly.settings.domain.RecipeTextSize
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.*

@Composable
fun AccentColor.label(): String = stringResource(
    when (this) {
        AccentColor.Coral -> Res.string.profile_accent_coral
        AccentColor.Sage -> Res.string.profile_accent_sage
        AccentColor.Ocean -> Res.string.profile_accent_ocean
        AccentColor.Plum -> Res.string.profile_accent_plum
        AccentColor.Saffron -> Res.string.profile_accent_saffron
    }
)

@Composable
fun RecipeTextSize.label(): String = stringResource(
    when (this) {
        RecipeTextSize.Small -> Res.string.profile_text_size_small
        RecipeTextSize.Default -> Res.string.profile_text_size_default
        RecipeTextSize.Large -> Res.string.profile_text_size_large
        RecipeTextSize.ExtraLarge -> Res.string.profile_text_size_extra_large
    }
)
