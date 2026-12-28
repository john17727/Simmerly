package dev.juanrincon.opensimmer.recipes.presentation.print

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.LocalPlatformContext
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.rememberShareText
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.share.MainButton
import dev.juanrincon.opensimmer.recipes.print.hasPhoto
import dev.juanrincon.opensimmer.recipes.print.printDocument
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.theme.LocalAmountFormat
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.print_cancel
import opensimmer.shared.generated.resources.print_close
import opensimmer.shared.generated.resources.print_confirm
import opensimmer.shared.generated.resources.print_failed
import opensimmer.shared.generated.resources.print_next
import opensimmer.shared.generated.resources.print_next_desktop
import opensimmer.shared.generated.resources.print_page_count
import opensimmer.shared.generated.resources.print_photo
import opensimmer.shared.generated.resources.print_photo_help
import opensimmer.shared.generated.resources.print_photo_missing
import opensimmer.shared.generated.resources.print_preview_one
import opensimmer.shared.generated.resources.print_preview_two
import opensimmer.shared.generated.resources.print_title
import opensimmer.shared.generated.resources.recipe_amounts_note

/** The photo to print, which has to be loaded first. */
internal sealed interface PrintPhoto {
    data object Loading : PrintPhoto
    data object Missing : PrintPhoto
    data class Ready(val bitmap: ImageBitmap) : PrintPhoto
}

/**
 * Prints [recipe] with the servings set on its page. While [open], shows a preview with the photo
 * switch; a recipe without a photo has nothing to choose and goes straight to the system's dialog.
 * Stays in the composition while closed, since printing goes on after the preview is gone.
 */
@Composable
internal fun RecipePrint(recipe: RecipeDetailUi, open: Boolean, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val print = rememberPrintRecipe()
    if (!open) return
    val format = LocalAmountFormat.current
    val document = remember(recipe, format) { recipe.printDocument(format) }
    val plain = rememberPrintout(document, photo = null)
    fun start(printout: RecipePrintout) {
        onClose()
        scope.launch {
            if (!print(printout)) onMessage(getString(Res.string.print_failed))
        }
    }
    if (!recipe.hasPhoto) {
        LaunchedEffect(Unit) { start(plain) }
        return
    }

    val settings: SettingsRepository = koinInject()
    val withPhoto = settings.observe().collectAsState(DeviceSettings()).value.printPhoto
    val context = LocalPlatformContext.current
    val photo by produceState<PrintPhoto>(PrintPhoto.Loading, recipe.image) {
        value = loadPrintPhoto(context, recipe.image)?.let { PrintPhoto.Ready(it) } ?: PrintPhoto.Missing
    }
    val illustrated = (photo as? PrintPhoto.Ready)?.let { rememberPrintout(document, it.bitmap) }
    val printout = if (withPhoto) illustrated ?: plain else plain
    val content = PrintSheetState(
        recipe = recipe,
        printout = printout,
        withPhoto = withPhoto,
        photo = photo,
        onPhotoChange = { scope.launch { settings.setPrintPhoto(it) } },
        onPrint = { start(printout) },
    )
    if (isMediumWidthOrWider()) PrintDialog(content, onClose) else PrintSheet(content, onClose)
}

internal class PrintSheetState(
    val recipe: RecipeDetailUi,
    val printout: RecipePrintout,
    val withPhoto: Boolean,
    val photo: PrintPhoto,
    val onPhotoChange: (Boolean) -> Unit,
    val onPrint: () -> Unit,
) {
    /** Not before the photo is there, or it would be left out without a word. */
    val canPrint: Boolean get() = !withPhoto || photo != PrintPhoto.Loading
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrintSheet(state: PrintSheetState, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        PrintSheetContent(state, onDismiss, Modifier.navigationBarsPadding())
    }
}

@Composable
internal fun PrintSheetContent(state: PrintSheetState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        PrintHeader(
            state, onDismiss, wide = false,
            modifier = Modifier.padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 12.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Preview(state.printout, Modifier.fillMaxWidth(), pagesHeight = Modifier.height(212.dp))
            PhotoSwitch(state, Icons.Outlined.Image)
            MainButton(stringResource(Res.string.print_confirm), Icons.Rounded.Print, Modifier.fillMaxWidth().heightIn(min = 48.dp), state.canPrint, state.onPrint)
        }
    }
}

@Composable
private fun PrintDialog(state: PrintSheetState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(24.dp).widthIn(max = 800.dp).fillMaxWidth(),
        ) {
            PrintDialogContent(state, onDismiss)
        }
    }
}

@Composable
internal fun PrintDialogContent(state: PrintSheetState, onDismiss: () -> Unit) {
    val isDesktop = rememberShareText("") == null
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .focusRequester(focus)
            // Enter prints, unless a button that has the focus takes it first.
            .onKeyEvent { event ->
                if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown && state.canPrint) state.onPrint()
                true
            }
            .focusable()
            .padding(24.dp),
    ) {
        PrintHeader(state, onDismiss, wide = true)
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.weight(1f, fill = false).height(424.dp),
        ) {
            Preview(state.printout, Modifier.weight(1f).fillMaxHeight(), pagesHeight = Modifier.weight(1f))
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.width(272.dp).verticalScroll(rememberScrollState()),
            ) {
                PhotoSwitch(state, icon = null)
                if (state.recipe.servings > 0.0 && state.recipe.ingredients.isNotEmpty()) {
                    Hint(Icons.Rounded.Restaurant, stringResource(Res.string.recipe_amounts_note, state.recipe.formattedServings.asString()))
                }
                Hint(
                    Icons.Rounded.Print,
                    stringResource(if (isDesktop) Res.string.print_next_desktop else Res.string.print_next),
                )
            }
        }
        val buttonHeight = Modifier.heightIn(min = if (isDesktop) 40.dp else 48.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
            TextButton(onDismiss, buttonHeight) { Text(stringResource(Res.string.print_cancel)) }
            MainButton(stringResource(Res.string.print_confirm), Icons.Rounded.Print, buttonHeight, state.canPrint, state.onPrint)
        }
    }
}

@Composable
private fun PrintHeader(state: PrintSheetState, onDismiss: () -> Unit, wide: Boolean, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.print_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = dmSerifDisplayFontFamily(),
                    fontSize = if (wide) 28.sp else 24.sp,
                    lineHeight = if (wide) 36.sp else 32.sp,
                ),
                modifier = Modifier.semantics { heading() },
            )
            Text(
                state.printout.document.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.print_close)) }
    }
}

@Composable
private fun PhotoSwitch(state: PrintSheetState, icon: ImageVector?) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        SwitchRow(
            icon = icon,
            title = stringResource(Res.string.print_photo),
            subtitle = stringResource(
                if (state.withPhoto && state.photo == PrintPhoto.Missing) Res.string.print_photo_missing
                else Res.string.print_photo_help
            ),
            checked = state.withPhoto,
            onCheckedChange = state.onPhotoChange,
        )
    }
}

@Composable
private fun Hint(icon: ImageVector, text: String) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
    }
}

/** The first two pages, and how many there are on the paper that's usual here. */
@Composable
private fun Preview(printout: RecipePrintout, modifier: Modifier, pagesHeight: Modifier) {
    val region = LocalLocale.current.region
    val [paperWidth, paperHeight] = remember(region) { usualPaper(region) }
    val layout = remember(printout, paperWidth, paperHeight) { printout.layout(paperWidth, paperHeight) }
    val shown = layout.pageCount.coerceAtMost(2)
    val description = stringResource(if (shown == 1) Res.string.print_preview_one else Res.string.print_preview_two)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 12.dp),
    ) {
        BoxWithConstraints(contentAlignment = Alignment.Center, modifier = pagesHeight.fillMaxWidth()) {
            val gap = 12.dp
            val width: Dp = min((maxWidth - gap * (shown - 1)) / shown, maxHeight * (paperWidth / paperHeight))
            Row(
                horizontalArrangement = Arrangement.spacedBy(gap),
                modifier = Modifier.semantics {
                    role = Role.Image
                    contentDescription = description
                },
            ) {
                repeat(shown) { index ->
                    Canvas(Modifier.size(width, width * (paperHeight / paperWidth)).shadow(2.dp)) {
                        layout.run { drawPage(index) }
                    }
                }
            }
        }
        Text(
            pluralStringResource(Res.plurals.print_page_count, layout.pageCount, layout.pageCount),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Letter where that's the usual paper, A4 everywhere else. In 1/96 inch. */
internal fun usualPaper(region: String): Pair<Float, Float> =
    if (region.uppercase() in LETTER_REGIONS) 816f to 1056f else 794f to 1123f

private val LETTER_REGIONS = setOf(
    "US", "CA", "MX", "PH", "PR", "CL", "CO", "VE", "CR", "GT", "NI", "PA", "SV", "DO",
)
