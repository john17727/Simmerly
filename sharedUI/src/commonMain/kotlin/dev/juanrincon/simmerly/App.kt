package dev.juanrincon.simmerly

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import dev.juanrincon.simmerly.core.presentation.LocalKeepScreenOnEnabled
import dev.juanrincon.simmerly.core.presentation.images.OfflineImageMapper
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.initialload.presentation.InitialLoadScreen
import dev.juanrincon.simmerly.navigation.app.AppContent
import dev.juanrincon.simmerly.navigation.auth.AuthDestinations
import dev.juanrincon.simmerly.navigation.auth.AuthNavigationViewModel
import dev.juanrincon.simmerly.navigation.auth.AuthRoute
import dev.juanrincon.simmerly.navigation.auth.toDestination
import dev.juanrincon.simmerly.settings.domain.DeviceSettings
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import dev.juanrincon.simmerly.settings.domain.ThemeMode
import dev.juanrincon.simmerly.splash.presentation.SplashScreen
import dev.juanrincon.simmerly.theme.SimmerlyTheme
import dev.juanrincon.simmerly.welcome.presentation.WelcomeContent
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App(
    settingsRepository: SettingsRepository = koinInject(),
    offlinePhotos: OfflinePhotoStore = koinInject(),
) {
    // Recipe photos saved for offline use are served from disk; everything else as before.
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(OfflineImageMapper(offlinePhotos)) }
            .build()
    }
    LaunchedEffect(offlinePhotos) { offlinePhotos.load() }
    val settings by settingsRepository.observe().collectAsState(initial = DeviceSettings())
    SimmerlyTheme(
        darkTheme = when (settings.themeMode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        },
        dynamicColor = settings.dynamicColor,
        accent = settings.accent,
        pureBlack = settings.pureBlack,
        recipeTextScale = settings.recipeTextSize.scale,
        amountFormat = settings.amountFormat,
        haptics = settings.haptics,
    ) {
        CompositionLocalProvider(LocalKeepScreenOnEnabled provides settings.keepScreenOn) {
            SimmerlyApp(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun SimmerlyApp(
    viewModel: AuthNavigationViewModel = koinViewModel(),
    modifier: Modifier = Modifier
) {
    val backStack = rememberNavBackStack(
        configuration = SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(AuthDestinations.Login::class, AuthDestinations.Login.serializer())
                    subclass(AuthDestinations.Splash::class, AuthDestinations.Splash.serializer())
                    subclass(AuthDestinations.App::class, AuthDestinations.App.serializer())
                    subclass(
                        AuthDestinations.InitialLoad::class,
                        AuthDestinations.InitialLoad.serializer()
                    )
                }
            }
        },
        AuthDestinations.Splash
    )
    val authenticationState by viewModel.isAuthenticated.collectAsState()

    LaunchedEffect(authenticationState) {
        val target = authenticationState.toDestination()
        val current = backStack.lastOrNull()
        // This also runs when the composition is recreated (config change, process death) with the
        // back stack restored. InitialLoad hands over to App once the load finishes, and
        // InitialLoadViewModel won't signal again after surviving a recreation, so resetting an
        // already-restored App stack back to InitialLoad would leave it stuck there.
        val alreadyThere = current == target ||
                (authenticationState == AuthRoute.InitialLoad && current is AuthDestinations.App)
        if (alreadyThere) return@LaunchedEffect
        backStack.clear()
        backStack.add(target)
    }
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        // ViewModels belong to their destination, not to the window: each sign-in needs a new
        // InitialLoadViewModel (it signals completion only once), and nothing from the previous
        // session should survive signing out.
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key ->
            when (key) {
                is AuthDestinations.Login -> {
                    NavEntry(key) {
                        WelcomeContent()
                    }
                }

                is AuthDestinations.Splash -> {
                    NavEntry(key) {
                        SplashScreen()
                    }
                }

                is AuthDestinations.InitialLoad -> {
                    NavEntry(key) {
                        InitialLoadScreen(
                            onLoadComplete = {
                                // The load reports done even when its requests fail, and those
                                // failures can be what ended the session. By then the stack has
                                // moved to Login (the screen is still composed while it animates
                                // out), and going to App anyway would strand a signed-out user
                                // there: the auth state wouldn't change again to correct it.
                                val stillSignedIn = viewModel.isAuthenticated.value == AuthRoute.InitialLoad
                                if (stillSignedIn && backStack.lastOrNull() == AuthDestinations.InitialLoad) {
                                    backStack.clear()
                                    backStack.add(AuthDestinations.App)
                                }
                            }
                        )
                    }
                }

                is AuthDestinations.App -> {
                    NavEntry(key) {
                        AppContent()
                    }
                }

                else -> error("Unknown key: $key")
            }
        }
    )
}
