package dev.juanrincon.opensimmer.recipes.presentation.share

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
import androidx.compose.runtime.mutableIntStateOf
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
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import dev.juanrincon.opensimmer.core.presentation.QrCode
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.plainTextClipEntry
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareIntent
import dev.juanrincon.opensimmer.recipes.share.presentation.RecipeShareState
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareBanner
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareLinkUi
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareParts
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareSpan
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareTab
import dev.juanrincon.opensimmer.recipes.share.presentation.emailUri
import dev.juanrincon.opensimmer.recipes.share.presentation.plainTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.recipe_amounts_note
import opensimmer.shared.generated.resources.share_all_links
import opensimmer.shared.generated.resources.share_as_text
import opensimmer.shared.generated.resources.share_as_text_instead
import opensimmer.shared.generated.resources.share_copied
import opensimmer.shared.generated.resources.share_copy
import opensimmer.shared.generated.resources.share_copy_link_until
import opensimmer.shared.generated.resources.share_create_failed
import opensimmer.shared.generated.resources.share_create_link
import opensimmer.shared.generated.resources.share_creating
import opensimmer.shared.generated.resources.share_email
import opensimmer.shared.generated.resources.share_home_network_body
import opensimmer.shared.generated.resources.share_home_network_title
import opensimmer.shared.generated.resources.share_include
import opensimmer.shared.generated.resources.share_include_description
import opensimmer.shared.generated.resources.share_link_copied
import opensimmer.shared.generated.resources.share_link_turned_off
import opensimmer.shared.generated.resources.share_link_until
import opensimmer.shared.generated.resources.share_link_works_for
import opensimmer.shared.generated.resources.share_links_hint_click
import opensimmer.shared.generated.resources.share_links_hint_tap
import opensimmer.shared.generated.resources.share_links_title
import opensimmer.shared.generated.resources.share_message_preview
import opensimmer.shared.generated.resources.share_new_link
import opensimmer.shared.generated.resources.share_offline_body
import opensimmer.shared.generated.resources.share_offline_body_wide
import opensimmer.shared.generated.resources.share_offline_title
import opensimmer.shared.generated.resources.share_open_in_browser
import opensimmer.shared.generated.resources.share_part_ingredients
import opensimmer.shared.generated.resources.share_part_original_link
import opensimmer.shared.generated.resources.share_part_steps
import opensimmer.shared.generated.resources.share_pick_date
import opensimmer.shared.generated.resources.share_qr_description
import opensimmer.shared.generated.resources.share_qr_hint
import opensimmer.shared.generated.resources.share_span_day
import opensimmer.shared.generated.resources.share_span_month
import opensimmer.shared.generated.resources.share_span_week
import opensimmer.shared.generated.resources.share_stops_working_after
import opensimmer.shared.generated.resources.share_tab_link
import opensimmer.shared.generated.resources.share_tab_text
import opensimmer.shared.generated.resources.share_text_hint
import opensimmer.shared.generated.resources.share_text_hint_desktop
import opensimmer.shared.generated.resources.share_try_again
import opensimmer.shared.generated.resources.share_turn_off_link
import opensimmer.shared.generated.resources.share_turn_off_link_until
import opensimmer.shared.generated.resources.share_who_can_open
import opensimmer.shared.generated.resources.share_works_until

// region Copying

/** Copies text and remembers it for two seconds, for a button that answers "Copied". */
@Stable
internal class Copier(private val clipboard: Clipboard, private val scope: CoroutineScope) {
    /** Counts copies rather than being a flag, so copying again restarts the two seconds. */
    var count by mutableIntStateOf(0)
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
    MainButton(if (copied) stringResource(Res.string.share_copied) else label, copyIcon(copied), modifier, onClick = onClick)

@Composable
internal fun CopyOutlinedButton(text: String, modifier: Modifier = Modifier) {
    val copier = rememberCopier()
    val label = stringResource(if (copier.copied) Res.string.share_copied else Res.string.share_copy)
    OutlinedIconButton(label, copyIcon(copier.copied), modifier.heightIn(min = 48.dp)) {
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
            Text(stringResource(Res.string.share_creating))
        } else {
            ButtonLabel(stringResource(if (state.createFailed) Res.string.share_try_again else Res.string.share_create_link), Icons.Rounded.AddLink)
        }
    }
}

@Composable
internal fun MoreButton(state: RecipeShareState, onEvent: (RecipeShareIntent) -> Unit) {
    val many = state.links.size > 1
    TextButton(onClick = { onEvent(RecipeShareIntent.MoreClicked) }, modifier = Modifier.heightIn(min = 40.dp)) {
        ButtonLabel(
            stringResource(if (many) Res.string.share_all_links else Res.string.share_new_link),
            if (many) Icons.AutoMirrored.Rounded.List else Icons.Rounded.AddLink,
        )
    }
}

@Composable
internal fun TurnOffButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.heightIn(min = 40.dp),
    ) { ButtonLabel(stringResource(Res.string.share_turn_off_link), Icons.Rounded.LinkOff) }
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
            stringResource(
                when (banner) {
                    ShareBanner.LinkTurnedOff -> Res.string.share_link_turned_off
                    ShareBanner.LinkCopied -> Res.string.share_link_copied
                }
            ),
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
                        stringResource(
                            when (tab) {
                                ShareTab.Link -> Res.string.share_tab_link
                                ShareTab.Text -> Res.string.share_tab_text
                            }
                        ),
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
            title = stringResource(Res.string.share_offline_title),
            body = stringResource(if (wide) Res.string.share_offline_body_wide else Res.string.share_offline_body),
            wide = wide,
            onShareAsText = shareAsText,
        )
    } else if (state.onHomeNetwork) {
        ShareNotice(
            icon = Icons.Rounded.Home,
            title = stringResource(Res.string.share_home_network_title),
            body = stringResource(Res.string.share_home_network_body, state.host.orEmpty()),
            wide = wide,
            onShareAsText = shareAsText,
        )
    }
    InfoLine(Icons.Rounded.Public, stringResource(Res.string.share_who_can_open))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(stringResource(Res.string.share_link_works_for))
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
                            ShareSpan.Day -> stringResource(Res.string.share_span_day)
                            ShareSpan.Week -> stringResource(Res.string.share_span_week)
                            ShareSpan.Month -> stringResource(Res.string.share_span_month)
                            ShareSpan.PickedDate -> state.pickedDateLabel ?: stringResource(Res.string.share_pick_date)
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
            stringResource(Res.string.share_stops_working_after, state.lastDayLabel),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (state.createFailed) ErrorLine(stringResource(Res.string.share_create_failed))
}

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
                    TextButton(onShareAsText, contentPadding = PaddingValues(0.dp)) { Text(stringResource(Res.string.share_as_text_instead)) }
                }
            }
            if (wide) TextButton(onShareAsText) { Text(stringResource(Res.string.share_as_text)) }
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
                contentDescription = stringResource(Res.string.share_qr_description),
                modifier = Modifier
                    .size(codeSize)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(12.dp),
            )
            Text(
                stringResource(Res.string.share_qr_hint),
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
                Text(stringResource(Res.string.share_works_until, link.until), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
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
                    Text(stringResource(if (copier.copied) Res.string.share_copied else Res.string.share_copy))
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
                    OutlinedIconButton(stringResource(Res.string.share_email), Icons.Rounded.Mail) {
                        runCatching { uriHandler.openUri(emailUri(recipe.plainTitle, link.url)) }
                    }
                    OutlinedIconButton(stringResource(Res.string.share_open_in_browser), Icons.AutoMirrored.Rounded.OpenInNew) {
                        runCatching { uriHandler.openUri(link.url) }
                    }
                }
            }
            Text(stringResource(Res.string.share_who_can_open), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun LinkList(state: RecipeShareState, onEvent: (RecipeShareIntent) -> Unit, isDesktop: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val copier = rememberCopier()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(stringResource(Res.string.share_links_title))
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
                                Text(stringResource(Res.string.share_link_until, link.until), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                link.created?.let {
                                    Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                            }
                        }
                        IconButton(onClick = {
                            copier.copy(link.url)
                            onEvent(RecipeShareIntent.ListLinkCopied)
                        }) {
                            Icon(
                                Icons.Rounded.ContentCopy, stringResource(Res.string.share_copy_link_until, link.until),
                                Modifier.size(22.dp), tint = scheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onEvent(RecipeShareIntent.TurnOffRequested(link.id)) }) {
                            Icon(
                                Icons.Rounded.LinkOff, stringResource(Res.string.share_turn_off_link_until, link.until),
                                Modifier.size(22.dp), tint = scheme.error,
                            )
                        }
                    }
                }
            }
        }
        Text(
            stringResource(if (isDesktop) Res.string.share_links_hint_click else Res.string.share_links_hint_tap),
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
        stringResource(Res.string.share_text_hint_desktop),
    )
} else {
    InfoLine(Icons.Rounded.Sms, stringResource(Res.string.share_text_hint))
}

private class Part(val label: StringResource, val isOn: Boolean, val canToggle: Boolean, val intent: RecipeShareIntent)

/** The parts this recipe has. The last of ingredients and steps can't be turned off. */
private fun partsOf(parts: ShareParts, recipe: RecipeDetailUi): List<Part> {
    val hasIngredients = recipe.ingredients.isNotEmpty()
    val hasSteps = recipe.instructions.isNotEmpty()
    return listOfNotNull(
        Part(Res.string.share_part_ingredients, parts.ingredients, !parts.ingredients || (hasSteps && parts.steps), RecipeShareIntent.ToggleIngredients)
            .takeIf { hasIngredients },
        Part(Res.string.share_part_steps, parts.steps, !parts.steps || (hasIngredients && parts.ingredients), RecipeShareIntent.ToggleSteps)
            .takeIf { hasSteps },
        Part(Res.string.share_part_original_link, parts.originalLink, true, RecipeShareIntent.ToggleOriginalLink)
            .takeIf { !recipe.link.isNullOrBlank() },
    )
}

@Composable
internal fun PartChips(parts: ShareParts, recipe: RecipeDetailUi, onEvent: (RecipeShareIntent) -> Unit) {
    val description = stringResource(Res.string.share_include_description)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        partsOf(parts, recipe).forEach { part ->
            PillChip(
                stringResource(part.label), part.isOn, height = 44.dp, enabled = part.canToggle,
                icon = if (part.isOn) Icons.Rounded.Check else null,
            ) { onEvent(part.intent) }
        }
    }
}

@Composable
internal fun PartCheckboxes(parts: ShareParts, recipe: RecipeDetailUi, onEvent: (RecipeShareIntent) -> Unit, rowHeight: Dp) {
    Column {
        GroupLabel(stringResource(Res.string.share_include))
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
                Text(stringResource(part.label), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun ServingsNote(recipe: RecipeDetailUi) {
    if (recipe.servings <= 0.0 || recipe.ingredients.isEmpty()) return
    Text(
        stringResource(Res.string.recipe_amounts_note, recipe.formattedServings.asString()),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun MessagePreview(message: String, modifier: Modifier = Modifier) {
    val description = stringResource(Res.string.share_message_preview)
    OutlinedSurface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.semantics { contentDescription = description },
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        )
    }
}

// endregion
