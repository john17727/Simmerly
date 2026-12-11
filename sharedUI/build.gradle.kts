import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "dev.juanrincon.simmerly.ui"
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

            // Compose Rich Text
            implementation(libs.compose.rich.text)

            // Navigation
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.navigation3.material3.adaptive)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)

            // Photo picker / camera for timeline entries
            implementation(libs.filekit.dialogs.compose)

            // Orbit Compose
            implementation(libs.orbit.compose)
        }

        // Navigation logic (Navigator, deep links) is plain Kotlin over back-stack lists, so it's
        // tested on the JVM without a UI.
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.assertk)
        }

        all {
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }
    }
}

compose.resources {
    packageOfResClass = "simmerly.shared.generated.resources"
}

dependencies {
    androidRuntimeClasspath(libs.ui.tooling)
}

composeCompiler {
    // sharedLogic has no Compose compiler, so its models (e.g. RecipeSummary with its List<Tag>)
    // are inferred as unstable and recompose every card that holds them. They are immutable.
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_stability.conf"))
}
