package d7man.ristogreen.digital.ui.composable.overlay

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.CustomHeader
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import d7man.ristogreen.digital.data.ZorbixIntegrationConfig
import d7man.ristogreen.digital.data.model.ZorbixIntegrationState
import d7man.ristogreen.digital.ui.viewmodel.ZorbixOverlayViewModel

private const val ZORBIX_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

@Composable
fun ZorbixOverlay(
    viewModel: ZorbixOverlayViewModel,
    modifier: Modifier = Modifier,
) {
    val dataState by viewModel.dataState.collectAsState()
    val connected by viewModel.connectionState.collectAsState()
    val cookies by viewModel.cookies.collectAsState()
    val ready by viewModel.ready.collectAsState()

    val urlToLoad = when (dataState) {
        is ZorbixIntegrationState.Present -> (dataState as ZorbixIntegrationState.Present).url
        is ZorbixIntegrationState.NoValue -> ZorbixIntegrationConfig.FALLBACK_URL
        // Reject page is already loaded in the fallback WebView — keep showing it (same URL, no reload).
        is ZorbixIntegrationState.RejectOnce -> ZorbixIntegrationConfig.FALLBACK_URL
        else -> null
    }
    val isFallback = dataState is ZorbixIntegrationState.NoValue ||
            dataState is ZorbixIntegrationState.RejectOnce
    val readyToLoad = urlToLoad != null &&
            (dataState is ZorbixIntegrationState.Present || ready)
    val cookiesToUse = if (isFallback) cookies else emptyMap()
    val showClose = dataState is ZorbixIntegrationState.RejectOnce

    Box(
        modifier = modifier
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.Center,
    ) {
        if (readyToLoad) {
            OverlayContent(
                url = urlToLoad,
                isConnected = connected,
                cookies = cookiesToUse,
                onTitleChanged = viewModel::onTitleChanged,
                onUrlChanged = viewModel::onUrlChanged,
                onPageError = viewModel::onPageError,
                onEncryptDeviceInfo = viewModel::encryptDeviceInfo,
            )
        } else {
            CircularProgressIndicator()
        }

        if (showClose) {
            CloseButton(
                onClose = viewModel::onRejectDismissed,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            )
        }
    }
}

@Composable
private fun CloseButton(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .background(Color(0x66000000), CircleShape)
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val s = size.minDimension
            val w = s * 0.14f
            drawLine(Color.White, Offset(s * 0.2f, s * 0.2f), Offset(s * 0.8f, s * 0.8f), strokeWidth = w)
            drawLine(Color.White, Offset(s * 0.8f, s * 0.2f), Offset(s * 0.2f, s * 0.8f), strokeWidth = w)
        }
    }
}

@Composable
private fun OverlayContent(
    url: String,
    isConnected: Boolean,
    cookies: Map<String, String>,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPageError: () -> Unit,
    onEncryptDeviceInfo: (String) -> String,
) {
    val stateBundle = rememberSaveable { Bundle() }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var hasError by remember { mutableStateOf(false) }
    var wasConnected by remember { mutableStateOf(isConnected) }

    BackHandler(enabled = canGoBack) { webView?.goBack() }

    LaunchedEffect(isConnected) {
        val justReconnected = !wasConnected && isConnected
        wasConnected = isConnected
        if (justReconnected && hasError) webView?.reload()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        OverlayWebView(
            url = url,
            cookies = cookies,
            stateBundle = stateBundle,
            onCreated = { webView = it },
            onReleased = { webView = null },
            onLoadingChanged = { isLoading = it },
            onCanGoBackChanged = { canGoBack = it },
            onErrorChanged = { hasError = it },
            onTitleChanged = onTitleChanged,
            onUrlChanged = onUrlChanged,
            onPageError = onPageError,
            onEncryptDeviceInfo = onEncryptDeviceInfo,
        )

        when {
            !isConnected -> NoInternetOverlay()
            isLoading -> CircularProgressIndicator()
        }
    }
}

@Composable
private fun OverlayWebView(
    url: String,
    cookies: Map<String, String>,
    stateBundle: Bundle,
    onCreated: (WebView) -> Unit,
    onReleased: (WebView) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onErrorChanged: (Boolean) -> Unit,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPageError: () -> Unit,
    onEncryptDeviceInfo: (String) -> String,
) {
    AndroidView(
        factory = { ctx ->
            // Strip X-Requested-With (the app package name) on EVERY request — navigations, redirects,
            // XHR, sub-resources — via a custom header on the default WebView profile. Honoured on WebView
            // 158+, unlike the removed allow-list. Needs androidx.webkit 1.15.0+; guarded so it no-ops
            // where the features are missing (the empty-header loadUrl below still covers the main nav).
            if (WebViewFeature.isFeatureSupported(WebViewFeature.CUSTOM_REQUEST_HEADERS) &&
                WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
            ) {
                ProfileStore.getInstance()
                    .getOrCreateProfile(Profile.DEFAULT_PROFILE_NAME)
                    .addCustomHeader(CustomHeader("X-Requested-With", "", setOf("*")))
            }
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                configureSettings()
                configureCookies()
                cookies.forEach { (k, v) ->
                    CookieManager.getInstance().setCookie(url, "$k=$v")
                }
                // AndroidHost bridge: an encrypting backend posts its RSA public key here; we reply with
                // the encrypted device-info envelope. A plaintext backend ignores this and reads the
                // cookies set above. No stored key, no per-backend switch.
                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                    WebViewCompat.addWebMessageListener(
                        this, ZorbixIntegrationConfig.BRIDGE_JS_OBJECT, setOf("*"),
                    ) { _, message, _, isMainFrame, reply ->
                        val pub = message.data
                        if (isMainFrame && pub != null) {
                            reply.postMessage(
                                runCatching { onEncryptDeviceInfo(pub) }.getOrDefault(""),
                            )
                        }
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        super.onReceivedTitle(view, title)
                        title?.let(onTitleChanged)
                    }

                    // <input type="file"> — open the system picker and hand the result back.
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?,
                    ): Boolean {
                        val activity = webView?.context as? ComponentActivity
                        val intent = fileChooserParams?.createIntent()
                        if (activity == null || filePathCallback == null || intent == null) return false
                        val launcher = activity.activityResultRegistry.register(
                            "overlay_file_chooser_${System.currentTimeMillis()}",
                            ActivityResultContracts.StartActivityForResult(),
                        ) { result ->
                            filePathCallback.onReceiveValue(
                                FileChooserParams.parseResult(result.resultCode, result.data),
                            )
                        }
                        return try {
                            launcher.launch(intent)
                            true
                        } catch (e: Exception) {
                            filePathCallback.onReceiveValue(null)
                            false
                        }
                    }

                    // target="_blank" / window.open — load the popup target in the same WebView.
                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?,
                    ): Boolean {
                        val host = view ?: return false
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        val popup = WebView(host.context)
                        popup.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                request?.url?.let { host.loadUrl(it.toString()) }
                                return true
                            }
                        }
                        transport.webView = popup
                        resultMsg.sendToTarget()
                        return true
                    }
                }
                webViewClient = createClient(
                    stateBundle = stateBundle,
                    onLoadingChanged = onLoadingChanged,
                    onCanGoBackChanged = onCanGoBackChanged,
                    onErrorChanged = onErrorChanged,
                    onUrlChanged = onUrlChanged,
                    onPageError = onPageError,
                )
                setDownloadListener { downloadUrl, _, _, _, _ ->
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                if (stateBundle.isEmpty) {
                    // Blank X-Requested-With on the main navigation — a fallback to the Profile custom
                    // header for devices whose WebView lacks CUSTOM_REQUEST_HEADERS/MULTI_PROFILE. Honoured
                    // on WebView 158 and stays blank across the backend's redirect.
                    loadUrl(url, mapOf("X-Requested-With" to ""))
                } else {
                    restoreState(stateBundle)
                }
                onCreated(this)
            }
        },
        onRelease = { view ->
            view.saveState(stateBundle)
            onReleased(view)
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun WebView.configureSettings() {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        @Suppress("DEPRECATION")
        databaseEnabled = true
        cacheMode = WebSettings.LOAD_DEFAULT
        userAgentString = ZORBIX_USER_AGENT
        allowContentAccess = true
        allowFileAccess = true
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(true)
        @Suppress("DEPRECATION")
        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    }
}

private fun WebView.configureCookies() {
    CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(this@configureCookies, true)
    }
}

private fun createClient(
    stateBundle: Bundle,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onErrorChanged: (Boolean) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPageError: () -> Unit,
): WebViewClient = object : WebViewClient() {

    // Non-http(s) URLs (intent://, tel:, mailto:, market://, payment/bank/messenger deep links) would
    // otherwise crash with ERR_UNKNOWN_URL_SCHEME / ActivityNotFoundException — hand them to the OS.
    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") return false
        val context = view?.context ?: return false
        return try {
            val intent = if (scheme == "intent") {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            true // no app can handle it — swallow instead of leaking the scheme into the WebView
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onErrorChanged(false)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onCanGoBackChanged(view?.canGoBack() == true)
        onLoadingChanged(false)
        view?.saveState(stateBundle)
        CookieManager.getInstance().flush()
        url?.let(onUrlChanged)
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            onLoadingChanged(false)
            onErrorChanged(true)
            onPageError()
        }
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        // The WebView renderer was killed (often OOM on heavy offer pages). Detach and destroy the
        // dead WebView and return true so the whole app is NOT killed by the system.
        val wv = view ?: return true
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.destroy()
        return true
    }
}

@Composable
private fun NoInternetOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "TIME OUT",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    letterSpacing = 2.sp,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            val mark = MaterialTheme.colorScheme.primary
            Canvas(Modifier.size(56.dp)) {
                val s = size.minDimension
                drawCircle(mark, radius = s * 0.42f, style = Stroke(width = s * 0.08f))
                drawLine(mark, Offset(s * 0.22f, s * 0.22f), Offset(s * 0.78f, s * 0.78f), strokeWidth = s * 0.08f)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Connection",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Get back —\ncheck your connection.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
