package com.blackstrings

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL

class UpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val prefs = applicationContext.getSharedPreferences("versions", Context.MODE_PRIVATE)
            // versions.json from assets OR from GitHub - use GitHub latest
            val versionsUrl = "https://raw.githubusercontent.com/Toolorid-Blackstrings/Musrot/main/app/src/main/assets/versions.json"
            val versionsText = try { URL(versionsUrl).readText() } catch (e: Exception) { "{}" }
            val latest = org.json.JSONObject(versionsText)

            val files = listOf(
                "server_3000.js", "server_4000.js", "server_4002.js", "server_5001.js", "server_7000.js",
                "index.html", "player.html", "search.html", "setting.html"
            )
            // Map html keys if your versions.json uses html_ prefix
            for (fileName in files) {
                val key = when (fileName) {
                    "server_3000.js" -> "server_3000"
                    "server_4000.js" -> "server_4000"
                    "server_4002.js" -> "server_4002"
                    "server_5001.js" -> "server_5001"
                    "server_7000.js" -> "server_7000"
                    "index.html" -> "html_index"
                    "player.html" -> "html_player"
                    "search.html" -> "html_search"
                    "setting.html" -> "html_setting"
                    else -> fileName
                }
                val local = prefs.getInt(key, 1)
                val remote = latest.optInt(key, 1)
                val outFile = File(applicationContext.filesDir, fileName)
                // FIX: download if remote > local OR file missing
                if (remote > local || !outFile.exists() || outFile.length() == 0L) {
                    try {
                        val url = "https://raw.githubusercontent.com/Toolorid-Blackstrings/Musrot/main/app/src/main/assets/$fileName"
                        URL(url).openStream().use { input ->
                            FileOutputStream(outFile).use { out -> input.copyTo(out) }
                        }
                        prefs.edit().putInt(key, remote).apply()
                    } catch (e: Exception) { e.printStackTrace() }
                }
            }
            Result.success()
        } catch (e: Exception) { e.printStackTrace(); Result.retry() }
    }
}