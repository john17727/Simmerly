package dev.juanrincon.simmerly.profile.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.core.presentation.shimmer
import dev.juanrincon.simmerly.profile.domain.ProfileStats
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileAccount
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRowKind
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSection
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileState
import dev.juanrincon.simmerly.profile.presentation.icon
import dev.juanrincon.simmerly.profile.presentation.subtitle
import dev.juanrincon.simmerly.profile.presentation.summary
import dev.juanrincon.simmerly.profile.presentation.title
import dev.juanrincon.simmerly.profile.presentation.value
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.*

private const val DISABLED_ALPHA = 0.45f
private val ACTION_PADDING = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

// region Account

/** The profile photo, with the initials on the tertiary container while it loads or if it fails. */
@Composable
fun ProfileAvatar(account: ProfileAccount, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val initials: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).background(MaterialTheme.colorScheme.tertiaryContainer),
        ) {
            Text(
                text = account.initials,
                style = if (size >= 64.dp) MaterialTheme.typography.headlineSmall
                else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
    SubcomposeAsyncImage(
        model = account.image,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        loading = { initials() },
        error = { initials() },
        modifier = modifier.size(size).clip(CircleShape),
    )
}

@Composable
fun AccountHeader(
    account: ProfileAccount,
    modifier: Modifier = Modifier,
    /** False when the name is already the screen's title; the username then takes its place. */
    showName: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        ProfileAvatar(account, size = 80.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (showName) account.name else account.handle,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = when {
                showName && account.isAdmin ->
                    "${account.handle} · ${stringResource(Res.string.profile_admin)}"
                showName -> account.handle
                account.isAdmin -> stringResource(Res.string.profile_admin)
                else -> null
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (account.householdName.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(ProfileSection.Household.icon(), null, Modifier.size(14.dp))
                        Text(account.householdName, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/** Edit profile, and Invite someone for users who may invite. Dimmed and inert while offline. */
@Composable
fun AccountActions(
    showInvite: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedButton(
            onClick = onEdit,
            enabled = enabled,
            contentPadding = ACTION_PADDING,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.profile_edit_profile), maxLines = 1)
        }
        if (showInvite) {
            FilledTonalButton(
                onClick = onInvite,
                enabled = enabled,
                contentPadding = ACTION_PADDING,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.profile_invite_someone), maxLines = 1)
            }
        }
    }
}

@Composable
fun StatTiles(stats: ProfileStats, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        StatTile(Icons.Rounded.MenuBook, stats.recipes, stringResource(Res.string.profile_stat_recipes), Modifier.weight(1f))
        StatTile(Icons.Rounded.Category, stats.categories, stringResource(Res.string.profile_stat_categories), Modifier.weight(1f))
        StatTile(Icons.Rounded.Sell, stats.tags, stringResource(Res.string.profile_stat_tags), Modifier.weight(1f))
        StatTile(Icons.Rounded.Handyman, stats.tools, stringResource(Res.string.profile_stat_tools), Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(icon: ImageVector, count: Int, label: String, modifier: Modifier = Modifier) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
        ) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// endregion

// region Rows

/** A card of rows with hairline dividers, as the design groups them. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
fun SettingsRows(
    rows: List<ProfileRow>,
    state: ProfileState,
    showHaptics: Boolean,
    onClick: (ProfileRow) -> Unit,
    onToggle: (ProfileRow, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = rows.filter { showHaptics || it != ProfileRow.Haptics }
    SettingsCard(modifier) {
        visible.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Household and group rows need the server, so they dim while offline.
            val enabled = !row.needsServer || state.isOnline
            when (row.kind) {
                ProfileRowKind.Switch -> SwitchRow(
                    icon = row.icon(),
                    title = row.title(state),
                    subtitle = row.subtitle(state),
                    checked = state.settings.isOn(row),
                    onCheckedChange = { onToggle(row, it) },
                )
                else -> LinkRow(
                    icon = row.icon(),
                    title = row.title(state),
                    subtitle = row.subtitle(state),
                    value = row.value(),
                    badge = if (row == ProfileRow.ServerStatus && state.showUpdate) {
                        state.server?.latestVersion?.trimStart('v')
                            ?.let { stringResource(Res.string.profile_update_badge, it) }
                    } else null,
                    trailing = if (row.kind == ProfileRowKind.Web) Icons.Rounded.OpenInNew
                    else if (row.kind == ProfileRowKind.Danger) null
                    else Icons.Rounded.ChevronRight,
                    danger = row.kind == ProfileRowKind.Danger,
                    enabled = enabled,
                    onClick = { onClick(row) },
                )
            }
        }
    }
}

private fun dev.juanrincon.simmerly.settings.domain.DeviceSettings.isOn(row: ProfileRow) = when (row) {
    ProfileRow.KeepScreenOn -> keepScreenOn
    ProfileRow.CheckedToBottom -> checkedToBottom
    ProfileRow.WifiOnlyPhotos -> wifiOnlyPhotos
    ProfileRow.Haptics -> haptics
    else -> false
}

@Composable
fun LinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    badge: String? = null,
    trailing: ImageVector? = Icons.Rounded.ChevronRight,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val contentColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 64.dp)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(icon, null, tint = iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = contentColor)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (badge != null) UpdateBadge(badge)
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) {
            Icon(trailing, null, Modifier.size(if (trailing == Icons.Rounded.OpenInNew) 20.dp else 24.dp),
                tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .defaultMinSize(minHeight = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            // The row handles the click so the whole row is the target.
            onCheckedChange = null,
            enabled = enabled,
            thumbContent = if (checked) {
                { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
            } else null,
        )
    }
}

@Composable
fun UpdateBadge(text: String, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.height(24.dp).padding(horizontal = 8.dp),
        ) {
            Icon(Icons.Rounded.ArrowUpward, null, Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A row in the two-pane section list: icon tile, title, one-line summary. */
@Composable
fun SectionListItem(
    section: ProfileSection,
    state: ProfileState,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = container,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primaryContainer) else null,
        modifier = modifier.fillMaxWidth().semantics { stateDescription = if (selected) "selected" else "" },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.defaultMinSize(minHeight = 64.dp).padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ),
            ) {
                Icon(
                    section.icon(), null, Modifier.size(22.dp),
                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(section.title(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    section.summary(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (section == ProfileSection.Server && state.showUpdate) {
                state.server?.latestVersion?.trimStart('v')
                    ?.let { UpdateBadge(stringResource(Res.string.profile_update_badge, it)) }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

// endregion

// region Banners and states

@Composable
fun OfflineBanner(syncedAt: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        ) {
            Icon(Icons.Rounded.CloudOff, null, Modifier.padding(top = 2.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.profile_offline_title),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (syncedAt != null) stringResource(Res.string.profile_offline_body, syncedAt)
                    else stringResource(Res.string.profile_offline_body_unknown),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onRetry) { Text(stringResource(Res.string.profile_retry)) }
        }
    }
}

@Composable
fun ProfileErrorCard(detail: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer),
            ) {
                Icon(Icons.Rounded.Error, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
            Text(stringResource(Res.string.profile_error_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(Res.string.profile_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.profile_try_again))
            }
            Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun UpdateBanner(
    latestVersion: String,
    currentVersion: String,
    onDismiss: () -> Unit,
    onWhatsNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(Res.string.profile_update_available_title, latestVersion),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        stringResource(Res.string.profile_update_available_body, currentVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.profile_update_not_now)) }
                Button(onClick = onWhatsNew) {
                    Text(stringResource(Res.string.profile_update_whats_new))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.OpenInNew, null, Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(6.dp)) {
    val base = MaterialTheme.colorScheme.surfaceContainer
    Box(modifier.shimmer(listOf(base, MaterialTheme.colorScheme.surfaceContainerLow, base), shape))
}

/** Placeholder for the account header and stat tiles while the first load runs. */
@Composable
fun ProfileHeaderSkeleton(modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SkeletonBlock(Modifier.size(80.dp), CircleShape)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(22.dp))
                SkeletonBlock(Modifier.fillMaxWidth(0.4f).height(14.dp), RoundedCornerShape(4.dp))
                SkeletonBlock(Modifier.width(130.dp).height(24.dp), RoundedCornerShape(8.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBlock(Modifier.weight(1f).height(40.dp), CircleShape)
            SkeletonBlock(Modifier.weight(1f).height(40.dp), CircleShape)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { SkeletonBlock(Modifier.weight(1f).height(92.dp), RoundedCornerShape(12.dp)) }
        }
    }
}

/** Placeholder rows for the server-backed groups while the first load runs. */
@Composable
fun SettingsRowsSkeleton(count: Int, modifier: Modifier = Modifier) {
    SettingsCard(modifier) {
        repeat(count) { index ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.defaultMinSize(minHeight = 64.dp).padding(horizontal = 16.dp),
            ) {
                SkeletonBlock(Modifier.size(24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    SkeletonBlock(Modifier.fillMaxWidth(listOf(0.55f, 0.4f, 0.62f, 0.48f, 0.35f)[index % 5]).height(14.dp), RoundedCornerShape(4.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.45f).height(10.dp), RoundedCornerShape(4.dp))
                }
            }
        }
    }
}

// endregion

// region Headers

/** The detail-pane header for a sub-screen: back arrow, section breadcrumb and serif title. */
@Composable
fun SubScreenHeader(
    breadcrumb: String,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.profile_back))
        }
        Column {
            Text(breadcrumb, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/**
 * A phone sub-screen: the same large collapsing top app bar as the Profile home, with a back arrow, and the system bar insets handled by the Scaffold.
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = androidx.compose.material3.TopAppBarDefaults
        .enterAlwaysScrollBehavior(androidx.compose.material3.rememberTopAppBarState())
    androidx.compose.material3.Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            androidx.compose.material3.LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.profile_back))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

/** A section's header in the detail pane: icon tile, serif title and one-line description. */
@Composable
fun SectionHeader(section: ProfileSection, subtitle: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(section.icon(), null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column {
            Text(section.title(), style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// endregion
