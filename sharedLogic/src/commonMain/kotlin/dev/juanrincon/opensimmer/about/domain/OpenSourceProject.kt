package dev.juanrincon.opensimmer.about.domain

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText

enum class ProjectKind { App, Library, Font }

/** A license as the Licenses screen shows it: full name on the detail page, short name on tags and chips. */
data class ProjectLicense(
    /** SPDX id, e.g. `Apache-2.0`; null when the library names a license SPDX doesn't know. */
    val spdxId: String?,
    val name: String,
    val short: String,
)

/** One entry on the Licenses screen: a project, which may ship as several artifacts. */
data class OpenSourceProject(
    val id: String,
    val name: String,
    val author: String,
    val version: String?,
    /** For fonts, what the app uses them for, in place of a version. */
    val usedFor: UiText? = null,
    val licenses: List<ProjectLicense>,
    val website: String?,
    val kind: ProjectKind,
) {
    val license: ProjectLicense? get() = licenses.firstOrNull()

    /** The second line of a row: "JetBrains · 3.6.2". */
    val byline: String get() = listOfNotNull(author.takeIf { it.isNotBlank() }, version).joinToString(" · ")
}

const val APP_PROJECT_ID = "opensimmer"

/** SPDX ids of the license texts bundled with the app. */
val BUNDLED_LICENSE_TEXTS = listOf("Apache-2.0", "MIT", "BSD-3-Clause", "LGPL-2.1-or-later", "OFL-1.1")

private val KNOWN_LICENSES = mapOf(
    "Apache-2.0" to ("Apache License 2.0" to "Apache 2.0"),
    "MIT" to ("MIT License" to "MIT"),
    "OFL-1.1" to ("SIL Open Font License 1.1" to "OFL 1.1"),
    "BSD-3-Clause" to ("BSD 3-Clause License" to "BSD 3-Clause"),
    "BSD-2-Clause" to ("BSD 2-Clause License" to "BSD 2-Clause"),
    "LGPL-2.1-or-later" to ("GNU LGPL 2.1 or later" to "LGPL 2.1+"),
    "EPL-2.0" to ("Eclipse Public License 2.0" to "EPL 2.0"),
)

/** Names a license from its SPDX id, falling back to the [name] the library gave. */
fun projectLicense(spdxId: String?, name: String?): ProjectLicense {
    KNOWN_LICENSES[spdxId]?.let { [full, short] -> return ProjectLicense(spdxId, full, short) }
    val label = name?.takeIf { it.isNotBlank() } ?: spdxId ?: "Unknown"
    return ProjectLicense(spdxId, label, spdxId ?: label)
}

/**
 * The license text to show for [project], from the bundled SPDX [texts]; null when the app has
 * none for its license. Fills in the copyright line of templates that have one.
 */
fun licenseText(project: OpenSourceProject, texts: Map<String, String>): String? {
    val spdx = project.license?.spdxId ?: return null
    val text = texts[spdx] ?: return null
    val holder = project.author.ifBlank { project.name }
    return when (spdx) {
        "MIT" -> text.replace("<year> <copyright holders>", holder)
        "BSD-3-Clause", "BSD-2-Clause" -> text.replace("<year> <owner>", holder)
        "OFL-1.1" -> "Copyright $holder\n\nThis Font Software is licensed under the SIL Open Font License, Version 1.1.\n\n$text"
        else -> text
    }
}

/** Projects whose name or author contains [query] (any case) and, unless [filter] is null, carry that license. */
fun List<OpenSourceProject>.filterProjects(query: String, filter: String?): List<OpenSourceProject> {
    val q = query.trim()
    return filter { project ->
        (q.isEmpty() || project.name.contains(q, ignoreCase = true) || project.author.contains(q, ignoreCase = true)) &&
            (filter == null || project.licenses.any { it.short == filter })
    }
}

/** The license filter chips after "All": most used first. */
fun List<OpenSourceProject>.licenseFilters(): List<String> =
    flatMap { project -> project.licenses.map { it.short }.distinct() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }

/**
 * Whether the app draws its icons with the bundled Material icons. Android and desktop do; iOS
 * uses the system's SF Symbols, which aren't open source.
 */
internal expect val materialIconsBundled: Boolean

private val MATERIAL_ICONS = OpenSourceProject(
    id = "font:material-icons",
    name = "Material icons",
    author = "Google",
    version = null,
    usedFor = uiText(StringKey.LicenseUsedForIcons),
    licenses = listOf(projectLicense("Apache-2.0", null)),
    website = "https://fonts.google.com/icons",
    kind = ProjectKind.Font,
)

/** The fonts and icons bundled with the app on this platform; not Gradle dependencies, so listed here. */
val BUNDLED_FONTS: List<OpenSourceProject> = listOf(
    OpenSourceProject(
        id = "font:dm-sans",
        name = "DM Sans",
        author = "Colophon Foundry",
        version = null,
        usedFor = uiText(StringKey.LicenseUsedForBodyText),
        licenses = listOf(projectLicense("OFL-1.1", null)),
        website = "https://github.com/googlefonts/dm-fonts",
        kind = ProjectKind.Font,
    ),
    OpenSourceProject(
        id = "font:dm-serif-display",
        name = "DM Serif Display",
        author = "Colophon Foundry, Frank Grießhammer",
        version = null,
        usedFor = uiText(StringKey.LicenseUsedForHeadings),
        licenses = listOf(projectLicense("OFL-1.1", null)),
        website = "https://github.com/googlefonts/dm-fonts",
        kind = ProjectKind.Font,
    ),
) + listOfNotNull(MATERIAL_ICONS.takeIf { materialIconsBundled })

fun appProject(version: String): OpenSourceProject = OpenSourceProject(
    id = APP_PROJECT_ID,
    name = "OpenSimmer",
    author = "Juan Rincon",
    version = version.ifBlank { null },
    licenses = listOf(projectLicense("Apache-2.0", null)),
    website = OPENSIMMER_REPO_URL,
    kind = ProjectKind.App,
)

const val OPENSIMMER_REPO_URL = "https://github.com/john17727/OpenSimmer"
