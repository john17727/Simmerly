package dev.juanrincon.opensimmer.core.presentation

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Composable
actual fun rememberPlatformDetails(): PlatformDetails {
    val context = LocalContext.current
    return remember(context) {
        val build = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        }.getOrNull()
        PlatformDetails(
            os = "Android ${Build.VERSION.RELEASE}",
            device = Build.MODEL.orEmpty(),
            appBuild = build?.toString(),
            language = Locale.getDefault().getDisplayName(Locale.ENGLISH),
            desktop = false,
        )
    }
}
