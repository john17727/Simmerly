package dev.juanrincon.opensimmer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.core.presentation.navigation.ExternalNavRequests
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportArgs
import dev.juanrincon.opensimmer.recipes.presentation.imports.ShareImportSheet

/**
 * OpenSimmer in the system's share sheet. Any app can start this, so what it's sent is only shown:
 * importing takes a tap.
 */
class ShareImportActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val args = ShareImportArgs(
            // Some apps send styled text, which getStringExtra would drop.
            text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            title = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
        )
        setContent {
            OpenSimmerRoot {
                ShareImportSheet(args, onClose = ::finish, onOpenApp = ::openApp)
            }
        }
    }

    private fun openApp(request: AppNavRequest?) {
        request?.let(ExternalNavRequests::send)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
