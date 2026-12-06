package de.oakwood.karoo.reels

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView

/** Minimal Karoo 3 proof of concept: Instagram's own mobile web experience in a WebView. */
class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var hint: TextView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        webView = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            // Explicit Android Chrome mobile UA: the stock Karoo WebView UA can
            // make Instagram choose its desktop/tablet Reels layout.
            settings.userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.useWideViewPort = false
            settings.loadWithOverviewMode = false
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return handleUrl(view, request?.url?.toString())
                }

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    return handleUrl(view, url)
                }

                override fun onPageFinished(view: WebView?, url: String?) { hint.visibility = View.GONE }
            }
        }
        hint = TextView(this).apply {
            text = "KAROO REELS  •  Instagram wird geladen …"
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(12, 8, 12, 8)
            setBackgroundColor(0x99000000.toInt())
        }
        root.addView(webView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hint, FrameLayout.LayoutParams(-2, -2))
        setContentView(root)
        if (savedInstanceState == null) webView.loadUrl("https://www.instagram.com/reels/")
        else webView.restoreState(savedInstanceState)
    }

    /**
     * Instagram sometimes sends app/deep-link schemes (for example intent:// or fb://).
     * A Karoo has no matching phone app, so keep normal web links in the WebView and
     * use an intent's HTTPS fallback when one is provided. Silently consume unsupported
     * schemes instead of showing Chromium's ERR_UNKNOWN_URL_SCHEME page.
     */
    private fun handleUrl(view: WebView?, rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return true
        val parsed = android.net.Uri.parse(rawUrl)
        val scheme = parsed.scheme?.lowercase()
        val host = parsed.host?.lowercase().orEmpty()

        // Never navigate to Google Play from this head unit.
        if (host == "play.google.com" || host == "market.android.com") return true
        if (scheme == "market") return true
        if (scheme == "http" || scheme == "https") return false

        if (scheme == "intent") {
            try {
                val intent = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME)
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (!fallback.isNullOrBlank()) {
                    val fallbackUri = android.net.Uri.parse(fallback)
                    val fallbackHost = fallbackUri.host?.lowercase().orEmpty()
                    if ((fallbackUri.scheme == "http" || fallbackUri.scheme == "https") &&
                        fallbackHost != "play.google.com" && fallbackHost != "market.android.com") {
                        view?.loadUrl(fallback)
                    }
                }
            } catch (_: Exception) {
                // Unsupported or malformed deep link: stay on the current web page.
            }
        }
        return true
    }

    private fun enterImmersiveMode() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) { webView.stopLoading(); webView.destroy() }
        super.onDestroy()
    }
}
