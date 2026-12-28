import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.sharedUI)
    implementation(libs.ui)
    implementation(libs.foundation)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.splashify)
}

compose.desktop {
    application {
        mainClass = "dev.juanrincon.opensimmer.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "OpenSimmer"
            packageVersion = "1.0.0"
            description = "A client for Mealie recipe servers"
            vendor = "Juan Rincon"

            // The bundled Java runtime only has the modules listed here, on top of Compose's own.
            // `run` uses the full JDK, so a missing one only shows in a packaged app.
            modules(
                "java.net.http", // Ktor's Java engine
                "jdk.unsupported", // DataStore (sun.misc.Unsafe)
                "jdk.security.auth", // FileKit's file dialogs on Linux (D-Bus)
                "jdk.net", // Same, for the D-Bus connection
            )

            macOS {
                bundleID = "dev.juanrincon.opensimmer"
                appCategory = "public.app-category.food-and-drink"
                iconFile = file("icons/opensimmer.icns")
            }
            windows {
                iconFile = file("icons/opensimmer.ico")
                menu = true
                shortcut = true
                perUserInstall = true
                // Lets a new version replace the installed one. Never change it.
                upgradeUuid = "8c556c91-97c5-40b5-a615-31698cebff6a"
            }
            linux {
                packageName = "opensimmer"
                iconFile = file("src/main/resources/opensimmer_icon.png")
                shortcut = true
                menuGroup = "Utility"
            }
        }
    }
}
