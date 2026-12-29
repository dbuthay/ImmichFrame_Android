package com.immichframe.immichframe

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.preference.PreferenceManager

/**
 * Shows the server's own admin page (<server>/admin) so the server settings can be changed
 * from the frame. The server stays the only editor of its settings: this screen adds no
 * settings of its own and never stores the admin password. The page keeps it in
 * sessionStorage, which belongs to this WebView and goes away with it.
 */
class AdminActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val serverUrl = PreferenceManager.getDefaultSharedPreferences(this)
            .getString("webview_url", "")?.trim()?.trimEnd('/') ?: ""
        val server = serverUrl.toUri()
        if (server.scheme !in listOf("http", "https") || server.host.isNullOrEmpty()) {
            Toast.makeText(this, "Enter the ImmichFrame server URL first.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            webViewClient = AdminWebViewClient(server)
        }

        setContentView(buildLayout(webView))

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        webView.loadUrl("$serverUrl/admin")
        webView.requestFocus()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun buildLayout(webView: WebView): LinearLayout {
        val padding = (12 * resources.displayMetrics.density).toInt()

        val note = TextView(this).apply {
            text = getString(R.string.admin_shared_note)
            setTextColor(Color.LTGRAY)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val close = Button(this).apply {
            text = getString(R.string.admin_close)
            setOnClickListener { finish() }
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(padding, padding / 2, padding, padding / 2)
            addView(note)
            addView(close)
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(webView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }

    /** Keeps the WebView on the ImmichFrame server; any other link opens outside the app. */
    private inner class AdminWebViewClient(private val server: Uri) : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url ?: return false
            if (isSameOrigin(url)) return false
            try {
                startActivity(Intent(Intent.ACTION_VIEW, url))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this@AdminActivity, "No app can open $url", Toast.LENGTH_LONG).show()
            }
            return true
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (request?.isForMainFrame == true) {
                Toast.makeText(
                    this@AdminActivity,
                    "Could not open the admin page: ${error?.description ?: "unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        private fun isSameOrigin(url: Uri): Boolean =
            url.scheme == server.scheme &&
                url.host.equals(server.host, ignoreCase = true) &&
                effectivePort(url) == effectivePort(server)

        private fun effectivePort(uri: Uri): Int = when {
            uri.port != -1 -> uri.port
            uri.scheme == "https" -> 443
            else -> 80
        }
    }
}
