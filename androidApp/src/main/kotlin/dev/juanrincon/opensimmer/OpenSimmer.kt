package dev.juanrincon.opensimmer

import android.app.Application
import dev.juanrincon.opensimmer.cooktimers.AndroidCookTimerAlerts
import dev.juanrincon.opensimmer.cooktimers.androidCookTimersModule
//import com.skydoves.compose.stability.runtime.ComposeStabilityAnalyzer
import dev.juanrincon.opensimmer.di.initKoin
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.reminders.ReminderNotifier
import dev.juanrincon.opensimmer.reminders.androidRemindersModule
import dev.juanrincon.opensimmer.reminders.domain.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext

class OpenSimmer: Application() {
    /** Lives as long as the process: keeps reminder alarms and offline syncs in step with settings, and imports going. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@OpenSimmer)
            modules(androidRemindersModule, androidCookTimersModule)
        }
        get<ReminderNotifier>().createChannel()
        get<AndroidCookTimerAlerts>().start()
        get<Reminders>().start(appScope)
        get<OfflineRecipes>().start(appScope)
        get<RecipeImporter>().start(appScope)
//        ComposeStabilityAnalyzer.setEnabled(true)
    }
}