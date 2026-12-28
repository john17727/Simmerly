package dev.juanrincon.opensimmer.recipes.presentation.imports

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONTokener

internal actual val PAGE_BROWSER_SUPPORTED: Boolean = true

/**
 * The page gets no way into the app: there's no JavaScript bridge, no file or content access, and
 * only web addresses open. Its HTML is read when the person asks for it.
 */
@SuppressLint("SetJavaScriptEnabled") // Most recipe sites need it to show anything.
@Composable
internal actual fun PageBrowser(state: PageBrowserState, modifier: Modifier) {
    // The page's process can be killed on its own, and its view can't be used after that.
    var generation by remember { mutableIntStateOf(0) }
    key(generation) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        setGeolocationEnabled(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    }
                    webViewClient = PageClient(state, onGone = { generation++ })
                    state.onReload = { reload() }
                    state.onGoBack = { goBack() }
                    state.onCapture = { onResult ->
                        // The answer comes back as a JSON string.
                        evaluateJavascript("document.documentElement.outerHTML") { json ->
                            val html = runCatching { JSONTokener(json).nextValue() as? String }.getOrNull()
                            onResult(html?.takeIf { it.isNotBlank() })
                        }
                    }
                    loadUrl(state.url.toSecure())
                }
            },
            onRelease = { view ->
                view.stopLoading()
                view.destroy()
            },
            modifier = modifier,
        )
    }
}

/** Nearly every site answers on https too, so a plain http link is opened securely. */
private fun String.toSecure() = if (startsWith("http://", ignoreCase = true)) "https://" + substring(7) else this

private class PageClient(private val state: PageBrowserState, private val onGone: () -> Unit) : WebViewClient() {

    /** Links into other apps (intent:, market:, …) stay closed. */
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
        request.url.scheme?.lowercase() !in setOf("http", "https")

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        state.isLoading = true
        follow(view, url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        state.isLoading = false
        follow(view, url)
    }

    /** Also covers pages that change their address without loading. */
    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) = follow(view, url)

    private fun follow(view: WebView, url: String) {
        if (url.startsWith("http")) state.url = url
        state.canGoBack = view.canGoBack()
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        onGone()
        return true
    }
}
