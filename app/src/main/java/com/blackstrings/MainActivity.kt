package com.blackstrings

import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.webViewClient = WebViewClient()
        try {
            webView.addJavascriptInterface(MusicBridge(this), "Android")
            webView.addJavascriptInterface(AppBridge(this), "App")
        } catch (e: Exception) {
            e.printStackTrace()
        }
        setContentView(webView)

        // Load HTML - updated file first, else asset
        try {
            val updatedIndex = File(filesDir, "html/index.html")
            if (updatedIndex.exists() && updatedIndex.length() > 0) {
                webView.loadUrl("file://" + updatedIndex.absolutePath)
            } else {
                webView.loadUrl("file:///android_asset/index.html")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            webView.loadUrl("file:///android_asset/index.html")
        }

        try { ServerManager.init(this) } catch (e: Exception) { e.printStackTrace() }
        try { ServerManager.startAll(this) } catch (e: Exception) { e.printStackTrace() }

        try {
            val musicIntent = Intent(this, MusicService::class.java)
            ContextCompat.startForegroundService(this, musicIntent)
        } catch (e: Exception) {
            e.printStackTrace()
            try { startService(Intent(this, MusicService::class.java)) } catch (e2: Exception) { e2.printStackTrace() }
        }

        // Periodic backup check - REPLACE, not KEEP
        try {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "updateCheck",
                ExistingPeriodicWorkPolicy.REPLACE,
                req
            )
        } catch (e: Exception) { e.printStackTrace() }

        // Instant direct check - runs NOW, no WorkManager wait
        Thread { checkUpdateDirect() }.start()
    }

    private fun checkUpdateDirect() {
        try {
            val ts = System.currentTimeMillis()
            val base = "https://raw.githubusercontent.com/Toolorid-Blackstrings/Musrot/main/app/src/main/assets/"
            val conn = URL(base + "versions.json?t=$ts").openConnection() as HttpURLConnection
            conn.setRequestProperty("Cache-Control", "no-cache")
            conn.setRequestProperty("Pragma", "no-cache")
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            val jsonText = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            val latest = JSONObject(jsonText)
            val prefs = getSharedPreferences("ver", MODE_PRIVATE)

            val htmlDir = File(filesDir, "html")
            if (!htmlDir.exists()) htmlDir.mkdirs()
            var indexUpdated = false

            val htmls = listOf("index", "search", "player", "setting")
            for (name in htmls) {
                val key = "html_$name"
                val local = prefs.getInt(key, 1)
                val remote = latest.optInt(key, 1)
                if (remote > local) {
                    val out = File(htmlDir, "$name.html")
                    val c2 = URL(base + "$name.html?t=$ts").openConnection() as HttpURLConnection
                    c2.setRequestProperty("Cache-Control", "no-cache")
                    c2.connectTimeout = 15000
                    c2.readTimeout = 15000
                    c2.inputStream.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                    c2.disconnect()
                    if (out.exists() && out.length() > 0) {
                        prefs.edit().putInt(key, remote).apply()
                        if (name == "index") indexUpdated = true
                    }
                }
            }

            // Servers also - same direct method
            val servers = mapOf("server_3000" to 3000, "server_4000" to 4000, "server_4002" to 4002, "server_5001" to 5001, "server_7000" to 7000)
            for ((key, port) in servers) {
                val local = prefs.getInt(key, 1)
                val remote = latest.optInt(key, 1)
                if (remote > local) {
                    val out = File(filesDir, "$key.js")
                    val c3 = URL(base + "$key.js?t=$ts").openConnection() as HttpURLConnection
                    c3.setRequestProperty("Cache-Control", "no-cache")
                    c3.inputStream.use { input -> out.outputStream().use { output -> input.copyTo(output) } }
                    c3.disconnect()
                    prefs.edit().putInt(key, remote).apply()
                    ServerManager.restartOne(applicationContext, "$key.js", port)
                }
            }

            if (indexUpdated) {
                runOnUiThread {
                    try {
                        val f = File(filesDir, "html/index.html")
                        if (f.exists() && f.length() > 0) {
                            webView.loadUrl("file://" + f.absolutePath)
                        }
                    } catch (e: Exception) { e.printStackTrace() }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        try { if (::webView.isInitialized) webView.destroy() } catch (e: Exception) {}
        super.onDestroy()
    }
}