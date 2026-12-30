package dev.juanrincon.opensimmer

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.juanrincon.opensimmer.di.initKoin
import dev.juanrincon.opensimmer.di.openSimmerKoin
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookTimerAlerts
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.InProcessCookTimerAlerts
import dev.juanrincon.opensimmer.search.presentation.SearchShortcut
import dev.juanrincon.opensimmer.search.presentation.isSearchShortcut
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import dev.juanrincon.opensimmer.splash.presentation.SplashScreen
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import io.github.sudarshanmhasrup.splashify.SplashifyApp
import io.github.sudarshanmhasrup.splashify.ui.config.SplashScreenSize
import io.github.sudarshanmhasrup.splashify.ui.splashscreen.SimpleSplashScreen
import org.koin.dsl.module
import java.util.prefs.Preferences
import javax.imageio.ImageIO

fun main() {
    // Offline copies sync and cook timers ring in-process on desktop, for as long as the app runs.
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    initKoin {
        modules(
            module {
                single<CookTimerAlerts> { InProcessCookTimerAlerts(appScope, DesktopTimerRinger(appScope)) }
            }
        )
    }
    openSimmerKoin.koin.get<OfflineRecipes>().start(appScope)
    openSimmerKoin.koin.get<RecipeImporter>().start(appScope)
    application {
        val prefs = remember { Preferences.userRoot().node("dev.juanrincon.opensimmer.window") }
        val initialSize = remember {
            val w = prefs.getFloat("widthDp", 1200f)
            val h = prefs.getFloat("heightDp", 800f)
            DpSize(w.dp, h.dp)
        }

        val initialPlacement = remember {
            // Restore placement if it was maximized last time
            val p = prefs.get("placement", WindowPlacement.Floating.name)
            WindowPlacement.valueOf(p)
        }
        val windowState = rememberWindowState(size = initialSize, placement = initialPlacement)
        // Persist when the window leaves composition (app close)
        DisposableEffect(Unit) {
            onDispose {
                // Only persist size when not maximized, otherwise keep last floating size
                if (windowState.placement == WindowPlacement.Floating) {
                    prefs.putFloat("widthDp", windowState.size.width.value)
                    prefs.putFloat("heightDp", windowState.size.height.value)
                }
                prefs.put("placement", windowState.placement.name)
            }
        }
        // The taskbar and title bar icon on Windows and Linux. macOS uses the app bundle's.
        val appIcon = remember {
            ImageIO.read(Thread.currentThread().contextClassLoader.getResource("opensimmer_icon.png")).toPainter()
        }
        SplashifyApp(
            splashScreen = {
                SimpleSplashScreen(
                    size = SplashScreenSize(width = 600.dp, height = 380.dp)
                ) { _ ->
                    OpenSimmerTheme {
                        SplashScreen()
                    }
                }
            }
        ) {
            Window(
                onCloseRequest = ::exitApplication,
                state = windowState,
                title = "OpenSimmer",
                icon = appIcon,
                // Search opens from anywhere, whatever has the focus.
                onPreviewKeyEvent = { event ->
                    if (event.isSearchShortcut()) SearchShortcut.press()
                    event.isSearchShortcut()
                },
            ) {
                App()
            }
        }
    }
}