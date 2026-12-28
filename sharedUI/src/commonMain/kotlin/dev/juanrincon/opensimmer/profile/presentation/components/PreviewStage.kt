package dev.juanrincon.opensimmer.profile.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val StageShape = RoundedCornerShape(20.dp)
private val CardShape = RoundedCornerShape(16.dp)

/**
 * The stage behind a settings preview: a soft accent gradient with the sample floating on a card
 * and a centered caption under it. Shared by Appearance, Amounts and Reminders on every form factor.
 */
@Composable
fun PreviewStage(
    caption: String,
    modifier: Modifier = Modifier,
    cardPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    cardSpacing: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val brush = remember(scheme.primaryContainer, scheme.surfaceContainerHigh) {
        cssLinearGradient(160f, scheme.primaryContainer, scheme.surfaceContainerHigh, endStop = 0.7f)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(StageShape)
            .background(brush)
            .padding(16.dp),
    ) {
        Column(
            verticalArrangement = cardSpacing,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (dark) 3.dp else 2.dp, CardShape)
                .clip(CardShape)
                // Opaque on purpose: a see-through card let a white box show behind the sample on Android.
                .background(if (dark) scheme.surfaceContainerLow else Color.White.copy(alpha = 0.92f).compositeOver(scheme.surfaceContainerHigh))
                .padding(cardPadding),
            content = content,
        )
        Text(
            caption,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A CSS `linear-gradient(<angle>deg, from 0%, to <endStop>)`: 0° points up, angles turn clockwise. */
internal fun cssLinearGradient(angleDegrees: Float, from: Color, to: Color, endStop: Float) =
    object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
            val rad = angleDegrees * PI / 180.0
            val dx = sin(rad).toFloat()
            val dy = -cos(rad).toFloat()
            // CSS sizes the gradient line so its ends touch the box's far corners.
            val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            return LinearGradientShader(
                from = center - Offset(dx * half, dy * half),
                to = center + Offset(dx * half, dy * half),
                colors = listOf(from, to, to),
                colorStops = listOf(0f, endStop, 1f),
            )
        }
    }
