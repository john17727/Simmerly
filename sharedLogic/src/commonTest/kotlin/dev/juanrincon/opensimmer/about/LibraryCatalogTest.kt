package dev.juanrincon.opensimmer.about

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.startsWith
import dev.juanrincon.opensimmer.about.data.LibraryCatalog
import dev.juanrincon.opensimmer.about.domain.BUNDLED_FONTS
import dev.juanrincon.opensimmer.about.domain.filterProjects
import dev.juanrincon.opensimmer.about.domain.licenseFilters
import dev.juanrincon.opensimmer.about.domain.licenseText
import dev.juanrincon.opensimmer.about.domain.materialIconsBundled
import dev.juanrincon.opensimmer.about.domain.projectLicense
import kotlin.test.Test

class LibraryCatalogTest {

    private fun lib(
        id: String,
        name: String,
        version: String = "1.0",
        license: String = "Apache-2.0",
        dev: String? = null,
        org: String? = null,
        scm: String? = null,
        website: String? = null,
    ) = """
        {"uniqueId":"$id","artifactVersion":"$version","name":"$name",
         ${website?.let { "\"website\":\"$it\"," } ?: ""}
         "developers":[${dev?.let { "{\"name\":\"$it\"}" } ?: ""}],
         ${org?.let { "\"organization\":{\"name\":\"$it\"}," } ?: ""}
         ${scm?.let { "\"scm\":{\"url\":\"$it\"}," } ?: ""}
         "licenses":["$license"]}
    """.trimIndent()

    private val json = """
        {"libraries":[
          ${lib("io.ktor:ktor-client-core", "ktor-client-core", "3.6.2", dev = "Jetbrains Team", scm = "https://github.com/ktorio/ktor.git")},
          ${lib("io.ktor:ktor-http", "ktor-http", "3.6.2", dev = "Jetbrains Team", scm = "https://github.com/ktorio/ktor.git")},
          ${lib("androidx.room3:room3-runtime", "Room-Runtime", "3.0.3", org = "The Android Open Source Project", scm = "https://cs.android.com/androidx/platform/frameworks/support")},
          ${lib("androidx.room3:room3-common", "Room-Common", "3.0.3", org = "The Android Open Source Project", scm = "https://cs.android.com/androidx/platform/frameworks/support")},
          ${lib("androidx.compose.ui:ui", "Compose UI", "1.10.0", org = "The Android Open Source Project")},
          ${lib("androidx.compose.material:material-icons-extended", "Compose Material Icons Extended", "1.7.6", org = "The Android Open Source Project")},
          ${lib("org.jetbrains.compose.ui:ui", "Compose UI", "1.13.0", dev = "Compose Multiplatform Team", scm = "https://github.com/JetBrains/compose-multiplatform")},
          ${lib("org.jetbrains.compose.ui:ui-desktop", "Compose UI primitives", "1.10.3", dev = "Compose Multiplatform Team", scm = "https://github.com/JetBrains/compose-jb")},
          ${lib("org.jetbrains.compose.foundation:foundation", "Compose Foundation", "1.13.0", dev = "Compose Multiplatform Team", scm = "https://github.com/JetBrains/compose-multiplatform")},
          ${lib("io.github.vinceglb:filekit-core", "FileKit", "0.17.1", "MIT", dev = "Vincent Guillebaud", scm = "https://github.com/vinceglb/FileKit")},
          ${lib("io.github.vinceglb:filekit-dialogs", "FileKit", "0.17.1", "MIT", dev = "Vincent Guillebaud", scm = "https://github.com/vinceglb/FileKit")},
          ${lib("org.example:odd", "odd", "2.0", "Custom-1", dev = "Someone")}
        ],
        "licenses":{
          "Apache-2.0":{"name":"The Apache Software License, Version 2.0","spdxId":"Apache-2.0"},
          "MIT":{"name":"MIT License","spdxId":"MIT"},
          "Custom-1":{"name":"Custom License"}
        }}
    """.trimIndent()

    private val projects = LibraryCatalog.parse(json)

    @Test
    fun artifactsFromOneRepositoryBecomeOneProject() {
        assertThat(projects.map { it.name }).containsExactly(
            "Compose Multiplatform", "FileKit", "Jetpack Compose", "Ktor", "odd", "Room",
        )
    }

    @Test
    fun aProjectTakesItsMostCommonVersionAndAFriendlyAuthor() {
        val compose = projects.first { it.name == "Compose Multiplatform" }
        assertThat(compose.version).isEqualTo("1.13.0")
        assertThat(compose.author).isEqualTo("JetBrains")
        assertThat(projects.first { it.name == "Room" }.author).isEqualTo("Google")
        assertThat(projects.first { it.name == "Ktor" }.byline).isEqualTo("JetBrains · 3.6.2")
    }

    @Test
    fun materialIconsAreListedWithTheFontsNotTheLibraries() {
        val compose = projects.first { it.name == "Jetpack Compose" }
        assertThat(compose.version).isEqualTo("1.10.0")
        assertThat(projects.map { it.name }).doesNotContain("Compose Material Icons Extended")
    }

    @Test
    fun theFontListOnlyNamesMaterialIconsWhereTheAppBundlesThem() {
        assertThat("Material icons" in BUNDLED_FONTS.map { it.name }).isEqualTo(materialIconsBundled)
    }

    @Test
    fun licensesGetShortNamesFromTheirSpdxId() {
        assertThat(projects.first { it.name == "Ktor" }.license?.short).isEqualTo("Apache 2.0")
        assertThat(projects.first { it.name == "FileKit" }.license?.name).isEqualTo("MIT License")
        val odd = projects.first { it.name == "odd" }.license
        assertThat(odd?.spdxId).isNull()
        assertThat(odd?.name).isEqualTo("Custom License")
    }

    @Test
    fun searchMatchesNameOrAuthorAndTheChipNarrowsByLicense() {
        assertThat(projects.filterProjects("jetbrains", null).map { it.name })
            .containsExactly("Compose Multiplatform", "Ktor")
        assertThat(projects.filterProjects("", "MIT").map { it.name }).containsExactly("FileKit")
        assertThat(projects.filterProjects("kto", "MIT")).isEmpty()
        assertThat(projects.filterProjects("  ROOM ", null).map { it.name }).containsExactly("Room")
    }

    @Test
    fun filterChipsAreOrderedByHowManyProjectsUseThemThenByName() {
        assertThat(projects.licenseFilters()).containsExactly("Apache 2.0", "Custom License", "MIT")
    }

    @Test
    fun licenseTextFillsInTheCopyrightHolderOrIsMissing() {
        val texts = mapOf("MIT" to "MIT License\n\nCopyright (c) <year> <copyright holders>\n", "OFL-1.1" to "SIL OPEN FONT LICENSE")
        val fileKit = projects.first { it.name == "FileKit" }
        assertThat(licenseText(fileKit, texts)).isNotNull().contains("Copyright (c) Vincent Guillebaud")
        assertThat(licenseText(projects.first { it.name == "Ktor" }, texts)).isNull()
        val font = BUNDLED_FONTS.first { it.name == "DM Sans" }
        assertThat(licenseText(font, texts)).isNotNull().startsWith("Copyright Colophon Foundry")
        assertThat(licenseText(projects.first { it.name == "odd" }, texts)).isNull()
    }

    @Test
    fun unknownLicensesFallBackToTheirName() {
        assertThat(projectLicense("WTFPL", "Do What The F You Want").short).isEqualTo("WTFPL")
        assertThat(projectLicense(null, null).name).isEqualTo("Unknown")
        assertThat(projects.map { it.id }).doesNotContain("androidx.compose.material")
    }
}
