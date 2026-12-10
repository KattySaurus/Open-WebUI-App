package com.kattysaurus.openwebui

import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.CookieManager
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.graphics.Color
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent

/**
 * A thin native shell around Open WebUI.
 * The server address is a host IP (or hostname) on your LAN, e.g. http://192.168.1.50:3000
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var webView: WebView
    private lateinit var setupContainer: View
    private lateinit var urlInput: EditText
    private lateinit var progressBar: ProgressBar

    private var serverUrl: String = ""
    private var wasStopped = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("openwebui_prefs", MODE_PRIVATE)
        serverUrl = prefs.getString(PREF_SERVER_URL, "") ?: ""

        webView = findViewById(R.id.webview)
        setupContainer = findViewById(R.id.setup_container)
        urlInput = findViewById(R.id.url_input)
        progressBar = findViewById(R.id.progress_bar)

        configureWebView()

        findViewById<View>(R.id.btn_connect).setOnClickListener { connectFromInput() }
        findViewById<View>(R.id.btn_skip_https).setOnClickListener {
            urlInput.setText(urlInput.text.toString().replace("http://", "https://"))
        }

        if (TextUtils.isEmpty(serverUrl)) {
            showSetup()
        } else {
            showWebView()
            loadServer(serverUrl)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progressBar.visibility = View.GONE
                applyStatusBarColorFromPage()
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                // Self-signed certs are common on a home LAN. Proceed, but warn once.
                Toast.makeText(
                    this@MainActivity,
                    R.string.ssl_warning,
                    Toast.LENGTH_LONG
                ).show()
                handler?.proceed()
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                // Keep everything inside the app; only leave for truly external links
                // (not on the server host) handled by the browser as a fallback.
                return false
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            allowFileAccess = false
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(true)
            builtInZoomControls = false
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        }
    }

    /**
     * Paint the status bar to match the loaded page background so the app
     * blends edge-to-edge with Open WebUI (dark or light theme) instead of
     * showing a colored banner.
     */
    private fun applyStatusBarColorFromPage() {
        val js = "(function(){var c=getComputedStyle(document.body).backgroundColor;" +
            "if(c==='transparent'||c==='rgba(0, 0, 0, 0)'){" +
            "c=getComputedStyle(document.documentElement).backgroundColor;}return c;})()"
        webView.evaluateJavascript(js) { value ->
            val rgb = parseCssColor(value ?: return@evaluateJavascript)
                ?: return@evaluateJavascript
            window.statusBarColor = rgb
            val luminance = (0.299 * Color.red(rgb) + 0.587 * Color.green(rgb) +
                    0.114 * Color.blue(rgb)) / 255.0
            WindowInsetsControllerCompat(window, window.decorView)
                .isAppearanceLightStatusBars = luminance > 0.5
        }
    }

    private fun parseCssColor(value: String): Int? {
        val unquoted = value.trim().trim('"')
        val rgb = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(unquoted)
            ?: return null
        val (r, g, b) = rgb.destructured
        if (unquoted.startsWith("rgba") && unquoted.endsWith(", 0)")) return null
        return Color.rgb(r.toInt(), g.toInt(), b.toInt())
    }
    private fun connectFromInput() {
        val raw = urlInput.text.toString().trim()
        var candidate = raw
        if (!candidate.startsWith("http://") && !candidate.startsWith("https://")) {
            candidate = "http://$candidate"
        }
        serverUrl = candidate.trimEnd('/')
        prefs.edit().putString(PREF_SERVER_URL, serverUrl).apply()
        showWebView()
        loadServer(serverUrl)
    }

    private fun loadServer(url: String) {
        webView.loadUrl(url)
    }

    private fun showSetup() {
        setupContainer.visibility = View.VISIBLE
        webView.visibility = View.GONE
    }

    private fun showWebView() {
        setupContainer.visibility = View.GONE
        webView.visibility = View.VISIBLE
    }

    private fun promptForServer() {
        urlInput.setText(serverUrl)
        showSetup()
        urlInput.selectAll()
    }

    override fun onStop() {
        super.onStop()
        // Remember we left the app so we can re-sync on return.
        wasStopped = true
    }

    override fun onResume() {
        super.onResume()
        val shouldReload = wasStopped
        wasStopped = false
        // Open WebUI sessions can go stale while backgrounded (websockets
        // drop, etc.), so reload the page when re-entering the app.
        if (shouldReload && ::webView.isInitialized && webView.url != null &&
                webView.progress < 100) {
            webView.reload()
        }
    }
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, MENU_CHANGE_SERVER, 0, R.string.menu_change_server).apply {
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(0, MENU_OPEN_BROWSER, 1, R.string.menu_open_browser).apply {
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(0, MENU_RELOAD, 2, R.string.menu_reload).apply {
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            MENU_CHANGE_SERVER -> {
                promptForServer()
                true
            }
            MENU_OPEN_BROWSER -> {
                val url = webView.url ?: serverUrl
                if (url.isNotEmpty()) {
                    try {
                        CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(url))
                    } catch (_: Exception) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
                true
            }
            MENU_RELOAD -> {
                webView.reload()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (setupContainer.visibility == View.VISIBLE) {
            super.onBackPressed()
            return
        }
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val PREF_SERVER_URL = "server_url"
        private const val MENU_CHANGE_SERVER = 1
        private const val MENU_OPEN_BROWSER = 2
        private const val MENU_RELOAD = 3
    }
}