package com.blackstrings
import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.io.File
import java.net.URL
class UpdateWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
  override fun doWork(): Result {
    try {
      val base = "https://raw.githubusercontent.com/Toolorid-Blackstrings/Musrot/main/app/src/main/assets/"
      val latest = JSONObject(URL(base + "versions.json").readText())
      val prefs = applicationContext.getSharedPreferences("ver", Context.MODE_PRIVATE)

      // A. SERVERS - Only changed server restarts, others keep running
      val servers = mapOf("server_3000" to 3000, "server_4000" to 4000, "server_4002" to 4002, "server_5001" to 5001, "server_7000" to 7000)
      for ((key, port) in servers) {
        val local = prefs.getInt(key, 1)
        val remote = latest.optInt(key, 1)
        if (remote > local) {
          val out = File(applicationContext.filesDir, "$key.js")
          out.outputStream().use { URL(base + "$key.js").openStream().copyTo(it) }
          ServerManager.restartOne(applicationContext, "$key.js", port)
          prefs.edit().putInt(key, remote).apply()
        }
      }

      // B. YOUR HTMLs / UI - Only changed HTML, no restart needed
      val htmls = listOf("index", "search", "player", "setting")
      val htmlDir = File(applicationContext.filesDir, "html")
      if (!htmlDir.exists()) htmlDir.mkdirs()
      for (name in htmls) {
        val key = "html_$name"
        val local = prefs.getInt(key, 1)
        val remote = latest.optInt(key, 1)
        if (remote > local) {
          val out = File(htmlDir, "$name.html")
          out.outputStream().use { URL(base + "$name.html").openStream().copyTo(it) }
          prefs.edit().putInt(key, remote).apply()
        }
      }
    } catch (e: Exception) {}
    return Result.success()
  }
} 
