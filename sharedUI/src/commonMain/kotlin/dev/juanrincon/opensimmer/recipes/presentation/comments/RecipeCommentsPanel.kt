package dev.juanrincon.opensimmer.recipes.presentation.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsSideEffect
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import org.orbitmvi.orbit.compose.collectSideEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.recipes.presentation.comments.models.CommentUi
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsIntent
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import org.orbitmvi.orbit.compose.collectAsState
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.comments_close_comments
import opensimmer.shared.generated.resources.comments_comments
import opensimmer.shared.generated.resources.comments_join_the_conversation
import opensimmer.shared.generated.resources.comments_no_comments_yet_start_the_conversation
import opensimmer.shared.generated.resources.comments_post_comment

/**
 * Comments sheet from the "Recipe detail, comments open" design: a tinted side sheet with
 * a serif title and count, a close button, top-aligned comments with initial avatars, and a
 * composer pinned under a rule. Shown in the list-detail scene's extra pane at every width.
 */
@Composable
fun RecipeCommentsPanel(
    recipeId: String,
    onClose: () -> Unit,
    viewModel: RecipeCommentsViewModel = koinViewModel { parametersOf(recipeId) },
    modifier: Modifier = Modifier
) {
    val state by viewModel.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is RecipeCommentsSideEffect.ShowMessage -> scope.launch { snackbar.showSnackbar(effect.message.asStringSuspend()) }
        }
    }
    PanelContent(
        snackbar = snackbar,
        state = state,
        onEvent = viewModel::onEvent,
        onClose = onClose,
        modifier = modifier
    )
}

@Composable
private fun PanelContent(
    state: RecipeCommentsState,
    onEvent: (RecipeCommentsIntent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val scheme = MaterialTheme.colorScheme
    // Same tint as the detail cards (the design's #f9f9fa), with a rule down the left edge.
    Row(modifier = modifier.background(scheme.surfaceContainerLow)) {
        // The edge rule only means something when the sheet sits beside the recipe.
        if (isMediumWidthOrWider()) VerticalDivider(color = scheme.outlineVariant)
        PanelBody(state, onEvent, onClose, snackbar, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun PanelBody(
    state: RecipeCommentsState,
    onEvent: (RecipeCommentsIntent) -> Unit,
    onClose: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 72.dp)
                .padding(start = 24.dp, end = 8.dp)
        ) {
            Text(
                stringResource(Res.string.comments_comments),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.comments_close_comments))
            }
        }
        HorizontalDivider(color = scheme.outlineVariant)
        val listState = rememberLazyListState()
        // Keep the newest comment in view: on first load and after posting one.
        LaunchedEffect(state.comments.lastOrNull()?.id) {
            if (state.comments.isNotEmpty()) listState.animateScrollToItem(state.comments.lastIndex)
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(state.comments, key = { it.id }) { comment ->
                    PanelComment(comment, modifier = Modifier.animateItem())
                }
            }
            if (state.comments.isEmpty()) {
                Text(
                    stringResource(Res.string.comments_no_comments_yet_start_the_conversation),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp)
                )
            }
            SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
        }
        HorizontalDivider(color = scheme.outlineVariant)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surface)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)
        ) {
            SyncedOutlinedTextField(
                value = state.commentText,
                onValueChange = { onEvent(RecipeCommentsIntent.OnCommentTextChanged(it)) },
                placeholder = { Text(stringResource(Res.string.comments_join_the_conversation)) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = { onEvent(RecipeCommentsIntent.OnSendCommentClicked) },
                enabled = state.canSend,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Default.Send, contentDescription = stringResource(Res.string.comments_post_comment))
            }
        }
    }
}

/** The commenter's photo, or their initial on a tinted circle while it loads or when there is none. */
@Composable
private fun CommenterAvatar(name: String, imageUrl: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val initial: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(scheme.tertiaryContainer)
        ) {
            Text(
                text = name.firstOrNull()?.uppercase().orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onTertiaryContainer
            )
        }
    }
    Box(modifier = modifier.size(36.dp).clip(CircleShape)) {
        if (imageUrl.isBlank()) {
            initial()
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalPlatformContext.current).data(imageUrl).build(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                loading = { initial() },
                error = { initial() },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun PanelComment(comment: CommentUi, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CommenterAvatar(name = comment.author, imageUrl = comment.image)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    comment.author,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    comment.date.asString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Text(comment.text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Preview
@Composable
fun RecipeCommentsPanelPreview() {
    OpenSimmerTheme {
        PanelContent(
            state = RecipeCommentsState(
                comments = listOf(
                    CommentUi(
                        id = "1",
                        author = "Juan Rincon",
                        text = "This is a comment",
                        date = UiText.Dynamic("3 days ago"),
                        isAuthor = true,
                        image = ""
                    ),
                    CommentUi(
                        id = "2",
                        author = "Sara Velasco",
                        text = "This is another comment",
                        date = UiText.Dynamic("2 hours ago"),
                        isAuthor = false,
                        image = ""
                    ),
                    CommentUi(
                        id = "3",
                        author = "Sara Velasco",
                        text = "This is a very long comment about how long comments are great at testing the ui format for long comments",
                        date = UiText.Dynamic("2 hours ago"),
                        isAuthor = false,
                        image = ""
                    )
                )
            ),
            onEvent = {},
            onClose = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}