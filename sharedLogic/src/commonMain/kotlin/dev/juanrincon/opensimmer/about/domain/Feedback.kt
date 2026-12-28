package dev.juanrincon.opensimmer.about.domain

import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import io.ktor.http.encodeURLParameter

enum class FeedbackKind { Problem, Idea, Other }

/** What "Include app and device details" adds. Never the server address, account or recipes. */
data class FeedbackDetails(
    val appVersion: String,
    /** The build number; null where the platform has none (desktop). */
    val appBuild: String?,
    /** e.g. "Android 16". */
    val os: String,
    /** e.g. "Pixel 9"; blank when unknown. */
    val device: String,
    /** e.g. "3.32.0"; null before the first sync. */
    val mealieVersion: String?,
    /** e.g. "English (United States)". */
    val language: String,
    /** e.g. "System · Dynamic color". */
    val theme: String,
)

/** The preview block, also appended to the issue body and the copied text. */
fun FeedbackDetails.format(): String = buildList {
    add("OpenSimmer ${appVersion.ifBlank { "dev" }}" + (appBuild?.let { " (build $it)" } ?: ""))
    add(listOf(os, device).filter { it.isNotBlank() }.joinToString(" · "))
    mealieVersion?.takeIf { it.isNotBlank() }?.let { add("Mealie v${it.trimStart('v')}") }
    add("Language: $language")
    add("Theme: $theme")
}.joinToString("\n")

/**
 * The theme line of the details, in English like the rest of the report. [dynamicColorOffered]
 * is false where the app has no dynamic color (iOS), so the setting's default isn't reported.
 */
fun feedbackThemeLine(settings: DeviceSettings, dynamicColorOffered: Boolean): String {
    val mode = when (settings.themeMode) {
        ThemeMode.System -> "System"
        ThemeMode.Light -> "Light"
        ThemeMode.Dark -> "Dark"
    }
    val color = if (dynamicColorOffered && settings.dynamicColor) "Dynamic color" else "${settings.accent.name} accent"
    return "$mode · $color"
}

const val FEEDBACK_ISSUES_URL = "https://github.com/john17727/OpenSimmer/issues/new"

private const val TITLE_MAX = 80

/** Browsers and GitHub cut off very long links; keep the whole URL under this many characters. */
private const val URL_MAX = 7_500

private fun FeedbackKind.label(): String? = when (this) {
    FeedbackKind.Problem -> "bug"
    FeedbackKind.Idea -> "enhancement"
    FeedbackKind.Other -> null
}

/** The issue title: the message's first line, shortened to fit. */
fun feedbackTitle(text: String): String {
    val first = text.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    return if (first.length <= TITLE_MAX) first else first.take(TITLE_MAX - 1).trimEnd() + "…"
}

private fun issueBody(text: String, details: FeedbackDetails?): String =
    buildString {
        append(text.trim())
        if (details != null) {
            append("\n\n---\n")
            append(details.format())
        }
    }

/**
 * A link that opens GitHub's new-issue form filled in with the message. Labels only stick for
 * people who can triage the repository; GitHub ignores them otherwise.
 */
fun githubIssueUrl(kind: FeedbackKind, text: String, details: FeedbackDetails?): String {
    val prefix = buildString {
        append(FEEDBACK_ISSUES_URL)
        append("?title=").append(feedbackTitle(text).encodeURLParameter())
        kind.label()?.let { append("&labels=").append(it.encodeURLParameter()) }
        append("&body=")
    }
    var body = issueBody(text, details)
    var encoded = body.encodeURLParameter()
    // Drop the end of the message until the link fits; the details come off first.
    while (prefix.length + encoded.length > URL_MAX && body.isNotEmpty()) {
        body = body.dropLast(maxOf(1, (prefix.length + encoded.length - URL_MAX) / 3)).trimEnd()
        encoded = "$body…".encodeURLParameter()
    }
    return prefix + encoded
}

/** What Copy puts on the clipboard. */
fun feedbackCopyText(kind: FeedbackKind, text: String, details: FeedbackDetails?): String =
    "[${kind.name}]\n\n" + issueBody(text, details)
