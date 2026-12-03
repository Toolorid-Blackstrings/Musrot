package com.blackstrings
import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.work.*
import java.io.File
import java.util.concurrent.TimeUnit
class MainActivity : AppCompatActivity() {
  lateinit var webView: WebView
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ServerManager.startAll(this)
    startService(Intent(this, MusicService::class.java))
    val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).build()
    WorkManager.getInstance(this).enqueueUniquePeriodicWork("updateCheck", ExistingPeriodicWorkPolicy.KEEP, req)
    webView = WebView(this)
    webView.settings.javaScriptEnabled = true
    webView.settings.domStorageEnabled = true
    webView.settings.allowFileAccess = true
    webView.settings.mediaPlaybackRequiresUserGesture = false
    webView.webViewClient = WebViewClient()
    webView.addJavascriptInterface(MusicBridge(this), "Android")
    webView.addJavascriptInterface(AppBridge(this), "App")
    setContentView(webView)
    // YOUR HTMLs - If updated HTML in storage, load that, else assets
    val updatedIndex = File(filesDir, "html/index.html")
    if (updatedIndex.exists() && updatedIndex.length() > 0) {
      webView.loadUrl("file://" + updatedIndex.absolutePath)
    } else {
      webView.loadUrl("file:///android_asset/index.html")
    }
  }
  override fun onBackPressed() { if(::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed() }
}
