package com.blackstrings

import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.*
import java.io.File
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. WebView FIRST, so app always opens even if service fails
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

        // 2. Load HTML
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

        // 3. Services LAST, all in try-catch, never crash app
        try {
            ServerManager.init(this)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            ServerManager.startAll(this)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            val musicIntent = Intent(this, MusicService::class.java)
            ContextCompat.startForegroundService(this, musicIntent)
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback for old phones
            try {
                startService(Intent(this, MusicService::class.java))
            } catch (e2: Exception) {
                e2.printStackTrace()
            }
        }

        try {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "updateCheck",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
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
        try {
            if (::webView.isInitialized) {
                webView.destroy()
            }
        } catch (e: Exception) {
        }
        super.onDestroy()
    }
}