import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.aboutlibraries)
}

kotlin {
    android {
        namespace = "dev.juanrincon.opensimmer.ui"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
    }

    jvm()

    sourceSets {
        androidMain.dependencies {
            implementation(libs.runtime)
            implementation(libs.ui.tooling.preview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.browser)
        }
        commonMain.dependencies {
            api(projects.sharedLogic)

            implementation(libs.runtime)
            implementation(libs.foundation)
            implementation(libs.material3)
            implementation(libs.ui)
            implementation(libs.components.resources)
            implementation(libs.ui.tooling.preview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.material.icons.extended)
            implementation(libs.material3.adaptive.navigation.suite)

            // Coil
            implementation(libs.coil.compose)
            implementation(libs.coil.network.okhttp)
            implementation(libs.coil.svg)
            implementation(libs.markdown.renderer.m3)
            implementation(libs.reorderable)

            // QR codes for invite links (encoding only; drawn with Compose)
            implementation(libs.qrcode.kotlin)

            // Koin Compose integrations
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.compose.viewmodel.navigation)
            implementation(libs.koin.compose.navigation3)

            // Paging 3 Compose
            implementation(libs.androidx.paging.compose)

            // Material 3 Adaptive
            implementation(libs.adaptive)
            implementation(libs.adaptive.layout)
            implementation(libs.adaptive.navigation)


            // Navigation
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.navigation3.material3.adaptive)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)

            // Photo picker / camera for timeline entries
            implementation(libs.filekit.dialogs.compose)

            // Orbit Compose
            implementation(libs.orbit.compose)
        }

        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.ui.test)
            // Skia for this machine, which the UI tests draw with.
            implementation(compose.desktop.currentOs)
        }

        all {
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }
    }
}

aboutLibraries {
    // Only the plugin's own data; no network calls during a build.
    offlineMode = true
    collect {
        fetchRemoteLicense = false
        fetchRemoteFunding = false
        // What ships: the Android and desktop runtime classpaths, plus the app modules' own
        // dependencies (declared below). Leaves out compile-only, hot reload and tooling classpaths.
        filterVariants.addAll("android", "jvm", "appModules")
    }
    library {
        // Debug-only tooling pulled in by androidRuntimeClasspath(libs.ui.tooling).
        exclusionPatterns.addAll(
            Regex("androidx\\.test.*").toPattern(),
            Regex("androidx\\.compose\\.ui:ui-tooling.*").toPattern(),
        )
    }
    export {
        outputFile = file("src/commonMain/composeResources/files/aboutlibraries.json")
        excludeFields.addAll("funding")
        prettyPrint = true
    }
}

compose.resources {
    packageOfResClass = "opensimmer.shared.generated.resources"
}

/**
 * The app modules depend on this one, so their own libraries can't be collected from here directly.
 * They are listed in this configuration only so the license list includes them; nothing resolves it
 * for a build. Keep in step with androidApp/ and desktopApp/ build files.
 */
val appModulesRuntimeClasspath = configurations.create("appModulesRuntimeClasspath") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    androidRuntimeClasspath(libs.ui.tooling)

    appModulesRuntimeClasspath(libs.androidx.core.splashscreen)
    appModulesRuntimeClasspath(libs.androidx.work.runtime)
    appModulesRuntimeClasspath(libs.androidx.profileinstaller)
    appModulesRuntimeClasspath(libs.kotlinx.coroutinesSwing)
    appModulesRuntimeClasspath(libs.splashify)
}

composeCompiler {
    // sharedLogic has no Compose compiler, so its models (e.g. RecipeSummary with its List<Tag>)
    // are inferred as unstable and recompose every card that holds them. They are immutable.
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_stability.conf"))
}

// Regenerate the license list from the current dependencies before Compose reads its resources.
// Every Compose resources task for commonMain reads the folder the list is written into.
tasks.matching { it.name.endsWith("ForCommonMain") }.configureEach {
    dependsOn("exportLibraryDefinitions")
}
