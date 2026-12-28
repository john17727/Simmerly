package dev.juanrincon.opensimmer.recipes.presentation.comments.models

import dev.juanrincon.opensimmer.core.presentation.UiText

data class CommentUi(
    val id: String,
    val text: String,
    val author: String,
    val date: UiText,
    val isAuthor: Boolean,
    val image: String
)
