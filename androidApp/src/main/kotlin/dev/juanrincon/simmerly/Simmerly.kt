package dev.juanrincon.simmerly

import android.app.Application
//import com.skydoves.compose.stability.runtime.ComposeStabilityAnalyzer
import dev.juanrincon.simmerly.di.initKoin
import dev.juanrincon.simmerly.offline.domain.OfflineRecipes
import dev.juanrincon.simmerly.recipes.imports.domain.RecipeImporter
import dev.juanrincon.simmerly.reminders.ReminderNotifier
import dev.juanrincon.simmerly.reminders.androidRemindersModule
import dev.juanrincon.simmerly.reminders.domain.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext

class Simmerly: Application() {
    /** Lives as long as the process: keeps reminder alarms and offline syncs in step with settings, and imports going. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@Simmerly)
            modules(androidRemindersModule)
        }
        get<ReminderNotifier>().createChannel()
        get<Reminders>().start(appScope)
        get<OfflineRecipes>().start(appScope)
        get<RecipeImporter>().start(appScope)
//        ComposeStabilityAnalyzer.setEnabled(true)
    }
}