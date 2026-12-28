package dev.juanrincon.opensimmer.profile.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.profile.presentation.icon
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileAccount
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSection
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_admin
import opensimmer.shared.generated.resources.profile_change_photo

/** The pale step of the primary container: the middle of the hero gradient and the collapsed bar. */
@Composable
fun profileHeroTint(): Color =
    lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.background, 0.6f)

/**
 * The account block that opens the Profile screen: a large photo with a change-photo button, the
 * name, the username line and the household, centered on a gradient that fades into [fadeTo].
 * A phone draws it edge to edge; the two-pane layout rounds it into a card with [shape].
 */
@Composable
fun ProfileHero(
    account: ProfileAccount,
    canEdit: Boolean,
    onChangePhoto: () -> Unit,
    modifier: Modifier = Modifier,
    fadeTo: Color = MaterialTheme.colorScheme.background,
    shape: Shape = RectangleShape,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 48.dp, bottom = 24.dp),
) {
    val gradient = Brush.verticalGradient(
        0f to MaterialTheme.colorScheme.primaryContainer,
        0.55f to profileHeroTint(),
        1f to fadeTo,
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(gradient)
            .padding(contentPadding),
    ) {
        HeroPhoto(account, canEdit, onChangePhoto)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                account.name,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            HandleLine(account)
        }
        if (account.householdName.isNotBlank()) HouseholdChip(account.householdName)
    }
}

/** The 120dp photo in its ring, with the camera button on its lower corner. */
@Composable
private fun HeroPhoto(account: ProfileAccount, canEdit: Boolean, onChangePhoto: () -> Unit) {
    val shadowColor = MaterialTheme.colorScheme.onPrimaryContainer
    Box {
        Box(
            modifier = Modifier
                .shadow(8.dp, CircleShape, ambientColor = shadowColor, spotColor = shadowColor)
                .background(MaterialTheme.colorScheme.background, CircleShape)
                .padding(4.dp),
        ) {
            ProfileAvatar(account, size = 120.dp)
        }
        // A 48dp target around the 36dp button, offset so the button sits on the photo's corner.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    enabled = canEdit,
                    role = Role.Button,
                    onClickLabel = stringResource(Res.string.profile_change_photo),
                    onClick = onChangePhoto,
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(3.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            ) {
                Icon(
                    Icons.Rounded.PhotoCamera,
                    contentDescription = stringResource(Res.string.profile_change_photo),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** The compact account bar that takes the hero's place once it has scrolled away. */
@Composable
fun CollapsedProfileBar(
    account: ProfileAccount,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    minHeight: Dp = 64.dp,
) {
    Surface(shape = shape, color = profileHeroTint(), shadowElevation = 2.dp, modifier = modifier.fillMaxWidth()) {
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(contentPadding).heightIn(min = minHeight - 16.dp),
            ) {
                Box(Modifier.background(MaterialTheme.colorScheme.background, CircleShape).padding(2.dp)) {
                    ProfileAvatar(account, size = 36.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HandleLine(account)
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun HandleLine(account: ProfileAccount) {
    Text(
        text = if (account.isAdmin) {
            "${account.handle} · ${stringResource(Res.string.profile_admin)}"
        } else {
            account.handle
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun HouseholdChip(name: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(ProfileSection.Household.icon(), null, Modifier.size(14.dp))
            Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
