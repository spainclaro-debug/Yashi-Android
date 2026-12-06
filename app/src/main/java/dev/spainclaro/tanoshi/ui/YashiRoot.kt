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
                        injectMigrationFix(view)
                        injectAutoBackup(view)
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView?,
                        url: String?,
                        isReload: Boolean,
                    ) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        injectGlobalFixes(view)
                        injectReaderFixes(view, url)
                        injectMigrationFix(view)
                        injectAutoBackup(view)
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

private fun injectMigrationFix(view: WebView?) {
    view?.evaluateJavascript(MIGRATION_FIX_JS, null)
}

private fun injectAutoBackup(view: WebView?) {
    view?.evaluateJavascript(AUTO_BACKUP_JS, null)
}

private val GLOBAL_FIX_JS = """
(function(){
  if (window.__yashiGlobalFix) return;
  window.__yashiGlobalFix = true;
  var style = document.createElement('style');
  style.id = 'yashi-global-fix';
  var navRail = '@media (min-width: 1024px) {' +
    ' .bottombar {' +
    ' display: flex !important;' +
    ' flex-direction: column !important;' +
    ' justify-content: flex-start !important;' +
    ' top: calc(env(safe-area-inset-top) + 2rem) !important;' +
    ' bottom: 0 !important;' +
    ' height: auto !important;' +
    ' width: 5rem !important;' +
    ' padding: 0.75rem 0 calc(env(safe-area-inset-bottom) + 0.5rem) 0 !important;' +
    ' overflow-y: auto !important;' +
    ' }' +
    ' .bottombar > a, .bottombar > button {' +
    ' flex: 0 0 auto !important;' +
    ' width: 100% !important;' +
    ' margin: 0.35rem 0 !important;' +
    ' padding: 0.5rem 0.1rem !important;' +
    ' }' +
    ' .bottombar > a[href$="/settings"] { margin-top: auto !important; }' +
    ' }';
  style.textContent = [
    '.reader-settings.modal { z-index: 300 !important; }',
    '.migrate-modal { z-index: 500 !important; }',
    'div[style*="z-index: 120"] { z-index: 500 !important; }',
    // Accent colour for toggled options so the active choice is obvious.
    '.reader-settings button.active { background-color: var(--primary-color) !important; color: #fff !important; border-radius: 0.35rem !important; }',
    '.content button.active { background-color: var(--primary-color) !important; color: #fff !important; }',
    '.theme-preset-row.active { border-color: var(--primary-color) !important; }',
    // Tablet/desktop: the bottom bar becomes a left navigation rail. Keep the
    // tab buttons compact at the top and pin Settings to the bottom instead of
    // stretching all six buttons over the full height.
    navRail
  ].join(String.fromCharCode(10));
  (document.head || document.documentElement).appendChild(style);

  function metrics() {
    var vv = window.visualViewport;
    var lw = window.innerWidth || document.documentElement.clientWidth || 360;
    var lh = window.innerHeight || document.documentElement.clientHeight || 640;
    if (vv && vv.width > 0 && vv.height > 0) {
      return { x: vv.offsetLeft || 0, y: vv.offsetTop || 0, w: vv.width, h: vv.height };
    }
    return { x: 0, y: 0, w: lw, h: lh };
  }

  function setPx(el, prop, value) {
    try { el.style.setProperty(prop, value, 'important'); } catch (e) {}
  }

  function fitReaderSettings(m, v) {
    var width = Math.min(Math.floor(v.w * 0.94), 512);
    var maxHeight = Math.max(240, Math.floor(v.h * 0.88));
    setPx(m, 'position', 'fixed');
    setPx(m, 'left', Math.floor(v.x + v.w / 2) + 'px');
    setPx(m, 'top', Math.floor(v.y + v.h / 2) + 'px');
    setPx(m, 'right', 'auto');
    setPx(m, 'bottom', 'auto');
    setPx(m, 'transform', 'translate(-50%, -50%)');
    setPx(m, 'width', width + 'px');
    setPx(m, 'max-width', width + 'px');
    // Content-sized: no fixed height, so there is no empty filler area below
    // the last settings row; very tall content is capped and scrolls.
    setPx(m, 'height', 'auto');
    setPx(m, 'max-height', maxHeight + 'px');
    setPx(m, 'margin', '0');
    setPx(m, 'border-radius', '0.75rem');
    setPx(m, 'overflow-y', 'auto');
    setPx(m, 'overflow-x', 'hidden');
    setPx(m, 'z-index', '300');
    setPx(m, 'padding-bottom', 'calc(env(safe-area-inset-bottom) + 1rem)');
  }

  function findList(box) {
    var list = null;
    if (!box) return null;
    Array.from(box.children).forEach(function(child) {
      if (child.tagName === 'DIV' && child.style && child.style.overflowY === 'auto') list = child;
    });
    return list;
  }

  function fitMigrate(mm, v) {
    setPx(mm, 'left', v.x + 'px');
    setPx(mm, 'top', v.y + 'px');
    setPx(mm, 'right', 'auto');
    setPx(mm, 'bottom', 'auto');
    setPx(mm, 'width', v.w + 'px');
    setPx(mm, 'height', v.h + 'px');
    setPx(mm, 'z-index', '500');
    var box = mm.firstElementChild;
    if (!box) return;
    var bw = Math.min(Math.floor(v.w * 0.92), 448);
    var bh = Math.max(240, Math.floor(v.h * 0.85));
    setPx(box, 'width', bw + 'px');
    setPx(box, 'max-width', bw + 'px');
    setPx(box, 'min-width', '0');
    setPx(box, 'max-height', bh + 'px');
    setPx(box, 'border-radius', '0.75rem');
    setPx(box, 'display', 'flex');
    setPx(box, 'flex-direction', 'column');
    var list = findList(box);
    if (list) {
      setPx(list, 'flex', '1 1 auto');
      setPx(list, 'min-height', '0');
      setPx(list, 'overflow-y', 'auto');
    }
  }

  function diag(tag) {
    var flag = '__yashiDiag' + tag;
    if (window[flag]) return;
    window[flag] = true;
    setTimeout(function() {
      try {
        var bridge = window.TanoshiApp;
        if (!bridge || !bridge.saveBackup) return;
        var v = metrics();
        var m = document.querySelector('.reader-settings.modal');
        var mm = document.querySelector('.migrate-modal');
        var box = mm ? mm.firstElementChild : null;
        var list = findList(box);
        var report = JSON.stringify({
          tag: tag,
          url: location.href,
          metrics: v,
          innerWidth: window.innerWidth,
          innerHeight: window.innerHeight,
          dpr: window.devicePixelRatio,
          readerModal: m ? {
            rect: m.getBoundingClientRect().toJSON(),
            scrollHeight: m.scrollHeight,
            computedMaxHeight: getComputedStyle(m).maxHeight
          } : null,
          migrateModal: mm ? {
            rect: mm.getBoundingClientRect().toJSON(),
            boxRect: box ? box.getBoundingClientRect().toJSON() : null,
            buttons: box ? box.querySelectorAll('button').length : null,
            listHeight: list ? list.getBoundingClientRect().height : null
          } : null
        }, null, 2);
        bridge.saveBackup('yashi-diag-' + tag + '.txt', report);
      } catch (e) {}
    }, 1500);
  }

  // Only write styles when a dialog first appears or the viewport changes;
  // continuously rewriting them makes the blurred glass layers flicker on some
  // WebViews.
  var lastMigrate = null;
  var lastKey = '';

  // Yashi is a single-device app: the account/profile and user-management
  // entries in the web UI settings have no purpose, so hide them.
  function cleanSettings() {
    if (location.pathname.indexOf('/settings') !== 0) return;
    var selectors = [
      'a.me',
      'a[href="/settings/user"]',
      'a[href="/settings/users"]',
      'a[href="/settings/users/create"]'
    ];
    selectors.forEach(function(selector) {
      Array.from(document.querySelectorAll(selector)).forEach(function(el) {
        if (el.style.display !== 'none') setPx(el, 'display', 'none');
      });
    });
  }

  function tick() {
    cleanSettings();
    var v = metrics();
    var key = Math.round(v.w) + 'x' + Math.round(v.h) + 'x' + Math.round(v.x) + 'x' + Math.round(v.y);

    // Several modals share the reader-settings/modal classes (reader settings,
    // Change Library category picker, tracker picker). The first one in the
    // DOM may be hidden while a later one is visible, so size all visible ones
    // and only write styles when the element or viewport changed.
    var modals = document.querySelectorAll('.reader-settings.modal');
    var readerVisible = false;
    Array.prototype.forEach.call(modals, function(m) {
      if (getComputedStyle(m).display === 'none') return;
      readerVisible = true;
      if (m.dataset.yashiFitKey !== key) {
        fitReaderSettings(m, v);
        m.dataset.yashiFitKey = key;
      }
    });
    if (readerVisible) {
      diag('reader');
    }

    var mm = document.querySelector('.migrate-modal');
    if (mm) {
      if (mm !== lastMigrate || key !== lastKey) {
        fitMigrate(mm, v);
        lastMigrate = mm;
      }
      diag('migrate');
    } else {
      lastMigrate = null;
    }

    lastKey = key;
  }

  tick();
  setInterval(tick, 400);
  window.addEventListener('resize', function() {
    lastKey = '';
    tick();
  });
  window.addEventListener('orientationchange', function() {
    lastKey = '';
    tick();
  });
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
  var lastCss = '';

  function readerMode() {
    if (location.pathname.indexOf('/chapter') !== 0) return 'none';
    var pageList = document.getElementById('page-list');
    if (!pageList) return 'none';
    var paged = !!document.getElementById('next') && !document.getElementById('chapter-end-sentinel');
    return paged ? 'paged' : 'continuous';
  }

  function activeFit() {
    var buttons = document.querySelectorAll('.reader-settings button');
    for (var i = 0; i < buttons.length; i++) {
      var label = (buttons[i].textContent || '').trim();
      if ((label === 'Height' || label === 'Width' || label === 'All') && buttons[i].classList.contains('active')) {
        return label.toLowerCase();
      }
    }
    return 'all';
  }

  function pagedImageRule(fit, h, double) {
    var common = ' object-fit: contain !important; pointer-events: none !important;';
    if (double) {
      if (fit === 'height') {
        return '#page-list > img { height: ' + h + 'px !important; width: auto !important; max-height: ' + h + 'px !important; max-width: 50vw !important; margin: 0 !important;' + common + ' }';
      }
      if (fit === 'width') {
        return '#page-list > img { width: 50vw !important; height: auto !important; max-height: none !important; max-width: 50vw !important; margin: 0 !important;' + common + ' }';
      }
      return '#page-list > img { width: 50vw !important; height: auto !important; max-width: 50vw !important; max-height: ' + h + 'px !important; margin: 0 !important;' + common + ' }';
    }
    if (fit === 'height') {
      return '#page-list > img { height: ' + h + 'px !important; width: auto !important; max-height: ' + h + 'px !important; max-width: none !important; margin: auto !important;' + common + ' }';
    }
    if (fit === 'width') {
      return '#page-list > img { width: 100vw !important; height: auto !important; max-height: none !important; max-width: none !important; margin: auto !important;' + common + ' }';
    }
    return '#page-list > img { width: auto !important; height: auto !important; max-width: 100vw !important; max-height: ' + h + 'px !important; margin: auto !important;' + common + ' }';
  }

  function continuousImageRule(fit, h, cap) {
    // The continuous reader is designed for the browser, where it caps page
    // width at 768px. Keep that cap but express the sizes in pixels: WebView
    // does not always agree with vh units, and Fit=Height with 100vh images
    // made the continuous reader jump/blank.
    if (fit === 'height') {
      return '#page-list img { height: ' + h + 'px !important; width: auto !important; max-height: ' + h + 'px !important; max-width: ' + cap + 'px !important; object-fit: contain !important; }';
    }
    if (fit === 'width') {
      return '#page-list img { width: ' + cap + 'px !important; height: auto !important; max-height: none !important; max-width: ' + cap + 'px !important; object-fit: initial !important; }';
    }
    return '#page-list img { width: auto !important; height: auto !important; max-width: ' + cap + 'px !important; max-height: ' + h + 'px !important; object-fit: contain !important; }';
  }

  window.__yashiApplyReaderFix = function() {
    var mode = readerMode();
    window.__yashiPaged = mode === 'paged';
    if (mode === 'none') {
      if (lastCss !== '') {
        style.textContent = '';
        lastCss = '';
      }
      return;
    }
    var h = window.innerHeight || document.documentElement.clientHeight || 0;
    if (!h) return;
    var vw = window.innerWidth || document.documentElement.clientWidth || 0;
    var fit = activeFit();
    var rules = [];
    if (mode === 'paged') {
      var pageList = document.getElementById('page-list');
      var double = !!pageList && getComputedStyle(pageList).justifyContent === 'center';
      rules.push('#page-list { width: 100vw !important; height: ' + h + 'px !important; overflow-x: hidden !important; overflow-y: ' + (fit === 'width' ? 'auto' : 'hidden') + ' !important; display: flex !important; }');
      rules.push(pagedImageRule(fit, h, double));
      rules.push('#next, #prev, #hide-bar { pointer-events: auto !important; touch-action: manipulation !important; }');
    } else {
      var cap = Math.min(Math.round(vw), 768);
      rules.push(continuousImageRule(fit, h, cap));
      rules.push('#page-list img { margin-left: auto !important; margin-right: auto !important; }');
    }
    rules.push('.reader-settings.modal { z-index: 300 !important; }');
    rules.push('.topbar { z-index: 220 !important; }');
    rules.push('.bottombar { z-index: 210 !important; }');
    var css = rules.join(String.fromCharCode(10));
    if (css !== lastCss) {
      style.textContent = css;
      lastCss = css;
    }
  };
  window.__yashiApplyReaderFix();
  window.addEventListener('resize', window.__yashiApplyReaderFix);
  document.addEventListener('click', function() {
    // Re-apply right after a settings button (Fit) changed the signals.
    setTimeout(function() { if (window.__yashiApplyReaderFix) window.__yashiApplyReaderFix(); }, 80);
  }, true);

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
  }, 500);
})();
""".trimIndent()


/**
 * Migration dialog fallback.
 *
 * On some WebViews the per-manga "Migrate manga to source" dialog renders its
 * source list empty (the embedded frontend fetches it through a loader shared
 * with the manga detail request). The dialog is also much narrower than the
 * server frontend. This script keeps the web UI's own behaviour when its list
 * arrives; otherwise it fetches the installed sources itself, renders the same
 * migration actions, and starts the normal migration flow by writing the
 * frontend's `migration:state` and opening the destination catalogue page.
 */
private val MIGRATION_FIX_JS = """
(function() {
  if (window.__yashiMigrationFix) return;
  window.__yashiMigrationFix = true;

  function authToken() {
    try {
      var raw = localStorage.getItem('token') || '';
      if (!raw) return '';
      try {
        var parsed = JSON.parse(raw);
        if (typeof parsed === 'string') return parsed;
      } catch (e) {}
      return raw.replace(/^"|"$/g, '');
    } catch (e) {
      return '';
    }
  }

  function gql(query) {
    return fetch('/graphql', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + authToken()
      },
      body: JSON.stringify({ query: query })
    }).then(function(response) {
      return response.json();
    }).then(function(body) {
      if (body && body.errors && body.errors.length) {
        throw new Error(body.errors[0].message || 'GraphQL error');
      }
      return body.data || {};
    });
  }

  function currentManga() {
    var byId = location.pathname.match(/^\/manga\/(\d+)/);
    if (byId) {
      return gql('{ manga(id: ' + byId[1] + ') { id title source { id name } } }')
        .then(function(data) { return data.manga; });
    }
    var byPath = location.pathname.match(/^\/manga\/(\d+)\/([^\/?#]+)/);
    if (byPath) {
      var encoded = byPath[2].replace(/-/g, '+').replace(/_/g, '/');
      while (encoded.length % 4) encoded += '=';
      var path;
      try { path = atob(encoded); } catch (e) { return Promise.reject(new Error('invalid manga path')); }
      return gql('{ mangaBySourcePath(sourceId: ' + byPath[1] + ', path: ' + JSON.stringify(path) + ') { id title source { id name } } }')
        .then(function(data) { return data.mangaBySourcePath; });
    }
    return Promise.reject(new Error('not a manga page'));
  }

  function renderSources(container) {
    container.dataset.yashiSources = 'loading';
    container.textContent = '';
    var loading = document.createElement('div');
    loading.textContent = 'Loading sources…';
    loading.style.padding = '0.5rem';
    loading.style.opacity = '0.8';
    container.appendChild(loading);

    Promise.all([
      currentManga(),
      gql('{ installedSources(checkUpdate: false) { id name } }')
    ]).then(function(results) {
      var manga = results[0];
      var sources = (results[1] && results[1].installedSources) || [];
      if (!manga || !manga.id || !manga.source) throw new Error('manga not found');
      sources = sources.slice().sort(function(a, b) {
        return (a.name || '').localeCompare((b.name || ''), undefined, { sensitivity: 'base', numeric: true });
      });
      container.textContent = '';
      sources.forEach(function(source) {
        var button = document.createElement('button');
        button.type = 'button';
        button.className = 'action-button';
        button.textContent = source.name;
        button.style.display = 'block';
        button.style.width = '100%';
        button.style.textAlign = 'left';
        button.style.padding = '0.6rem 0.75rem';
        button.style.margin = '0.3rem 0';
        button.style.borderRadius = '0.5rem';
        button.style.background = 'var(--background-color-200)';
        button.style.color = 'var(--color)';
        button.style.border = 'none';
        button.style.fontSize = '0.95rem';
        button.addEventListener('click', function() {
          var state = {
            from_manga_id: Number(manga.id),
            from_source_id: Number(manga.source.id),
            from_title: manga.title,
            to_source_id: Number(source.id)
          };
          try {
            localStorage.setItem('migration:state', JSON.stringify(state));
          } catch (e) {
            return;
          }
          location.href = '/catalogue/' + String(source.id) + '?query=' + encodeURIComponent(manga.title || '');
        });
        container.appendChild(button);
      });
      if (!sources.length) {
        var none = document.createElement('div');
        none.textContent = 'No installed sources';
        none.style.padding = '0.5rem';
        none.style.opacity = '0.8';
        container.appendChild(none);
      }
      container.dataset.yashiSources = 'done';
    }).catch(function(error) {
      container.dataset.yashiSources = 'error';
      container.textContent = '';
      var message = document.createElement('div');
      message.textContent = 'Could not load sources: ' + (error && error.message ? error.message : error);
      message.style.padding = '0.5rem';
      message.style.color = '#ff8a80';
      container.appendChild(message);
      var retry = document.createElement('button');
      retry.textContent = 'Retry';
      retry.style.margin = '0.5rem 0';
      retry.style.padding = '0.4rem 0.75rem';
      retry.addEventListener('click', function() {
        container.dataset.yashiSources = '';
        renderSources(container);
      });
      container.appendChild(retry);
    });
  }

  function findList(box) {
    var list = null;
    if (!box) return null;
    Array.from(box.children).forEach(function(child) {
      if (child.tagName === 'DIV' && child.style && child.style.overflowY === 'auto') list = child;
    });
    return list;
  }

  function sortList(list) {
    if (!list) return;
    var buttons = Array.from(list.children).filter(function(el) { return el.tagName === 'BUTTON'; });
    if (buttons.length < 2) return;
    var names = buttons.map(function(b) { return (b.textContent || '').trim(); });
    var sorted = names.slice().sort(function(a, b) {
      return a.localeCompare(b, undefined, { sensitivity: 'base', numeric: true });
    });
    var alreadySorted = names.every(function(name, index) { return name === sorted[index]; });
    if (alreadySorted) return;
    buttons.sort(function(a, b) {
      return (a.textContent || '').trim().localeCompare((b.textContent || '').trim(), undefined, { sensitivity: 'base', numeric: true });
    });
    buttons.forEach(function(b) { list.appendChild(b); });
  }

  var activeModal = null;

  setInterval(function() {
    if (location.pathname.indexOf('/manga') !== 0) return;
    var modal = document.querySelector('.migrate-modal');
    if (!modal) {
      activeModal = null;
      return;
    }
    var box = modal.firstElementChild;
    if (!box) return;

    // Alphabetical source list (the frontend renders sources in plugin load
    // order). Sorting only reorders when it is actually out of order.
    sortList(findList(box));

    if (modal !== activeModal) {
      activeModal = modal;
      var container = null;
      Array.from(box.children).forEach(function(child) {
        if (child.tagName === 'DIV' && child.style && child.style.overflowY === 'auto') {
          container = child;
        }
      });
      if (!container) return;
      // Give the embedded frontend's own fetch a moment; only take over when
      // it still renders an empty list.
      setTimeout(function() {
        if (!document.body.contains(modal)) return;
        if (container.querySelector('button')) return;
        if (container.dataset.yashiSources === 'loading' || container.dataset.yashiSources === 'done') return;
        renderSources(container);
      }, 1200);
    }
  }, 700);
})();
""".trimIndent()

private val AUTO_BACKUP_JS = """
(function() {
  if (window.__yashiAutoBackup) return;
  window.__yashiAutoBackup = true;

  function authToken() {
    try {
      var raw = localStorage.getItem('token') || '';
      if (!raw) return '';
      try {
        var parsed = JSON.parse(raw);
        if (typeof parsed === 'string') return parsed;
      } catch (e) {}
      return raw.replace(/^"|"$/g, '');
    } catch (e) {
      return '';
    }
  }

  function dateKey() {
    var d = new Date();
    function pad(n) { return (n < 10 ? '0' : '') + n; }
    return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
  }

  var running = false;

  // Keep a daily library/history backup in Downloads so a bad update, an
  // uninstall or cleared app data never means starting over. Restorable from
  // Settings -> Backup and Restore.
  function maybeBackup() {
    if (running) return;
    var token = authToken();
    if (!token) return;
    var bridge = window.TanoshiApp;
    if (!bridge || !bridge.saveBackup) return;
    var key = dateKey();
    try {
      if (localStorage.getItem('yashi:autobackup') === key) return;
    } catch (e) {
      return;
    }
    running = true;
    fetch('/graphql', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + token
      },
      body: JSON.stringify({ query: 'query { exportBackup }' })
    }).then(function(response) {
      return response.json();
    }).then(function(body) {
      var data = body && body.data && body.data.exportBackup;
      if (typeof data !== 'string' || data.length < 20) throw new Error('empty backup');
      var result = bridge.saveBackup('yashi-auto-backup-' + key + '.json', data);
      if (typeof result === 'string' && result.indexOf('OK') === 0) {
        try { localStorage.setItem('yashi:autobackup', key); } catch (e) {}
      }
    }).catch(function() {
      // Retried on the next tick (e.g. server still starting).
    }).then(function() {
      running = false;
    });
  }

  setTimeout(maybeBackup, 12000);
  setInterval(maybeBackup, 120000);
})();
""".trimIndent()
