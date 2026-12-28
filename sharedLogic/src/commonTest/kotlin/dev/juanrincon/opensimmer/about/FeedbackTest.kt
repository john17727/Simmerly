package dev.juanrincon.opensimmer.about

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.endsWith
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThanOrEqualTo
import assertk.assertions.startsWith
import dev.juanrincon.opensimmer.about.domain.FEEDBACK_ISSUES_URL
import dev.juanrincon.opensimmer.about.domain.FeedbackDetails
import dev.juanrincon.opensimmer.about.domain.FeedbackKind
import dev.juanrincon.opensimmer.about.domain.feedbackCopyText
import dev.juanrincon.opensimmer.about.domain.feedbackThemeLine
import dev.juanrincon.opensimmer.about.domain.feedbackTitle
import dev.juanrincon.opensimmer.about.domain.format
import dev.juanrincon.opensimmer.about.domain.githubIssueUrl
import dev.juanrincon.opensimmer.settings.domain.AccentColor
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import kotlin.test.Test

class FeedbackTest {

    private val details = FeedbackDetails(
        appVersion = "1.0.0",
        appBuild = "42",
        os = "Android 16",
        device = "Pixel 9",
        mealieVersion = "v3.32.0",
        language = "English (United States)",
        theme = "System · Dynamic color",
    )

    @Test
    fun detailsReadLikeTheDesign() {
        assertThat(details.format()).isEqualTo(
            "OpenSimmer 1.0.0 (build 42)\nAndroid 16 · Pixel 9\nMealie v3.32.0\nLanguage: English (United States)\nTheme: System · Dynamic color"
        )
        val desktop = details.copy(appBuild = null, device = "", mealieVersion = null)
        assertThat(desktop.format()).isEqualTo(
            "OpenSimmer 1.0.0\nAndroid 16\nLanguage: English (United States)\nTheme: System · Dynamic color"
        )
    }

    @Test
    fun theTitleIsTheFirstLineShortened() {
        assertThat(feedbackTitle("\n  Lists reset\nmore")).isEqualTo("Lists reset")
        val long = feedbackTitle("x".repeat(200))
        assertThat(long.length).isEqualTo(80)
        assertThat(long).endsWith("…")
    }

    @Test
    fun theIssueLinkCarriesTitleLabelAndEncodedBody() {
        val url = githubIssueUrl(FeedbackKind.Problem, "Lists reset & jump\nsecond line", details)
        assertThat(url).startsWith("$FEEDBACK_ISSUES_URL?title=Lists%20reset%20%26%20jump&labels=bug&body=")
        assertThat(url).contains("Pixel%209")
        assertThat(githubIssueUrl(FeedbackKind.Idea, "x", null)).contains("labels=enhancement")
        assertThat(githubIssueUrl(FeedbackKind.Other, "x", null)).doesNotContain("labels=")
        assertThat(githubIssueUrl(FeedbackKind.Problem, "x", null)).doesNotContain("Pixel")
    }

    @Test
    fun aVeryLongMessageIsCutSoTheLinkStillOpens() {
        val url = githubIssueUrl(FeedbackKind.Other, "word ".repeat(5_000), details)
        assertThat(url.length).isLessThanOrEqualTo(7_600)
        assertThat(url).endsWith("%E2%80%A6")
    }

    @Test
    fun copiedTextNamesTheKindAndAddsDetailsWhenIncluded() {
        assertThat(feedbackCopyText(FeedbackKind.Idea, "Add timers ", details))
            .isEqualTo("[Idea]\n\nAdd timers\n\n---\n" + details.format())
        assertThat(feedbackCopyText(FeedbackKind.Other, "Thanks", null)).isEqualTo("[Other]\n\nThanks")
    }

    @Test
    fun themeLineNamesDynamicColorOnlyWhereTheAppOffersIt() {
        val settings = DeviceSettings(themeMode = ThemeMode.Dark, dynamicColor = true, accent = AccentColor.Coral)
        assertThat(feedbackThemeLine(settings, dynamicColorOffered = true)).isEqualTo("Dark · Dynamic color")
        assertThat(feedbackThemeLine(settings, dynamicColorOffered = false)).isEqualTo("Dark · Coral accent")
        assertThat(feedbackThemeLine(settings.copy(dynamicColor = false), dynamicColorOffered = true))
            .isEqualTo("Dark · Coral accent")
    }
}
