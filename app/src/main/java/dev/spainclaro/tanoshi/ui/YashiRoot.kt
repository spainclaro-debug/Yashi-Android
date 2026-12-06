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

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        // Android WebView needs a few layout compatibility fixes
                        // for the embedded frontend (paged reader sizes/tap zones,
                        // centered dialogs). SPA route changes do not reload the
                        // page, so the same fixes are re-applied from
                        // doUpdateVisitedHistory below.
                        injectGlobalFixes(view)
                        injectReaderFixes(view, url)
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView?,
                        url: String?,
                        isReload: Boolean,
                    ) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        injectGlobalFixes(view)
                        injectReaderFixes(view, url)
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

// ---------------------------------------------------------------------------
// WebView compatibility fixes for the embedded Yashi web UI
//
// The frontend is designed for a desktop browser; inside an Android WebView a
// few things need help:
//  * the paged reader's fixed tap zones are covered by the page images, so
//    tapping to turn pages does nothing (and 100vh can be wrong with
//    useWideViewPort), which made "Reader Mode: Paged" look broken;
//  * the reader-settings panel is a bottom sheet that ends up off-centre;
//  * the per-manga migration dialog loses to the manga page topbar (z-index),
//    so its source list is not visible.
//
// These are injected after page loads and after SPA history changes. Each
// script guards itself, so repeated injection is harmless.
// ---------------------------------------------------------------------------

private fun injectGlobalFixes(view: WebView?) {
    view?.evaluateJavascript(GLOBAL_FIX_JS, null)
}

private fun injectReaderFixes(view: WebView?, url: String?) {
    if (view == null || url == null) return
    val path = runCatching { Uri.parse(url).path }.getOrNull() ?: return
    if (!path.startsWith("/chapter")) return
    view.evaluateJavascript(READER_FIX_JS, null)
}

private val GLOBAL_FIX_JS = """
(function(){
  if (window.__yashiGlobalFix) return;
  window.__yashiGlobalFix = true;
  var style = document.createElement('style');
  style.id = 'yashi-global-fix';
  style.textContent = [
    '.reader-settings.modal {',
    '  top: 50% !important; left: 50% !important; right: auto !important; bottom: auto !important;',
    '  transform: translate(-50%, -50%) !important;',
    '  width: min(92vw, 30rem) !important; max-width: 92vw !important;',
    '  max-height: 80vh !important; overflow-y: auto !important; -webkit-overflow-scrolling: touch !important;',
    '  border-radius: 0.75rem !important; z-index: 300 !important;',
    '}',
    '.migrate-modal, div[style*="z-index: 120"] { z-index: 500 !important; }',
    '.migrate-modal > div { max-height: 85vh !important; overflow-y: auto !important; }'
  ].join('\n');
  (document.head || document.documentElement).appendChild(style);
})();
""".trimIndent()

private val READER_FIX_JS = """
(function() {
  if (window.__yashiReaderFix) {
    if (window.__yashiApplyReaderFix) window.__yashiApplyReaderFix();
    return;
  }
  window.__yashiReaderFix = true;
  var style = document.createElement('style');
  style.id = 'yashi-reader-fix';
  (document.head || document.documentElement).appendChild(style);

  function pagedActive() {
    // The safest mode detection is the rendered reader itself: the paged
    // reader has the fixed #next/#prev navigation, continuous has the
    // chapter-end sentinel and no fixed navigation overlay.
    if (location.pathname.indexOf('/chapter') !== 0) return false;
    return !!document.getElementById('next') && !document.getElementById('chapter-end-sentinel');
  }

  window.__yashiApplyReaderFix = function() {
    var paged = pagedActive();
    window.__yashiPaged = paged;
    if (!paged) {
      // Continuous/webtoon must keep normal document scrolling: never leave
      // the paged fixed-height/overflow rules or pointer-event overrides on.
      style.textContent = '';
      return;
    }
    var h = window.innerHeight || document.documentElement.clientHeight || 0;
    if (!h) return;
    var pageList = document.getElementById('page-list');
    // The original double-page renderer centres the flex row; single-page does
    // not. Use that to give double its two 50% columns without side/middle
    // margins, matching the browser frontend's gapless spread.
    var double = !!pageList && getComputedStyle(pageList).justifyContent === 'center';
    var imageRule = double
      ? '#page-list > img { width: 50% !important; height: ' + h + 'px !important; max-width: 50% !important; max-height: ' + h + 'px !important; object-fit: contain !important; pointer-events: none !important; margin: 0 !important; }'
      : '#page-list > img { width: auto !important; height: auto !important; max-width: 100vw !important; max-height: ' + h + 'px !important; object-fit: contain !important; pointer-events: none !important; margin: auto !important; }';
    style.textContent = [
      '#page-list { width: 100vw !important; height: ' + h + 'px !important; overflow: hidden !important; }',
      imageRule,
      '#next, #prev, #hide-bar { pointer-events: auto !important; touch-action: manipulation !important; }',
      '.reader-settings.modal { z-index: 300 !important; }',
      '.topbar { z-index: 220 !important; }',
      '.bottombar { z-index: 210 !important; }'
    ].join('\n');
  };
  window.__yashiApplyReaderFix();
  window.addEventListener('resize', window.__yashiApplyReaderFix);

  document.addEventListener('click', function(e) {
    if (!window.__yashiPaged) return;
    if (location.pathname.indexOf('/chapter') !== 0) return;
    if (!e.isTrusted) return;
    var t = e.target;
    if (t && t.closest && t.closest('button, a, input, textarea, select, label, .reader-settings, .topbar, .bottombar')) return;
    var x = (e.clientX || 0) / (window.innerWidth || 1);
    var target = x > 0.66 ? document.getElementById('next')
               : x < 0.33 ? document.getElementById('prev')
               : document.getElementById('hide-bar');
    if (target) {
      e.preventDefault();
      e.stopPropagation();
      if (window.__yashiTapGuard) return;
      window.__yashiTapGuard = true;
      target.click();
      setTimeout(function() { window.__yashiTapGuard = false; }, 0);
    }
  }, true);

  setInterval(function() {
    if (window.__yashiApplyReaderFix) window.__yashiApplyReaderFix();
  }, 600);
})();
""".trimIndent()

