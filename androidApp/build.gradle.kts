plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.baselineprofile)
//    alias(libs.plugins.stability.analyzer)
}

android {
    namespace = "dev.juanrincon.opensimmer"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "dev.juanrincon.opensimmer"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // The release key lives outside the repository (see "Signing Android releases" in README.md).
    // Without it, release builds still work but come out unsigned.
    val keystoreFile = providers.gradleProperty("openSimmerKeystoreFile").orNull
    if (keystoreFile != null) {
        signingConfigs.create("release") {
            storeFile = file(keystoreFile)
            storePassword = providers.gradleProperty("openSimmerKeystorePassword").get()
            keyAlias = providers.gradleProperty("openSimmerKeyAlias").get()
            // A PKCS12 keystore uses one password for the store and its keys.
            keyPassword = storePassword
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// The variants the baselineprofile plugin builds to record a profile install as their own app, so
// they sit beside the debug build instead of replacing it (and wiping its data/login).
androidComponents {
    onVariants { variant ->
        if (variant.buildType in setOf("benchmarkRelease", "nonMinifiedRelease")) {
            variant.applicationId.set("dev.juanrincon.opensimmer.benchmark")
        }
    }
}

dependencies {
    implementation(projects.sharedUI)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.work.runtime)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.androidx.profileinstaller)
    "baselineProfile"(projects.baselineprofile)
}