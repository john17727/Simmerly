package dev.juanrincon.opensimmer.recipes.share.presentation

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.longDayLabel
import dev.juanrincon.opensimmer.core.presentation.longDayYearLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayYearLabel
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.mealplan.presentation.plusDays
import dev.juanrincon.opensimmer.recipes.share.domain.ShareLink
import dev.juanrincon.opensimmer.recipes.share.domain.looksLikeHomeNetwork
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

enum class ShareTab { Link, Text }

/** What the Link tab shows. */
enum class ShareStep { Loading, New, Ready, List }

enum class ShareSpan(val days: Int?) { Day(1), Week(7), Month(30), PickedDate(null) }

enum class ShareBanner { LinkTurnedOff, LinkCopied }

data class ShareLinkUi(
    val id: String,
    val url: String,
    /** "Jan 22, 2027" */
    val until: String,
    /** "Created today" or "Created Nov 30"; null when the server didn't say. */
    val created: UiText?,
)

data class RecipeShareState(
    val today: LocalDate = LocalDate(1970, 1, 1),
    val tab: ShareTab = ShareTab.Link,
    val step: ShareStep = ShareStep.Loading,
    /** Null until it's known, or when it can't be. */
    val host: String? = null,
    val isOffline: Boolean = false,
    /** The links that work now, newest first. */
    val links: List<ShareLinkUi> = emptyList(),
    /** The link on the Ready step. */
    val currentId: String? = null,
    val span: ShareSpan = ShareSpan.Month,
    /** The day chosen with "Pick a date". */
    val pickedDate: LocalDate? = null,
    val isCreating: Boolean = false,
    val createFailed: Boolean = false,
    /** The link "Turn off this link?" is asking about. */
    val turningOffId: String? = null,
    val isTurningOff: Boolean = false,
    val turnOffFailed: Boolean = false,
    val banner: ShareBanner? = null,
    val parts: ShareParts = ShareParts(),
) {
    val current: ShareLinkUi? get() = links.firstOrNull { it.id == currentId }
    val onHomeNetwork: Boolean get() = host != null && looksLikeHomeNetwork(host)

    /** The last day a new link would work. */
    val lastDay: LocalDate
        get() = span.days?.let { today.plusDays(it) } ?: pickedDate ?: today.plusDays(DEFAULT_DAYS)

    /** "Friday, January 22, 2027"; the year only when it isn't this one. */
    val lastDayLabel: String
        get() = with(lastDay) { if (year == today.year) longDayLabel() else longDayYearLabel() }

    /** "Jan 10" once a day was picked. */
    val pickedDateLabel: String?
        get() = pickedDate?.takeIf { span == ShareSpan.PickedDate }?.monthDayLabel()
}

private const val DEFAULT_DAYS = 30

internal fun ShareLink.toUi(today: LocalDate, zone: TimeZone): ShareLinkUi {
    val until = expiresAt.toLocalDateTime(zone).date
    val made = createdAt?.toLocalDateTime(zone)?.date
    return ShareLinkUi(
        id = id,
        url = url,
        until = until.monthDayYearLabel(),
        created = made?.let {
            when {
                it == today -> uiText(StringKey.ShareLinkCreatedToday)
                it.year == today.year -> uiText(StringKey.ShareLinkCreatedOn, it.monthDayLabel())
                else -> uiText(StringKey.ShareLinkCreatedOn, it.monthDayYearLabel())
            }
        },
    )
}
