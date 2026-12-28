package dev.juanrincon.opensimmer.recipes.domain.query

/**
 * How the shortcut row adapts. A filter set from the Filters sheet on [DAYS_TO_LEARN] different
 * days within [LEARN_WINDOW_DAYS] becomes a shortcut, while the row has room. An unpinned shortcut
 * not tapped for [DROP_AFTER_DAYS] drops out. Days are counted since the epoch, in local time.
 *
 * Use is recorded as it happens, but the row only changes in [refresh], which runs when Recipes
 * opens, so it never shifts under the user's finger.
 */
object ShortcutPolicy {
    const val DAYS_TO_LEARN = 3
    const val LEARN_WINDOW_DAYS = 14
    const val DROP_AFTER_DAYS = 30

    /** What [refresh] changed: the row and usage to keep, and the shortcuts it added or dropped. */
    data class Refresh(
        val settings: RecipeShortcutSettings,
        val added: List<RecipeShortcut>,
        val dropped: List<RecipeShortcut>,
    )

    /**
     * Notes that the filters in [used] (key to label) were turned on from the Filters sheet
     * [today]. Filters already in the row aren't counted, and nothing is while learning is off.
     */
    fun recordUse(settings: RecipeShortcutSettings, used: Map<String, String?>, today: Long): RecipeShortcutSettings {
        if (!settings.autoUpdate || used.isEmpty()) return settings
        val usage = settings.usage.toMutableMap()
        used.forEach { [key, label] ->
            if (settings.shortcuts.any { it.key == key }) return@forEach
            val entry = usage[key] ?: ShortcutUsage()
            usage[key] = ShortcutUsage(
                label = label ?: entry.label,
                days = (entry.days + today).distinct().filter { it.inWindow(today) }.sorted(),
            )
        }
        return settings.copy(usage = usage)
    }

    /** Drops stale shortcuts and adds learned ones, most-used first, up to [ShortcutKeys.MAX]. */
    fun refresh(settings: RecipeShortcutSettings, today: Long): Refresh {
        val stamped = settings.shortcuts.map { if (it.lastUsedDay == null) it.copy(lastUsedDay = today) else it }
        if (!settings.autoUpdate) return Refresh(settings.copy(shortcuts = stamped), emptyList(), emptyList())

        val dropped = stamped.filter { !it.pinned && today - (it.lastUsedDay ?: today) >= DROP_AFTER_DAYS }
        val kept = stamped - dropped.toSet()
        val usage = settings.usage
            .mapValues { [_, entry] -> entry.copy(days = entry.days.filter { it.inWindow(today) }) }
            .filterValues { it.days.isNotEmpty() }
        val added = usage.entries
            .filter { [key, entry] -> entry.days.size >= DAYS_TO_LEARN && kept.none { it.key == key } }
            .sortedWith(compareByDescending<Map.Entry<String, ShortcutUsage>> { it.value.days.size }.thenByDescending { it.value.days.max() })
            .take((ShortcutKeys.MAX - kept.size).coerceAtLeast(0))
            .map { [key, entry] -> RecipeShortcut(key, label = entry.label, isNew = true, lastUsedDay = today) }
        return Refresh(
            settings = settings.copy(shortcuts = kept + added, usage = usage - added.map { it.key }.toSet()),
            added = added,
            dropped = dropped,
        )
    }

    // Only old days fall out; a day after today (the clock was set back) still counts.
    private fun Long.inWindow(today: Long) = this > today - LEARN_WINDOW_DAYS
}
