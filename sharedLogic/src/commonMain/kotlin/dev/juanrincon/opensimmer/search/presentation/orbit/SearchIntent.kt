package dev.juanrincon.opensimmer.search.presentation.orbit

sealed interface SearchIntent {
    /** Search came up: a good moment to bring the lists and the plan up to date. */
    data object Opened : SearchIntent
    /** Search was left for good, so the next one starts empty. */
    data object Closed : SearchIntent
    data class QueryChanged(val query: String) : SearchIntent
    data class ScopeSelected(val scope: SearchScope) : SearchIntent
    /** The keyboard's search key, or a result was opened: the search is worth remembering. */
    data object Submitted : SearchIntent
}
