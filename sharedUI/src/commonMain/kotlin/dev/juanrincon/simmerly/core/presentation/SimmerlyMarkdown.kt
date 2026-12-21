package dev.juanrincon.simmerly.core.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography

/**
 * Markdown as Mealie stores it in steps, notes and ingredient notes, drawn in the app's type.
 * [textStyle] sets the body text; headings keep their relative sizes from the theme.
 */
@Composable
fun SimmerlyMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val type = MaterialTheme.typography
    Markdown(
        content = markdown,
        colors = markdownColor(text = MaterialTheme.colorScheme.onSurface),
        typography = markdownTypography(
            h1 = type.headlineSmall,
            h2 = type.titleLarge,
            h3 = type.titleMedium,
            h4 = type.titleSmall,
            h5 = type.titleSmall,
            h6 = type.titleSmall,
            text = textStyle,
            paragraph = textStyle,
            ordered = textStyle,
            bullet = textStyle,
            list = textStyle,
        ),
        modifier = modifier,
    )
}
