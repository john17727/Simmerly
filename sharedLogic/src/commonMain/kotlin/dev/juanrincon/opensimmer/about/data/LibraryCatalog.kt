package dev.juanrincon.opensimmer.about.data

import dev.juanrincon.opensimmer.about.domain.OpenSourceProject
import dev.juanrincon.opensimmer.about.domain.ProjectKind
import dev.juanrincon.opensimmer.about.domain.projectLicense
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Reads the library list the AboutLibraries Gradle plugin writes at build time
 * (`sharedUI/src/commonMain/composeResources/files/aboutlibraries.json`) and folds its artifacts
 * into projects: Ktor's twenty-odd artifacts become one "Ktor" row.
 */
object LibraryCatalog {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<OpenSourceProject> {
        val catalog = json.decodeFromString<CatalogDto>(text)
        return catalog.libraries
            .filterNot { lib -> EXCLUDED.any { lib.uniqueId.startsWith(it) } }
            .groupBy(::projectKey)
            .map { [key, libs] -> toProject(key, libs, catalog.licenses) }
            .sortedBy { it.name.lowercase() }
    }

    private fun toProject(key: String, libs: List<LibraryDto>, licenses: Map<String, LicenseDto>): OpenSourceProject {
        val main = mainArtifact(key, libs)
        val licenseIds = libs.flatMap { it.licenses }.distinct()
        return OpenSourceProject(
            id = key,
            name = PROJECT_NAMES[key] ?: main.name?.takeIf { it.isNotBlank() } ?: main.uniqueId.substringAfter(':'),
            author = author(libs),
            version = libs.mapNotNull { it.artifactVersion }.mostCommon(),
            licenses = licenseIds.map { id ->
                // A license the catalog describes without an SPDX id is a custom one; keep its name.
                val dto = licenses[id]
                projectLicense(spdxId = if (dto == null) id else dto.spdxId, name = dto?.name)
            },
            website = main.website ?: main.scm?.url,
            kind = ProjectKind.Library,
        )
    }

    /** The artifact that names the project: the one called after its group (androidx.room3:room3), else the shortest name. */
    private fun mainArtifact(key: String, libs: List<LibraryDto>): LibraryDto {
        val last = key.substringAfterLast('.').substringAfterLast('/')
        return libs.firstOrNull { it.uniqueId.substringAfter(':') == last }
            ?: libs.groupingBy { it.name }.eachCount().maxByOrNull { it.value }?.key
                ?.takeIf { name -> libs.count { it.name == name } > 1 }
                ?.let { name -> libs.first { it.name == name } }
            ?: libs.minBy { it.name?.length ?: Int.MAX_VALUE }
    }

    private fun author(libs: List<LibraryDto>): String {
        val raw = libs.firstNotNullOfOrNull { it.organization?.name?.takeIf(String::isNotBlank) }
            ?: libs.firstNotNullOfOrNull { lib -> lib.developers.firstNotNullOfOrNull { it.name?.takeIf(String::isNotBlank) } }
            ?: return ""
        return when {
            raw.contains("jetbrains", ignoreCase = true) || raw == "Compose Multiplatform Team" -> "JetBrains"
            raw == "The Android Open Source Project" -> "Google"
            else -> raw
        }
    }

    private fun <T> List<T>.mostCommon(): T? = groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    /**
     * Artifacts from one source repository are one project. AndroidX keeps everything in one
     * repository, so there the Maven group decides (all of Compose counts as one).
     */
    internal fun projectKey(lib: LibraryDto): String {
        val group = lib.uniqueId.substringBefore(':')
        if (group.startsWith("androidx.")) {
            val area = group.split('.')[1]
            return "androidx.$area"
        }
        val repo = listOfNotNull(lib.scm?.url, lib.website).firstNotNullOfOrNull { url ->
            GITHUB.find(url)?.let { "${it.groupValues[1]}/${it.groupValues[2]}".lowercase() }
        }
        return repo?.let { REPO_ALIASES[it] ?: it }?.let { "github:$it" } ?: group
    }

    private val GITHUB = Regex("""github\.com/([^/]+)/([^/#?]+?)(?:\.git)?(?:[/#?]|$)""")

    private val REPO_ALIASES = mapOf("jetbrains/compose-jb" to "jetbrains/compose-multiplatform")

    /** Listed under "Fonts and icons" instead. */
    private val EXCLUDED = listOf("androidx.compose.material:material-icons-")

    private val PROJECT_NAMES = mapOf(
        "github:jetbrains/compose-multiplatform" to "Compose Multiplatform",
        "github:jetbrains/kotlin" to "Kotlin",
        "github:ktorio/ktor" to "Ktor",
        "github:kotlin/kotlinx.coroutines" to "Kotlin coroutines",
        "github:kotlin/kotlinx.serialization" to "kotlinx.serialization",
        "github:coil-kt/coil" to "Coil",
        "github:arrow-kt/arrow" to "Arrow",
        "github:orbit-mvi/orbit-mvi" to "Orbit MVI",
        "github:square/okhttp" to "OkHttp",
        "github:lysine-dev/okio" to "Okio",
        "github:square/okio" to "Okio",
        "androidx.compose" to "Jetpack Compose",
        "androidx.room3" to "Room",
        "androidx.lifecycle" to "Lifecycle",
        "androidx.navigation" to "Navigation",
        "androidx.navigation3" to "Navigation 3",
        "androidx.datastore" to "DataStore",
        "androidx.paging" to "Paging",
        "androidx.work" to "WorkManager",
        "androidx.sqlite" to "SQLite",
    )
}

@Serializable
internal data class CatalogDto(
    val libraries: List<LibraryDto> = emptyList(),
    val licenses: Map<String, LicenseDto> = emptyMap(),
)

@Serializable
internal data class LibraryDto(
    val uniqueId: String,
    val artifactVersion: String? = null,
    val name: String? = null,
    val website: String? = null,
    val developers: List<DeveloperDto> = emptyList(),
    val organization: OrganizationDto? = null,
    val scm: ScmDto? = null,
    val licenses: List<String> = emptyList(),
)

@Serializable
internal data class DeveloperDto(val name: String? = null)

@Serializable
internal data class OrganizationDto(val name: String? = null)

@Serializable
internal data class ScmDto(val url: String? = null)

@Serializable
internal data class LicenseDto(val name: String? = null, val spdxId: String? = null)
