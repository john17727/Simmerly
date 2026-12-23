package dev.juanrincon.simmerly.recipes.presentation.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.core.presentation.QrCode
import dev.juanrincon.simmerly.core.presentation.plainTextClipEntry
import dev.juanrincon.simmerly.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.simmerly.recipes.share.presentation.RecipeShareIntent
import dev.juanrincon.simmerly.recipes.share.presentation.RecipeShareState
import dev.juanrincon.simmerly.recipes.share.presentation.ShareBanner
import dev.juanrincon.simmerly.recipes.share.presentation.ShareLinkUi
import dev.juanrincon.simmerly.recipes.share.presentation.ShareParts
import dev.juanrincon.simmerly.recipes.share.presentation.ShareSpan
import dev.juanrincon.simmerly.recipes.share.presentation.ShareTab
import dev.juanrincon.simmerly.recipes.share.presentation.emailUri
import dev.juanrincon.simmerly.recipes.share.presentation.plainTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region Copying

/** Copies text and remembers it for two seconds, for a button that answers "Copied". */
@Stable
internal class Copier(private val clipboard: Clipboard, private val scope: CoroutineScope) {
    /** Counts copies rather than being a flag, so copying again restarts the two seconds. */
    var count by mutableStateOf(0)
        private set
    var copied by mutableStateOf(false)

    fun copy(text: String) {
        scope.launch {
            clipboard.setClipEntry(plainTextClipEntry(text))
            copied = true
            count++
        }
    }
}

@Composable
internal fun rememberCopier(): Copier {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copier = remember(clipboard) { Copier(clipboard, scope) }
    LaunchedEffect(copier.count) {
        delay(2_000.milliseconds)
        copier.copied = false
    }
    return copier
}

@Composable
internal fun CopyMainButton(copied: Boolean, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    MainButton(if (copied) "Copied" else label, copyIcon(copied), modifier, onClick = onClick)

@Composable
internal fun CopyOutlinedButton(text: String, modifier: Modifier = Modifier) {
    val copier = rememberCopier()
    OutlinedIconButton(if (copier.copied) "Copied" else "Copy", copyIcon(copier.copied), modifier.heightIn(min = 48.dp)) {
        copier.copy(text)
    }
}

private fun copyIcon(copied: Boolean) = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy

// endregion

// region Buttons and lines

@Composable
internal fun MainButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier) { ButtonLabel(label, icon) }
}

@Composable
internal fun OutlinedIconButton(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = modifier,
    ) { ButtonLabel(label, icon) }
}

@Composable
private fun RowScope.ButtonLabel(label: String, icon: ImageVector) {
    Icon(icon, null, Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Text(label, maxLines = 1)
}

@Composable
internal fun CreateButton(state: RecipeShareState, onEvent: (RecipeShareIntent) -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = { onEvent(RecipeShareIntent.CreateLink) },
        enabled = !state.isCreating && !state.isOffline,
        modifier = modifier,
    ) {
        if (state.isCreating) {
            CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Creating…")
        } else {
            ButtonLabel(if (state.createFailed) "Try again" else "Create link", Icons.Rounded.AddLink)
        }
    }
}

@Composable
internal fun MoreButton(state: RecipeShareState, onEvent: (RecipeShareIntent) -> Unit) {
    val many = state.links.size > 1
    TextButton(onClick = { onEvent(RecipeShareIntent.MoreClicked) }, modifier = Modifier.heightIn(min = 40.dp)) {
        ButtonLabel(if (many) "All links" else "New link", if (many) Icons.AutoMirrored.Rounded.List else Icons.Rounded.AddLink)
    }
}

@Composable
internal fun TurnOffButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.heightIn(min = 40.dp),
    ) { ButtonLabel("Turn off link", Icons.Rounded.LinkOff) }
}

@Composable
internal fun ErrorLine(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
    ) {
        Icon(Icons.Rounded.Error, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun BannerLine(banner: ShareBanner?) {
    if (banner == null) return
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(scheme.tertiaryContainer)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(20.dp), tint = scheme.onTertiaryContainer)
        Text(
            when (banner) {
                ShareBanner.LinkTurnedOff -> "Link turned off"
                ShareBanner.LinkCopied -> "Link copied"
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = scheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun GroupLabel(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

// endregion

@Composable
internal fun ShareTabs(selected: ShareTab, onSelect: (ShareTab) -> Unit, modifier: Modifier = Modifier, height: Dp) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(CircleShape)
            .background(scheme.surfaceContainer)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        ShareTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant
            Surface(
                shape = CircleShape,
                color = if (isSelected) scheme.surface else Color.Transparent,
                contentColor = color,
                shadowElevation = if (isSelected) 1.dp else 0.dp,
                modifier = Modifier.weight(1f).height(height),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.selectable(isSelected, role = Role.Tab) { onSelect(tab) },
                ) {
                    Icon(
                        when (tab) {
                            ShareTab.Link -> Icons.Rounded.Link
                            ShareTab.Text -> Icons.AutoMirrored.Rounded.Notes
                        },
                        null,
                        Modifier.size(20.dp),
                    )
                    Text(
                        when (tab) {
                            ShareTab.Link -> "Link"
                            ShareTab.Text -> "Text"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

// region New link

@Composable
internal fun NewLinkForm(
    state: RecipeShareState,
    onEvent: (RecipeShareIntent) -> Unit,
    /** Phones open a date dialog; wide windows drop a calendar from the chip instead. */
    onPickDate: () -> Unit,
    wide: Boolean,
    isDesktop: Boolean = false,
) {
    val shareAsText = { onEvent(RecipeShareIntent.TabSelected(ShareTab.Text)) }
    if (state.isOffline) {
        ShareNotice(
            icon = Icons.Rounded.CloudOff,
            title = "You’re offline",
            body = if (wide) "Your server makes the links. Text works without it."
            else "Links are made by your server. Sharing as text works without it.",
            wide = wide,
            onShareAsText = shareAsText,
        )
    } else if (state.onHomeNetwork) {
        ShareNotice(
            icon = Icons.Rounded.Home,
            title = "Your server looks like it’s on your home network",
            body = "${state.host} may only open on your Wi-Fi, so this link might not work for people elsewhere.",
            wide = wide,
            onShareAsText = shareAsText,
        )
    }
    InfoLine(Icons.Rounded.Public, WHO_CAN_OPEN)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel("Link works for")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            ShareSpan.entries.forEach { span ->
                var calendarOpen by remember { mutableStateOf(false) }
                Box {
                    PillChip(
                        label = when (span) {
                            ShareSpan.Day -> "1 day"
                            ShareSpan.Week -> "1 week"
                            ShareSpan.Month -> "30 days"
                            ShareSpan.PickedDate -> state.pickedDateLabel ?: "Pick a date"
                        },
                        selected = state.span == span,
                        height = if (isDesktop) 40.dp else 44.dp,
                    ) {
                        when {
                            span != ShareSpan.PickedDate -> onEvent(RecipeShareIntent.SpanSelected(span))
                            wide -> calendarOpen = true
                            else -> onPickDate()
                        }
                    }
                    if (wide && span == ShareSpan.PickedDate) {
                        val daySize = if (isDesktop) 40.dp else 44.dp
                        DropdownMenu(
                            expanded = calendarOpen,
                            onDismissRequest = { calendarOpen = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            DayPicker(
                                selected = state.lastDay,
                                earliest = state.today,
                                onPick = {
                                    calendarOpen = false
                                    onEvent(RecipeShareIntent.DatePicked(it))
                                },
                                daySize = daySize,
                                modifier = Modifier.padding(horizontal = 16.dp).width(daySize * 7),
                            )
                        }
                    }
                }
            }
        }
        Text(
            "Stops working after ${state.lastDayLabel}.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (state.createFailed) ErrorLine("Couldn’t create the link. Your server didn’t answer.")
}

private const val WHO_CAN_OPEN =
    "Anyone with the link can see this recipe in a browser, without an account. If you edit the recipe, they see the new version."

@Composable
private fun PillChip(label: String, selected: Boolean, height: Dp, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(18.dp)) } },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = scheme.primaryContainer,
            selectedLabelColor = scheme.onPrimaryContainer,
            selectedLeadingIconColor = scheme.onPrimaryContainer,
            // The last part left on can't be turned off; it shouldn't look switched off for that.
            disabledSelectedContainerColor = scheme.primaryContainer,
            disabledLabelColor = scheme.onPrimaryContainer,
            disabledLeadingIconColor = scheme.onPrimaryContainer,
        ),
        modifier = Modifier.height(height),
    )
}

@Composable
private fun ShareNotice(icon: ImageVector, title: String, body: String, wide: Boolean, onShareAsText: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = scheme.primaryContainer.copy(alpha = 0.35f),
        contentColor = scheme.onPrimaryContainer,
        border = BorderStroke(1.dp, scheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = if (wide) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, end = if (wide) 8.dp else 16.dp, top = 12.dp, bottom = if (wide) 12.dp else 4.dp),
        ) {
            Icon(icon, null, Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodyMedium)
                if (!wide) {
                    TextButton(onShareAsText, contentPadding = PaddingValues(0.dp)) { Text("Share as text instead") }
                }
            }
            if (wide) TextButton(onShareAsText) { Text("Share as text") }
        }
    }
}

// endregion

// region Links

@Composable
internal fun QrCard(url: String, codeSize: Dp, modifier: Modifier = Modifier) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
        ) {
            // White behind the code in every theme: cameras need the contrast.
            QrCode(
                text = url,
                contentDescription = "QR code for the recipe link",
                modifier = Modifier
                    .size(codeSize)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(12.dp),
            )
            Text(
                "Scan with a phone camera to open the recipe",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun LinkRow(link: ShareLinkUi, showCopy: Boolean) {
    val scheme = MaterialTheme.colorScheme
    OutlinedSurface(color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(min = 52.dp).padding(start = 16.dp, end = if (showCopy) 4.dp else 16.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Works until ${link.until}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    shortened(link.url),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, letterSpacing = 0.sp),
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
            if (showCopy) {
                val copier = rememberCopier()
                Button(
                    onClick = { copier.copy(link.url) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (copier.copied) scheme.tertiaryContainer else scheme.primaryContainer,
                        contentColor = if (copier.copied) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
                    ),
                    contentPadding = PaddingValues(start = 10.dp, end = 14.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(copyIcon(copier.copied), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copier.copied) "Copied" else "Copy")
                }
            }
        }
    }
}

/** "mealie.example.com/g/home/shared/r/4c1e…9b07": the ends of the id are enough to tell links apart. */
private fun shortened(url: String): String {
    val shown = url.substringAfter("://")
    val id = shown.substringAfterLast('/')
    return if (id.length > 12) shown.removeSuffix(id) + id.take(4) + "…" + id.takeLast(4) else shown
}

@Composable
internal fun ReadyWide(link: ShareLinkUi, recipe: RecipeDetailUi, isDesktop: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        QrCard(link.url, codeSize = 176.dp, modifier = Modifier.width(224.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.weight(1f)) {
            // On desktop, copying is the main button at the bottom.
            LinkRow(link, showCopy = !isDesktop)
            if (isDesktop) {
                val uriHandler = LocalUriHandler.current
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedIconButton("Email", Icons.Rounded.Mail) {
                        runCatching { uriHandler.openUri(emailUri(recipe.plainTitle, link.url)) }
                    }
                    OutlinedIconButton("Open in browser", Icons.AutoMirrored.Rounded.OpenInNew) {
                        runCatching { uriHandler.openUri(link.url) }
                    }
                }
            }
            Text(WHO_CAN_OPEN, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun LinkList(state: RecipeShareState, onEvent: (RecipeShareIntent) -> Unit, verb: String) {
    val scheme = MaterialTheme.colorScheme
    val copier = rememberCopier()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel("Links that work now")
        OutlinedSurface(color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column {
                state.links.forEachIndexed { index, link ->
                    if (index > 0) HorizontalDivider(color = scheme.outlineVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(role = Role.Button) { onEvent(RecipeShareIntent.LinkOpened(link.id)) }
                                .heightIn(min = 64.dp)
                                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Link, null, tint = scheme.onSurfaceVariant)
                            Column {
                                Text("Until ${link.until}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                link.created?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                            }
                        }
                        IconButton(onClick = {
                            copier.copy(link.url)
                            onEvent(RecipeShareIntent.ListLinkCopied)
                        }) {
                            Icon(
                                Icons.Rounded.ContentCopy, "Copy link that works until ${link.until}",
                                Modifier.size(22.dp), tint = scheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onEvent(RecipeShareIntent.TurnOffRequested(link.id)) }) {
                            Icon(
                                Icons.Rounded.LinkOff, "Turn off link that works until ${link.until}",
                                Modifier.size(22.dp), tint = scheme.error,
                            )
                        }
                    }
                }
            }
        }
        Text(
            "$verb a link to share it or show its QR code. Links made in Mealie’s web app are here too.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

// endregion

// region Text

@Composable
internal fun SendsAsMessage(isDesktop: Boolean) = if (isDesktop) {
    InfoLine(
        Icons.Rounded.ContentPaste,
        "Copies the recipe as plain text, ready to paste into a message or an email. Works for anyone, even if they can’t reach your server.",
    )
} else {
    InfoLine(Icons.Rounded.Sms, "Sends the recipe as a message. Works for anyone, even if they can’t reach your server.")
}

private class Part(val label: String, val isOn: Boolean, val canToggle: Boolean, val intent: RecipeShareIntent)

/** The parts this recipe has. The last of ingredients and steps can't be turned off. */
private fun partsOf(parts: ShareParts, recipe: RecipeDetailUi): List<Part> {
    val hasIngredients = recipe.ingredients.isNotEmpty()
    val hasSteps = recipe.instructions.isNotEmpty()
    return listOfNotNull(
        Part("Ingredients", parts.ingredients, !parts.ingredients || (hasSteps && parts.steps), RecipeShareIntent.ToggleIngredients)
            .takeIf { hasIngredients },
        Part("Steps", parts.steps, !parts.steps || (hasIngredients && parts.ingredients), RecipeShareIntent.ToggleSteps)
            .takeIf { hasSteps },
        Part("Original link", parts.originalLink, true, RecipeShareIntent.ToggleOriginalLink)
            .takeIf { !recipe.link.isNullOrBlank() },
    )
}

@Composable
internal fun PartChips(parts: ShareParts, recipe: RecipeDetailUi, onEvent: (RecipeShareIntent) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { contentDescription = "What to include" },
    ) {
        partsOf(parts, recipe).forEach { part ->
            PillChip(
                part.label, part.isOn, height = 44.dp, enabled = part.canToggle,
                icon = if (part.isOn) Icons.Rounded.Check else null,
            ) { onEvent(part.intent) }
        }
    }
}

@Composable
internal fun PartCheckboxes(parts: ShareParts, recipe: RecipeDetailUi, onEvent: (RecipeShareIntent) -> Unit, rowHeight: Dp) {
    Column {
        GroupLabel("Include")
        partsOf(parts, recipe).forEach { part ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .toggleable(part.isOn, enabled = part.canToggle, role = Role.Checkbox) { onEvent(part.intent) },
            ) {
                Checkbox(checked = part.isOn, onCheckedChange = null, enabled = part.canToggle)
                Text(part.label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun ServingsNote(recipe: RecipeDetailUi) {
    if (recipe.servings <= 0.0 || recipe.ingredients.isEmpty()) return
    Text(
        "Amounts are for ${recipe.formattedServings}, as set on the recipe page.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun MessagePreview(message: String, modifier: Modifier = Modifier) {
    OutlinedSurface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.semantics { contentDescription = "Message preview" },
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        )
    }
}

// endregion
