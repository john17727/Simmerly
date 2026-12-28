package dev.juanrincon.opensimmer.core.data.remote

/** The image files Mealie serves for each recipe (its `ImageType` enum). */
internal enum class RecipeImageSize(val fileName: String) {
    /** The full-size image. For the detail hero. */
    Original("original.webp"),

    /** A reduced image (about 600px wide). Plenty for list/search thumbnails, and far cheaper to
     * download, decode and cache than [Original]. */
    Thumbnail("min-original.webp"),
}

/**
 * The URL of a recipe's image on [host], or an empty string while the host is unknown.
 *
 * [imageKey] is the recipe's `image` field, which Mealie changes with every new photo while the
 * path stays the same. Carrying it makes a new photo a new URL, so image caches don't keep showing
 * the old one. Null when the recipe isn't cached and its key isn't known.
 */
internal fun recipeImageUrl(
    host: String?,
    recipeId: String,
    imageKey: String?,
    size: RecipeImageSize = RecipeImageSize.Original,
): String {
    if (host == null) return ""
    return withRecipeImageKey("$host/api/media/recipes/$recipeId/images/${size.fileName}", imageKey)
}

/** [url] of a recipe image, carrying [imageKey] in place of any key it had. */
internal fun withRecipeImageKey(url: String, imageKey: String?): String {
    val key = cleanImageKey(imageKey)
    val path = url.substringBefore('?')
    return if (key == null || path.isEmpty()) path else "$path?version=$key"
}

/** [raw] with only what is safe in both a URL and a file name; null when nothing is left. */
internal fun cleanImageKey(raw: String?): String? =
    raw?.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }?.takeIf { it.isNotEmpty() }

/** The recipe and image key in a [recipeImageUrl]; null for any other URL, like a timeline photo's. */
internal fun parseRecipeImageUrl(url: String): Pair<String, String?>? =
    RECIPE_IMAGE.find(url)?.let { it.groupValues[1] to it.groupValues[2].ifEmpty { null } }

private val RECIPE_IMAGE = Regex("""/api/media/recipes/([^/]+)/images/[^/]+\.webp(?:\?version=([\w-]+))?$""")

/** The image files Mealie serves for a timeline event photo. */
internal enum class TimelineImageSize(val fileName: String) {
    Original("original.webp"),
    Thumbnail("min-original.webp"),
}

/** The URL of a timeline event's photo on [host], or an empty string while the host is unknown. */
internal fun timelineImageUrl(
    host: String?,
    recipeId: String,
    eventId: String,
    size: TimelineImageSize = TimelineImageSize.Original,
): String {
    if (host == null) return ""
    return "$host/api/media/recipes/$recipeId/images/timeline/$eventId/${size.fileName}"
}
