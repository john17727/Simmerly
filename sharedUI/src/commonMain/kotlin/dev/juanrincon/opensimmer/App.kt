package dev.juanrincon.opensimmer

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
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.data.ImageCaches
import dev.juanrincon.opensimmer.core.presentation.LocalKeepScreenOnEnabled
import dev.juanrincon.opensimmer.core.presentation.LocalNetworkGate
import dev.juanrincon.opensimmer.core.presentation.images.OfflineImageMapper
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.initialload.presentation.InitialLoadRoute
import dev.juanrincon.opensimmer.initialload.presentation.InitialLoadScreen
import dev.juanrincon.opensimmer.navigation.app.AppContent
import dev.juanrincon.opensimmer.navigation.auth.AuthDestinations
import dev.juanrincon.opensimmer.navigation.auth.AuthNavigationViewModel
import dev.juanrincon.opensimmer.navigation.auth.AuthRoute
import dev.juanrincon.opensimmer.navigation.auth.toDestination
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import dev.juanrincon.opensimmer.splash.presentation.SplashScreen
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.welcome.presentation.WelcomeRoute
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App() = OpenSimmerRoot { OpenSimmerApp(modifier = Modifier.fillMaxSize()) }

/** The person's theme and the app's image loader, which every window of the app needs. */
@Composable
fun OpenSimmerRoot(
    settingsRepository: SettingsRepository = koinInject(),
    offlinePhotos: OfflinePhotoStore = koinInject(),
    imageCaches: ImageCaches = koinInject(),
    content: @Composable () -> Unit,
) {
    // Recipe photos saved for offline use are served from disk; everything else as before.
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(OfflineImageMapper(offlinePhotos)) }
            .build()
            .also { loader ->
                // Sign-out empties these with the rest of the account's data.
                imageCaches.register {
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
            }
    }
    LaunchedEffect(offlinePhotos) { offlinePhotos.load() }
    val settings by settingsRepository.observe().collectAsState(initial = DeviceSettings())
    OpenSimmerTheme(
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
        CompositionLocalProvider(LocalKeepScreenOnEnabled provides settings.keepScreenOn, content = content)
    }
}

@Composable
fun OpenSimmerApp(
    modifier: Modifier = Modifier,
    viewModel: AuthNavigationViewModel = koinViewModel(),
    session: SessionDataStore = koinInject(),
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
                    subclass(AuthDestinations.SwitchSignIn::class, AuthDestinations.SwitchSignIn.serializer())
                }
            }
        },
        AuthDestinations.Splash
    )
    val authenticationState by viewModel.isAuthenticated.collectAsState()
    val switchTarget by viewModel.switchTarget.collectAsState()

    LaunchedEffect(authenticationState) {
        val target = authenticationState.toDestination()
        val current = backStack.lastOrNull()
        // This also runs when the composition is recreated (config change, process death) with the
        // back stack restored. InitialLoad hands over to App once the load finishes, and
        // InitialLoadViewModel won't signal again after surviving a recreation, so resetting an
        // already-restored App stack back to InitialLoad would leave it stuck there.
        val signedInApp = current is AuthDestinations.App || current is AuthDestinations.SwitchSignIn
        val alreadyThere = current == target ||
                (authenticationState == AuthRoute.InitialLoad && signedInApp)
        if (alreadyThere) return@LaunchedEffect
        backStack.clear()
        backStack.add(target)
    }
    // Switch server: the new server's sign-in opens over the app, which stays signed in to the old
    // one until that sign-in succeeds. Closing it (or a sign-out meanwhile) just drops it again.
    LaunchedEffect(switchTarget, authenticationState) {
        val open = backStack.lastOrNull() == AuthDestinations.SwitchSignIn
        val wanted = switchTarget != null && authenticationState == AuthRoute.InitialLoad
        when {
            wanted && !open -> backStack.add(AuthDestinations.SwitchSignIn)
            !wanted && open -> backStack.removeLastOrNull()
        }
    }
    // A finished switch keeps the session signed in, so the route above doesn't change: start
    // over from InitialLoad here, with the new server's data.
    LaunchedEffect(viewModel) {
        viewModel.sessionReplaced.collect {
            backStack.clear()
            backStack.add(AuthDestinations.InitialLoad)
        }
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
                        WelcomeRoute()
                    }
                }

                is AuthDestinations.Splash -> {
                    NavEntry(key) {
                        SplashScreen()
                    }
                }

                is AuthDestinations.InitialLoad -> {
                    NavEntry(key) {
                        LocalNetworkGate(address = session::getServerAddress, waiting = { InitialLoadScreen() }) {
                            InitialLoadRoute(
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
                }

                is AuthDestinations.SwitchSignIn -> {
                    NavEntry(key) {
                        WelcomeRoute()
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
