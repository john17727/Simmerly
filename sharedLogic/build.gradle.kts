import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.swiftexport.ExperimentalSwiftExportDsl
import org.jetbrains.kotlin.gradle.plugin.mpp.export.SwiftExportVisibility

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
    alias(libs.plugins.aboutlibraries)
}

kotlin {
    android {
        namespace = "dev.juanrincon.opensimmer.logic"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
    }

    iosArm64()
    iosSimulatorArm64()

    export {
        @OptIn(ExperimentalSwiftExportDsl::class)
        swift {
            moduleName = "Shared"
            rootPackage = "dev.juanrincon.opensimmer"
            xcodeIntegration {
                // Library types stay behind sharedLogic's own API. Exporting them in full
                // breaks the beta translator (Arrow's `operator fun of`, Paging's `import builtin`).
                listOf(
                    libs.arrow.core, libs.arrow.fx.coroutines,
                    libs.ktor.client.core, libs.ktor.client.content.negotiation,
                    libs.ktor.client.auth, libs.ktor.client.logging,
                    libs.ktor.serialization.kotlinx.json,
                    libs.koin.core, libs.koin.core.viewmodel,
                    libs.androidx.datastore, libs.androidx.datastore.preferences,
                    libs.androidx.room.runtime, libs.androidx.sqlite.bundled,
                    libs.androidx.paging.common,
                    libs.orbit.core, libs.orbit.viewmodel,
                ).forEach { configure(it) { visibility = SwiftExportVisibility.HIDDEN } }
            }
        }
    }

    jvm()

    compilerOptions {
        // Room's generated OpenSimmerDatabaseConstructor is an `expect object` with per-target
        // `actual`s, and expect/actual classes are still Beta (KT-61573).
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        androidMain.dependencies {
            // Ktor
            implementation(libs.ktor.client.android)

            // Koin
            implementation(libs.koin.android)
        }
        commonMain.dependencies {
            // ViewModel (non-Compose) — every ViewModel extends this
            api(libs.androidx.lifecycle.viewmodel)

            // Ktor and Kotlinx Serialization through Ktor
            api(libs.bundles.ktor)

            // Koin
            api(project.dependencies.platform(libs.koin.bom))
            api(libs.koin.core)
            api(libs.koin.core.viewmodel)

            // DataStore
            api(libs.androidx.datastore)
            api(libs.androidx.datastore.preferences)

            // Kotlinx DateTime
            api(libs.kotlinx.datetime)

            // Room
            api(libs.androidx.room.runtime)
            api(libs.androidx.sqlite.bundled)

            // Paging 3 (common, non-Compose)
            api(libs.androidx.paging.common)

            // Arrow
            api(libs.arrow.core)
            api(libs.arrow.fx.coroutines)

            // Orbit
            api(libs.orbit.core)
            api(libs.orbit.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.assertk)
            implementation(libs.turbine)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.orbit.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }
        jvmTest.dependencies {
            // Migration tests run the exported schemas through a real database
            implementation(libs.androidx.room.testing)
            // Resolving every definition of the real Koin modules
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.test)
        }
        jvmMain.dependencies {
            // Ktor
            implementation(libs.ktor.client.java)
        }
        iosMain.dependencies {
            // Ktor
            implementation(libs.ktor.client.darwin)
        }

        all {
            /*
            Room generates file without this annotation tag. This lines tells it to
            not ignore the annotation.
             */
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }
    }
}


dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

/**
 * What ships on iOS, for the iOS license list. Kotlin/Native resolves klibs through
 * `iosArm64CompileKlibraries`, which AboutLibraries doesn't read (it only collects
 * `*CompileClasspath`/`*RuntimeClasspath`), so this mirrors it under a name it does.
 */
val iosAppRuntimeClasspath = configurations.create("iosAppRuntimeClasspath") {
    isCanBeConsumed = false
    isCanBeResolved = true
    val klibs = configurations.getByName("iosArm64CompileKlibraries")
    setExtendsFrom(klibs.extendsFrom)
    attributes {
        klibs.attributes.keySet().forEach { key ->
            @Suppress("UNCHECKED_CAST")
            attribute(key as Attribute<Any>, klibs.attributes.getAttribute(key)!!)
        }
    }
}

aboutLibraries {
    // Only the plugin's own data; no network calls during a build.
    offlineMode = true
    collect {
        fetchRemoteLicense = false
        fetchRemoteFunding = false
        filterVariants.addAll("iosApp")
        // Swift packages, which Gradle can't see. Keep in step with the Xcode project's Package.resolved.
        configPath = file("aboutlibraries")
    }
    export {
        outputFile = rootProject.file("iosApp/iosApp/Resources/Licenses/aboutlibraries.json")
        excludeFields.addAll("funding")
        prettyPrint = true
    }
}

// Regenerate the iOS license list from the current dependencies on every Xcode build; its
// "Compile Kotlin Framework" phase runs before Xcode copies the app's resources.
tasks.matching { it.name == "embedSwiftExportForXcode" }.configureEach {
    dependsOn("exportLibraryDefinitions")
}

// Dates and times follow the region, so tests that check their text need a fixed one.
tasks.withType<Test>().configureEach {
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
    // Say which check failed in the build output, not only in the HTML report.
    testLogging { exceptionFormat = TestExceptionFormat.FULL }
}
