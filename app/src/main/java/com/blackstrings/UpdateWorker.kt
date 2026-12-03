package com.blackstrings

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class UpdateWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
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
            val prefs = applicationContext.getSharedPreferences("ver", Context.MODE_PRIVATE)

            // A. SERVERS
            val servers = mapOf("server_3000" to 3000, "server_4000" to 4000, "server_4002" to 4002, "server_5001" to 5001, "server_7000" to 7000)
            for ((key, port) in servers) {
                val local = prefs.getInt(key, 1)
                val remote = latest.optInt(key, 1)
                if (remote > local) {
                    val out = File(applicationContext.filesDir, "$key.js")
                    val c = URL(base + "$key.js?t=$ts").openConnection() as HttpURLConnection
                    c.setRequestProperty("Cache-Control", "no-cache")
                    c.inputStream.use { input -> out.outputStream().use { output -> input.copyTo(output) } }
                    c.disconnect()
                    if (out.exists() && out.length() > 0) {
                        prefs.edit().putInt(key, remote).apply()
                        ServerManager.restartOne(applicationContext, "$key.js", port)
                    }
                }
            }

            // B. HTMLs
            val htmls = listOf("index", "search", "player", "setting")
            val htmlDir = File(applicationContext.filesDir, "html")
            if (!htmlDir.exists()) htmlDir.mkdirs()
            for (name in htmls) {
                val key = "html_$name"
                val local = prefs.getInt(key, 1)
                val remote = latest.optInt(key, 1)
                if (remote > local) {
                    val out = File(htmlDir, "$name.html")
                    val c = URL(base + "$name.html?t=$ts").openConnection() as HttpURLConnection
                    c.setRequestProperty("Cache-Control", "no-cache")
                    c.inputStream.use { input -> out.outputStream().use { output -> input.copyTo(output) } }
                    c.disconnect()
                    if (out.exists() && out.length() > 0) {
                        prefs.edit().putInt(key, remote).apply()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return Result.success()
    }
}