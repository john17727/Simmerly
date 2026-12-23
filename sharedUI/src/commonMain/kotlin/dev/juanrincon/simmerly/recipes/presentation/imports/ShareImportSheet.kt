package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.simmerly.core.presentation.navigation.AppNavRequest
import dev.juanrincon.simmerly.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.simmerly.recipes.imports.domain.ImportDrop
import dev.juanrincon.simmerly.recipes.imports.domain.ImportPhase
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.domain.ImportedRecipe
import dev.juanrincon.simmerly.recipes.imports.presentation.ShareImportViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ShareImportArgs
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ShareImportIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ShareImportState
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ShareImportStep
import dev.juanrincon.simmerly.theme.SimmerlyTheme
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Imports a page shared from another app, over that app. [onOpenApp] leaves it for Simmerly itself,
 * with somewhere to go there or null for wherever it was.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareImportSheet(
    args: ShareImportArgs,
    onClose: () -> Unit,
    onOpenApp: (AppNavRequest?) -> Unit,
    viewModel: ShareImportViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.stateFlow.collectAsState()
    // Opening for a frame before it's known what to ask would make the sheet jump.
    if (state.signedIn == null) return
    val sheet = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, sheetMaxWidth = 560.dp) {
        ShareImportContent(
            state = state,
            onEvent = viewModel::onEvent,
            onClose = {
                scope.launch {
                    sheet.hide()
                    onClose()
                }
            },
            onOpenApp = onOpenApp,
        )
    }
}

@Composable
internal fun ShareImportContent(
    state: ShareImportState,
    onEvent: (ShareImportIntent) -> Unit,
    onClose: () -> Unit,
    onOpenApp: (AppNavRequest?) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
    ) {
        val url = state.url
        if (url == null) {
            Step("No link to import", "Simmerly couldn’t find a link in what you shared.") {
                SheetButtons { Quiet("Close", onClose) }
            }
            return@Column
        }
        when (val step = state.step) {
            ShareImportStep.Confirm if state.signedIn != true ->
                Step("Sign in to Simmerly first", "Then this link is ready to import.") {
                    PageCard(state, url)
                    SheetButtons {
                        Cancel(onClose)
                        Main("Open Simmerly") { onOpenApp(AppNavRequest.StartImport(ImportDrop.Link(url))) }
                    }
                }
            ShareImportStep.Confirm -> Step("Import to Simmerly", state.destination()) {
                PageCard(state, url)
                state.existing?.let { recipe -> DuplicateCard(recipe, onOpen = { onOpenApp(AppNavRequest.OpenRecipe(recipe.id)) }) }
                SwitchRow(
                    "Bring the site’s tags and categories",
                    state.bringsOrganizers,
                    onToggle = { onEvent(ShareImportIntent.OrganizersToggled) },
                )
                SheetButtons {
                    Cancel(onClose)
                    Main(if (state.existing != null) "Import again" else "Import") { onEvent(ShareImportIntent.ImportClicked) }
                }
            }
            is ShareImportStep.Importing -> Step("Importing your recipe") {
                PageCard(state, url)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text(step.phase.progressText(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                Note("No need to wait. Your server finishes it either way.")
                SheetButtons { Quiet("Keep browsing", onClose) }
            }
            is ShareImportStep.Done -> Step("It’s in your recipes") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = step.recipe.image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.small),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(step.recipe.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        SmallText(linkText(url).title)
                    }
                }
                SheetButtons {
                    Quiet("Keep browsing", onClose)
                    Main("Open recipe") { onOpenApp(AppNavRequest.OpenRecipe(step.recipe.id, justImported = true)) }
                }
            }
            ShareImportStep.SavedForLater -> Step(
                "Saved for later",
                "Simmerly can’t reach your server right now. It imports this link the next time you open the app and you’re connected.",
            ) {
                PageCard(state, url)
                SheetButtons { Quiet("Keep browsing", onClose) }
            }
            is ShareImportStep.Failed -> Step("No recipe came back", step.error.text(ImportWay.Link)) {
                PageCard(state, url)
                Note("Simmerly has other ways to get it, like opening the page itself.")
                SheetButtons {
                    Quiet("Keep browsing", onClose)
                    Main("See other ways") { onOpenApp(AppNavRequest.OpenImport(step.jobId)) }
                }
            }
        }
    }
}

private fun ShareImportState.destination(): String {
    val recipes = owner?.let { "$it’s recipes" } ?: "your recipes"
    return if (server == null) "Saves to $recipes" else "Saves to $recipes on $server"
}

@Composable
private fun Step(title: String, sub: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (sub != null) Note(sub)
        }
        content()
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PageCard(state: ShareImportState, url: String) {
    val link = linkText(url)
    SourceCard(state.title?.let { link.copy(title = it) } ?: link)
}

/** Side by side across a phone, and together at the end of the sheet on wider windows. */
@Composable
private fun SheetButtons(content: @Composable RowScope.() -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        content = content,
    )
}

/** An equal share of the [row] on a phone; as wide as its text on [wide] windows. */
private fun Modifier.sheetButton(row: RowScope, wide: Boolean): Modifier =
    if (wide) this else with(row) { weight(1f) }.heightIn(min = 48.dp)

@Composable
private fun RowScope.Quiet(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.sheetButton(this, isMediumWidthOrWider())) { Text(text) }
}

@Composable
private fun RowScope.Cancel(onClick: () -> Unit) {
    if (isMediumWidthOrWider()) TextButton(onClick) { Text("Cancel") } else Quiet("Cancel", onClick)
}

@Composable
private fun RowScope.Main(text: String, onClick: () -> Unit) {
    Button(onClick, Modifier.sheetButton(this, isMediumWidthOrWider())) { Text(text) }
}

@Preview
@Composable
private fun ShareImportConfirmPreview() = ShareImportPreview(ShareImportStep.Confirm)

@Preview
@Composable
private fun ShareImportBusyPreview() = ShareImportPreview(ShareImportStep.Importing(ImportPhase.Running("Reading the recipe")))

@Preview
@Composable
private fun ShareImportDonePreview() =
    ShareImportPreview(ShareImportStep.Done(ImportedRecipe("1", "Creamy Gochujang Noodles with Crispy Sesame Beef", "")))

@Composable
private fun ShareImportPreview(step: ShareImportStep) = SimmerlyTheme {
    Surface {
        ShareImportContent(
            ShareImportState(
                url = "https://www.example.com/gochujang-noodles",
                title = "Creamy Gochujang Noodles",
                signedIn = true,
                owner = "Sam",
                server = "recipes.example.com",
                step = step,
            ),
            onEvent = {},
            onClose = {},
            onOpenApp = {},
        )
    }
}
