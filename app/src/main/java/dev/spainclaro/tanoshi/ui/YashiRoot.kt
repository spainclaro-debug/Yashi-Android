package dev.spainclaro.tanoshi.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.system.Os
import android.system.OsConstants
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.spainclaro.tanoshi.auth.LocalAuth
import dev.spainclaro.tanoshi.server.RunState
import dev.spainclaro.tanoshi.server.ServerStateRepository
import dev.spainclaro.tanoshi.server.TanhoshiService
import dev.spainclaro.tanoshi.startup.YashiStartup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Yashi is a single-device app: there is no server dashboard. It starts the
 * embedded server on loopback (picking a free port first), signs in locally
 * (no login page), then shows the Tanoshi/Yakushi web UI full screen.
 */
@Composable
fun YashiRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snapshot by ServerStateRepository.state.collectAsStateWithLifecycle()
    var token by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authAttempt by remember { mutableStateOf(0) }
    var retried by remember { mutableStateOf(false) }
    var retrying by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (ServerStateRepository.state.value.state == RunState.STOPPED) {
            // Make sure the default port is usable before the first launch.
            withContext(Dispatchers.IO) { runCatching { YashiStartup.prepare(context) } }
            runCatching { TanhoshiService.start(context) }
        }
    }

    // A device may already use the configured port (8080). If the first start
    // fails, retry once on a different free port automatically.
    LaunchedEffect(snapshot.state) {
        if (snapshot.state == RunState.ERROR && !retried) {
            retried = true
            withContext(Dispatchers.IO) { runCatching { YashiStartup.forceNewPort(context) } }
            runCatching { TanhoshiService.restart(context) }
        }
    }

    LaunchedEffect(snapshot.state, snapshot.port, authAttempt) {
        if (snapshot.state == RunState.RUNNING && token == null) {
            val result = withContext(Dispatchers.IO) {
                LocalAuth.ensureToken(context, snapshot.port)
            }
            result.fold(
                onSuccess = { token = it; authError = null },
                onFailure = { authError = it.message },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor.Black),
    ) {
        when {
            token != null && snapshot.state == RunState.RUNNING ->
                key(snapshot.port) {
                    YashiWebView(port = snapshot.port, token = token!!)
                }
            snapshot.state == RunState.ERROR -> StartupMessage(
                title = "Yashi could not start the reader",
                body = buildString {
                    append(snapshot.lastError ?: "The local engine reported an error.")
                    append("\n\nPort: ")
                    append(snapshot.port)
                    val pageSizeKb = runCatching {
                        Os.sysconf(OsConstants._SC_PAGE_SIZE) / 1024
                    }.getOrDefault(0L)
                    append("\nDevice: Android ")
                    append(Build.VERSION.RELEASE)
                    append(" (SDK ")
                    append(Build.VERSION.SDK_INT)
                    append("), ")
                    append(Build.SUPPORTED_ABIS.joinToString("/"))
                    if (pageSizeKb > 0) {
                        append(", page size ")
                        append(pageSizeKb)
                        append(" KB")
                    }
                    append("\nYashi retries on another port automatically; tap Retry to try again.")
                },
                actionLabel = if (retrying) "Retrying…" else "Retry",
                onAction = {
                    if (!retrying) {
                        retrying = true
                        token = null
                        authError = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                runCatching { YashiStartup.forceNewPort(context) }
                            }
                            runCatching { TanhoshiService.restart(context) }
                            retrying = false
                        }
                    }
                },
            )
            authError != null -> StartupMessage(
                title = "Yashi could not sign in",
                body = authError ?: "Unknown error.",
                actionLabel = "Retry",
                onAction = {
                    authError = null
                    authAttempt += 1
                },
            )
            else -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(color = ComposeColor(0xFFA51622))
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (snapshot.state == RunState.STARTING) {
                        "Starting Yashi…"
                    } else {
                        "Waiting for the reader…"
                    },
                    color = ComposeColor.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun StartupMessage(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = title, color = ComposeColor.White, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            color = ComposeColor(0xFFCCCCCC),
            style = MaterialTheme.typography.bodySmall,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YashiWebView(port: Int, token: String) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var fileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = fileChooserCallback
        fileChooserCallback = null
        callback?.onReceiveValue(
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data),
        )
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            (context as? Activity)?.moveTaskToBack(true)
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
            WebView(viewContext).apply {
                setBackgroundColor(Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.loadsImagesAutomatically = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                addJavascriptInterface(WebAppBridge(viewContext) { webView }, "TanoshiApp")
                webChromeClient = object : WebChromeClient() {
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: WebChromeClient.FileChooserParams?,
                    ): Boolean {
                        fileChooserCallback?.onReceiveValue(null)
                        fileChooserCallback = filePathCallback
                        val intent = fileChooserParams?.createIntent()
                            ?: Intent(Intent.ACTION_GET_CONTENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("*/*")
                        return try {
                            fileChooserLauncher.launch(intent)
                            true
                        } catch (error: Exception) {
                            fileChooserCallback = null
                            false
                        }
                    }
                }
                webViewClient = object : WebViewClient() {
                    private var injected = false

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        if (!injected) {
                            injected = true
                            view?.evaluateJavascript(
                                "localStorage.setItem('token','$token');",
                                null,
                            )
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        // Ignore resource errors; the page is loaded once the
                        // server is ready and individual images may fail.
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url ?: return false
                        val host = target.host ?: return false
                        if (host == "127.0.0.1" || host == "localhost") return false
                        runCatching {
                            viewContext.startActivity(
                                Intent(Intent.ACTION_VIEW, target)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        return true
                    }
                }
                loadUrl("http://127.0.0.1:$port/")
                webView = this
            }
        },
    )
}
