package dev.juanrincon.opensimmer.recipes.domain

import app.tracktion.core.domain.util.Error

sealed interface RecipesError : Error {
    data object FetchError : RecipesError
    data object UnknownError : RecipesError
    data object UpdateError : RecipesError
    data object DeleteError : RecipesError
}