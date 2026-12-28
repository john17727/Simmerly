package dev.juanrincon.opensimmer.core.presentation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import dev.juanrincon.opensimmer.auth.domain.normalizeServerAddress
import dev.juanrincon.opensimmer.recipes.share.domain.looksLikeHomeNetwork
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

/** Android 17, the first to block the local network for apps that target it. */
private const val LOCAL_NETWORK_SDK = 37

@Composable
actual fun rememberLocalNetworkAccess(): LocalNetworkAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val access = remember(context, activity) { AndroidLocalNetworkAccess(context, activity) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), access::onAnswer)
    access.prompt = { launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }
    return access
}

private class AndroidLocalNetworkAccess(
    private val context: Context,
    private val activity: Activity?,
) : LocalNetworkAccess {

    var prompt: () -> Unit = {}
    private var answer: CompletableDeferred<Boolean>? = null

    override suspend fun isBlockedFor(address: String): Boolean {
        if (isAllowed()) return false
        val host = normalizeServerAddress(address).toUri().host ?: return false
        // A public name often leads to a private address at home, so the address decides. A name that
        // can't be looked up may be blocked itself, as .local names are.
        val addresses = withContext(Dispatchers.IO) {
            runCatching { InetAddress.getAllByName(host).toList() }.getOrNull()
        } ?: return looksLikeHomeNetwork(host)
        return addresses.any { !it.isLoopbackAddress && looksLikeHomeNetwork(it.hostAddress.orEmpty()) }
    }

    override suspend fun request(): Boolean {
        if (isAllowed()) return true
        val pending = answer ?: CompletableDeferred<Boolean>().also {
            answer = it
            prompt()
        }
        return pending.await()
    }

    fun onAnswer(allowed: Boolean) {
        answer?.complete(allowed)
        answer = null
    }

    override suspend fun requestOrOpenSettings() {
        // Android only wants a reason given between the first and second refusal. Without that on
        // either side of a no, there was no prompt to answer.
        val wasAskable = canExplain()
        if (request() || wasAskable || canExplain()) return
        val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
        context.startActivity(page)
    }

    private fun canExplain(): Boolean =
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_LOCAL_NETWORK) == true

    private fun isAllowed(): Boolean = Build.VERSION.SDK_INT < LOCAL_NETWORK_SDK ||
        context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
}
