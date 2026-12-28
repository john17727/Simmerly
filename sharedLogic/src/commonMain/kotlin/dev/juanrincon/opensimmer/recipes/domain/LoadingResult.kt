package dev.juanrincon.opensimmer.recipes.domain

sealed interface LoadingResult<out T> {
    data object Loading : LoadingResult<Nothing>
    data object Refreshing : LoadingResult<Nothing>
    data object RefreshComplete : LoadingResult<Nothing>
    data class Loaded<T>(val data: T) : LoadingResult<T>
}