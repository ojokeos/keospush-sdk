package co.keos.sdk.push.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import android.webkit.WebSettings

class LiveChatWidget : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        val chatUrl = intent.getStringExtra("CHAT_URL") ?: "https://labdesk.keos.co/livechat"

        // Optional: Improves loading and rendering
        val webSettings = webView.settings
        webSettings.javaScriptEnabled = true
        webSettings.domStorageEnabled = true
        webSettings.cacheMode = WebSettings.LOAD_DEFAULT
        webSettings.loadWithOverviewMode = true
        webSettings.useWideViewPort = true

        // Load within WebView, not in external browser
        webView.webViewClient = WebViewClient()

        webView.loadUrl(chatUrl)
    }

    override fun onBackPressed() {
        // If the user can go back in the webview, go back in webview history
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
