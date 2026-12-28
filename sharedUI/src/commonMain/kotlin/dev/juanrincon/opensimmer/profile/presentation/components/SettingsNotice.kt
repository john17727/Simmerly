package dev.juanrincon.opensimmer.profile.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface

/** A banner card: neutral (offline, SSO note) or error (save failed), with an optional text action. */
@Composable
internal fun SettingsNotice(
    icon: ImageVector,
    body: String,
    title: String? = null,
    isError: Boolean = false,
    action: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedSurface(
        color = if (isError) scheme.errorContainer.copy(alpha = 0.5f) else scheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = if (action != null) 8.dp else 16.dp),
        ) {
            Icon(icon, null, Modifier.padding(top = 2.dp).size(20.dp), tint = if (isError) scheme.error else scheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (title != null) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (title != null) scheme.onSurfaceVariant else scheme.onSurface,
                )
            }
            action?.let { [label, onClick] ->
                TextButton(onClick = onClick) { Text(label, color = if (isError) scheme.error else scheme.primary) }
            }
        }
    }
}
