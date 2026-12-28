<!-- GitHub drops style attributes, so align is the only way to center here, and the images are
     drawn smaller than their files on purpose, to stay sharp on high-density screens. -->
<!--suppress HtmlDeprecatedAttribute, CheckImageSize -->
<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/media/logo/opensimmer_logo_text_white.png">
    <source media="(prefers-color-scheme: light)" srcset="docs/media/logo/opensimmer_logo_text_black.png">
    <img src="docs/media/logo/opensimmer_logo_text_black.png" alt="OpenSimmer Logo" width="370">
  </picture>
</p>

<!--suppress HtmlDeprecatedAttribute, CheckImageSize -->
<p align="center">
  <b>Your self-hosted recipe nook.</b><br/>
  A free and open source client for <a href="https://mealie.io/">Mealie</a> on Android, iOS and desktop.
</p>

<!--suppress HtmlDeprecatedAttribute, CheckImageSize -->
<p align="center">
  <a href="http://www.apache.org/licenses/LICENSE-2.0"><img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="License"></a>
  <a href="https://www.jetbrains.com/kotlin-multiplatform/"><img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?logo=kotlin" alt="Kotlin Multiplatform"></a>
  <a href="https://www.jetbrains.com/compose-multiplatform/"><img src="https://img.shields.io/badge/Compose-Multiplatform-4285F4?logo=jetpackcompose" alt="Compose Multiplatform"></a>
  <a href="https://developer.apple.com/xcode/swiftui/"><img src="https://img.shields.io/badge/SwiftUI-iOS-F05138?logo=swift&logoColor=white" alt="SwiftUI"></a>
</p>

<!--suppress HtmlDeprecatedAttribute, CheckImageSize -->
<p align="center">
  <img src="docs/media/screenshots/welcome.png" width="160" alt="Welcome screen">
  <img src="docs/media/screenshots/recipes.png" width="160" alt="Recipes">
  <img src="docs/media/screenshots/meal_plan.png" width="160" alt="Meal plan">
  <img src="docs/media/screenshots/shopping_list.png" width="160" alt="Shopping list">
  <img src="docs/media/screenshots/profile.png" width="160" alt="Profile and settings">
</p>

OpenSimmer brings your [Mealie](https://mealie.io/) server to your phone and desktop. Browse and cook
your recipes, plan the week's meals and shop from a list that sorts itself by aisle. Android and
desktop share one Compose UI, and the iOS app uses native SwiftUI on top of the same Kotlin
business logic.

## Features

- **Sign in your way:** username and password, API token, or your server's OIDC single sign-on.
- **Recipes:** search your collection, favorite and rate recipes, read and post comments, and
  check the recipe timeline.
- **Cook mode:** a distraction-free, step-by-step view that keeps the screen awake while you cook.
- **Meal plan:** plan breakfast, lunch and dinner by week, adjust servings, and send a day's meals
  straight to a shopping list.
- **Shopping lists:** group items by aisle or by recipe, scale linked recipes, and add items in
  plain language ("2 lb chicken thighs") with Mealie's ingredient parser.
- **Profile and household:** edit your profile and photo, invite people to your household, and see
  your recipe, category, tag and tool counts at a glance.
- **Make it yours:** light, dark or system theme, accent colors, your preferred start screen and
  how amounts are written. These settings stay on your device.
- **Adaptive layouts:** phone, tablet and desktop layouts from the same screens.

## Platforms

| Platform                        | UI                    | Status       |
|---------------------------------|-----------------------|--------------|
| Android (7.0+)                  | Compose Multiplatform | ✅ Supported |
| iOS (26.1+)                     | SwiftUI               | ✅ Supported |
| Desktop (Windows, macOS, Linux) | Compose Multiplatform | ✅ Supported |

OpenSimmer needs a running [Mealie](https://docs.mealie.io/) server that you can reach from your
device.

### Single sign-on

If your Mealie server uses OIDC, add these callback URLs to its client in your identity provider,
next to the one Mealie's website uses:

| App          | Callback URL                |
|--------------|-----------------------------|
| Android, iOS | `opensimmer://oauth/callback` |
| Desktop      | `http://127.0.0.1/callback` |

The desktop app listens on a different port for each sign-in, so the provider has to accept any port
on `127.0.0.1`. Some do when the URL has no port, as above. Others need a wildcard, such as
`http://127.0.0.1:*/callback`.

## Building from source

You'll need a recent JDK (17 or newer), Android Studio or IntelliJ IDEA with the Kotlin
Multiplatform plugin, and Xcode 26 on a Mac for iOS.

```bash
# Android: install a debug build on a connected device or emulator
./gradlew :androidApp:installDebug

# Desktop: run the app
./gradlew :desktopApp:run

# Desktop: build an installer for your OS (.dmg, .msi or .deb)
./gradlew :desktopApp:packageDistributionForCurrentOS

# Shared logic tests
./gradlew :sharedLogic:jvmTest
```

Each desktop installer has to be built on its own operating system. The `.dmg` isn't signed by
default, so macOS blocks it on other people's Macs. To sign and notarize it you need an
[Apple Developer Program](https://developer.apple.com/programs/) membership and a "Developer ID
Application" certificate in your keychain. Add these to `~/.gradle/gradle.properties`, never to the
repository:

```properties
compose.desktop.mac.sign=true
compose.desktop.mac.signing.identity=Your Name
compose.desktop.mac.notarization.appleID=you@example.com
compose.desktop.mac.notarization.password=an-app-specific-password
compose.desktop.mac.notarization.teamID=YOURTEAMID
```

Then run `./gradlew :desktopApp:packageDmg :desktopApp:notarizeDmg`.

### Signing Android releases

Release builds are unsigned unless you provide a key. Create one once, outside the repository:

```bash
keytool -genkeypair -keystore ~/.keystores/opensimmer-release.p12 -storetype PKCS12 \
  -alias opensimmer -keyalg RSA -keysize 4096 -validity 10000
```

Then add it to `~/.gradle/gradle.properties`, never to the repository. The path has to be absolute:

```properties
openSimmerKeystoreFile=/Users/you/.keystores/opensimmer-release.p12
openSimmerKeystorePassword=your-keystore-password
openSimmerKeyAlias=opensimmer
```

On CI, set the same values as `ORG_GRADLE_PROJECT_openSimmerKeystoreFile` and so on.

```bash
# Signed APK, in androidApp/build/outputs/apk/release
./gradlew :androidApp:assembleRelease

# Signed app bundle for Google Play, in androidApp/build/outputs/bundle/release
./gradlew :androidApp:bundleRelease
```

Back up the keystore and its password. Android only installs an update signed with the same key as
the installed app.

### iOS

For iOS, open `iosApp/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme. Xcode builds the
`Shared` Swift module from the Kotlin code for you.

### Releasing on iOS

TestFlight and the App Store need a paid
[Apple Developer Program](https://developer.apple.com/programs/) membership. Xcode's automatic
signing creates the distribution certificate and profiles, so there's no key to set up:

1. In Xcode, pick your team under **Signing & Capabilities** for both the `iosApp` and
   `ShareExtension` targets.
2. Raise `CURRENT_PROJECT_VERSION` in `iosApp/Configuration/Config.xcconfig`. Every upload of the
   same `MARKETING_VERSION` needs a new number.
3. Choose **Any iOS Device** as the destination, then **Product > Archive**.
4. In the Organizer, choose **Distribute App > App Store Connect**.

The app allows `http://` servers (`NSAllowsArbitraryLoads`), and App Review asks why. Explain it in
the review notes: people connect to a Mealie server they run themselves, at an address the app can't
know in advance, and some of those servers don't support HTTPS.

To check that a release build still compiles, without an account:

```bash
xcodebuild archive -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Release \
  -destination 'generic/platform=iOS' -archivePath build/OpenSimmer.xcarchive CODE_SIGNING_ALLOWED=NO
```

## Project structure

| Module            | What's inside                                                                                                                    |
|-------------------|----------------------------------------------------------------------------------------------------------------------------------|
| `sharedLogic`     | Kotlin Multiplatform data and domain layers, Mealie API client, Room database and Orbit MVI ViewModels, shared by every platform |
| `sharedUI`        | Compose Multiplatform screens for Android and desktop                                                                            |
| `androidApp`      | Android entry point                                                                                                              |
| `desktopApp`      | Desktop entry point and installers                                                                                               |
| `iosApp`          | Native SwiftUI app that drives the `sharedLogic` ViewModels                                                                      |
| `baselineprofile` | Android baseline profile generator for faster startup                                                                            |

## Tech stack

### Shared logic (all platforms)

- [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) for one codebase of
  business logic
- [Orbit MVI](https://github.com/orbit-mvi/orbit-mvi) on
  [AndroidX Lifecycle ViewModels](https://developer.android.com/jetpack/androidx/releases/lifecycle)
- [Koin](https://github.com/InsertKoinIO/koin) for dependency injection
- [Ktor](https://github.com/ktorio/ktor) and
  [Kotlin Serialization](https://github.com/Kotlin/kotlinx.serialization) for networking
- [Room](https://developer.android.com/kotlin/multiplatform/room) (KMP) for the local database and
  [Paging](https://developer.android.com/topic/libraries/architecture/paging/v3-overview) for long lists
- [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) for preferences
- [Coroutines](https://github.com/Kotlin/kotlinx.coroutines) and
  [Kotlinx DateTime](https://github.com/Kotlin/kotlinx-datetime)
- [Arrow](https://arrow-kt.io/) for typed error handling (`Either`, `raise`) and parallel work
  (`parZip`)
- [Swift export](https://kotlinlang.org/docs/native-swift-export.html) (Beta) to call the shared
  Kotlin code from Swift, with native enums, `async` functions and typed flows

### Android and desktop UI

- [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) with
  [Material 3](https://m3.material.io/) and
  [Material 3 Adaptive](https://developer.android.com/develop/ui/compose/layouts/adaptive)
- [Navigation 3](https://developer.android.com/guide/navigation/navigation-3) for navigation
- [Coil](https://github.com/coil-kt/coil) for images
- [Multiplatform Markdown Renderer](https://github.com/mikepenz/multiplatform-markdown-renderer) for recipe text
- [FileKit](https://github.com/vinceglb/FileKit) for picking photos
- [QRCode-Kotlin](https://github.com/g0dkar/qrcode-kotlin) for invite QR codes
- [Splashify](https://github.com/sudarshanmhasrup/splashify) for the desktop splash screen
- [Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/overview)
  for faster Android startup

### iOS UI

- [SwiftUI](https://developer.apple.com/xcode/swiftui/) native screens for every feature
- [Kingfisher](https://github.com/onevcat/Kingfisher) for images

### Testing

- [kotlin.test](https://kotlinlang.org/api/core/kotlin-test/),
  [AssertK](https://github.com/willowtreeapps/assertk),
  [Turbine](https://github.com/cashapp/turbine), Orbit Test and Ktor MockEngine

## License

OpenSimmer is licensed under the Apache License, Version 2.0. See the [LICENSE](LICENSE) file for
details.

OpenSimmer is an independent project and isn't affiliated with Mealie.
