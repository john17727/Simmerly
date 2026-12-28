package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.compose.MarkdownElement
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownAnimations
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.rememberMarkdownState

/**
 * Markdown as Mealie stores it in steps, notes and ingredient notes, drawn in the app's type.
 * [textStyle] sets the body text; headings keep their relative sizes from the theme.
 *
 * Recipe text is short, so it's parsed while composing: the text is there on the first frame
 * instead of pushing the page down a moment later.
 */
@Composable
fun OpenSimmerMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val type = MaterialTheme.typography
    Markdown(
        markdownState = rememberMarkdownState(markdown, immediate = true),
        colors = markdownColor(text = color),
        typography = markdownTypography(
            h1 = type.headlineSmall,
            h2 = type.titleLarge,
            h3 = type.titleMedium,
            h4 = type.titleSmall,
            h5 = type.titleSmall,
            h6 = type.titleSmall,
            text = textStyle,
            quote = textStyle.copy(fontStyle = FontStyle.Italic),
            paragraph = textStyle,
            ordered = textStyle,
            bullet = textStyle,
            list = textStyle,
            // No size here, so a link matches the text around it.
            textLink = TextLinkStyles(
                SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
            ),
        ),
        // Enough for a new paragraph to look different from a new line.
        padding = markdownPadding(block = 6.dp),
        // Cooks press Enter once and expect a new line, which is also how Mealie shows it.
        annotator = markdownAnnotator(markdownAnnotatorConfig(eolAsNewLine = true)),
        animations = markdownAnimations(animateTextSize = { this }),
        success = { state, components, contentModifier ->
            Column(contentModifier) {
                state.node.children.forEachIndexed { index, node ->
                    // The gap goes between blocks, not above the first, so one line sits like a plain Text.
                    MarkdownElement(node, components, state.content, includeSpacer = index != 0)
                }
            }
        },
        modifier = modifier,
    )
}
