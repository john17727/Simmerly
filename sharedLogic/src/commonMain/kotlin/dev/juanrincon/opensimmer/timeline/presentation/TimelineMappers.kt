package dev.juanrincon.opensimmer.timeline.presentation

import dev.juanrincon.opensimmer.timeline.domain.TimelineEvent
import dev.juanrincon.opensimmer.timeline.presentation.models.TimelineEventUi

fun TimelineEvent.toUi(): TimelineEventUi = TimelineEventUi(
    id = id,
    type = type,
    subject = subject,
    message = message?.takeIf { it.isNotBlank() },
    date = formatTimelineDate(timestamp),
    shortDate = formatMonthDay(timestamp),
    authorName = authorName,
    authorInitials = authorName.split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() },
    authorImage = authorImage,
    image = image,
    canEdit = canEdit,
)
