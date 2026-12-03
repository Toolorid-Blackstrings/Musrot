package com.blackstrings

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.*
import java.util.zip.GZIPInputStream

class ServerService : Service() {

    private val processes = mutableListOf<Process>()
    @Volatile private var running = false

    private val servers = listOf(
        "server_3000.js" to 3000,
        "server_4000.js" to 4000,
        "server_4002.js" to 4002,
        "server_5001.js" to 5001,
        "server_7000.js" to 7000
    )

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try { startForegroundNotification() } catch (e: Exception) {}
    }

    private fun startForegroundNotification() {
        val channelId = "server_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "BlackStrings Servers", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("BlackStrings")
            .setContentText("Node servers running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        startForeground(1, notif)
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (!running) {
            running = true
            Thread { try { startAll() } catch (e: Exception) { e.printStackTrace() } }.start()
        }
        return START_STICKY
    }

    private fun copyAsset(name: String, out: File) {
        if (out.exists() && out.length() > 1000) return
        try {
            assets.open(name).use { input ->
                FileOutputStream(out).use { output -> input.copyTo(output) }
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun startAll() {
        val binDir = File(filesDir, "servers")
        if (!binDir.exists()) binDir.mkdirs()

        // 1. NODE - Termux build for Android
        val nodeFile = File(binDir, "node")
        copyAsset("node", nodeFile)
        try { Runtime.getRuntime().exec(arrayOf("chmod", "755", nodeFile.absolutePath)).waitFor() } catch (e: Exception) {}

        // 2. YT-DLP
        val ytdlpFile = File(binDir, "yt-dlp")
        copyAsset("yt-dlp", ytdlpFile)
        // Also try bin/yt-dlp fallback
        if (!ytdlpFile.exists() || ytdlpFile.length() < 1000) {
            try {
                assets.open("bin/yt-dlp").use { input ->
                    FileOutputStream(ytdlpFile).use { o -> input.copyTo(o) }
                }
            } catch (e: Exception) {}
        }
        try { Runtime.getRuntime().exec(arrayOf("chmod", "755", ytdlpFile.absolutePath)).waitFor() } catch (e: Exception) {}

        // 3. FFMPEG - optional
        val ffmpegFile = File(binDir, "ffmpeg")
        try {
            assets.open("bin/ffmpeg").use { input ->
                if (!ffmpegFile.exists() || ffmpegFile.length() < 1000) {
                    FileOutputStream(ffmpegFile).use { o -> input.copyTo(o) }
                }
            }
            Runtime.getRuntime().exec(arrayOf("chmod", "755", ffmpegFile.absolutePath)).waitFor()
        } catch (e: Exception) {}

        // 4. TERMUX LIBS - REQUIRED for Termux Node
        val libDir = File(binDir, "termux-lib")
        if (!libDir.exists()) libDir.mkdirs()
        try {
            val libs = assets.list("termux-lib") ?: emptyArray()
            for (lib in libs) {
                val out = File(libDir, lib)
                if (!out.exists() || out.length() == 0L) {
                    try {
                        assets.open("termux-lib/$lib").use { input ->
                            FileOutputStream(out).use { o -> input.copyTo(o) }
                        }
                    } catch (e: Exception) {}
                }
            }
        } catch (e: Exception) { e.printStackTrace() }

        // 5. NODE_MODULES / EXPRESS
        val nmDir = File(filesDir, "node_modules")
        val expressCheck = File(nmDir, "express/package.json")
        if (!expressCheck.exists()) {
            try {
                val tmp = File(filesDir, "node_modules.tar.gz")
                copyAsset("node_modules.tar.gz", tmp)
                if (tmp.exists() && tmp.length() > 1000) {
                    extractTarGz(tmp, filesDir)
                    tmp.delete()
                }
            } catch (e: Exception) { e.printStackTrace() }
        }

        android.util.Log.i("ServerService", "Node=${nodeFile.exists()} size=${nodeFile.length()} ytdlp=${ytdlpFile.exists()} express=${expressCheck.exists()} libs=${libDir.listFiles()?.size}")

        // 6. RUN ALL 5 SERVERS - NO CHANGE TO SERVER CODE
        for ((jsName, port) in servers) {
            try {
                var jsFile = File(filesDir, jsName)
                // FALLBACK: copy from assets if Worker didn't download
                if (!jsFile.exists() || jsFile.length() == 0L) {
                    try {
                        assets.open(jsName).use { input ->
                            FileOutputStream(jsFile).use { out -> input.copyTo(out) }
                        }
                        android.util.Log.i("ServerService", "Copied $jsName from assets fallback")
                    } catch (e: Exception) {
                        android.util.Log.e("ServerService", "MISSING $jsName in filesDir AND assets, skip $port")
                        continue
                    }
                }
                val pb = ProcessBuilder(nodeFile.absolutePath, jsFile.absolutePath)
                pb.directory(filesDir)
                pb.environment()["PORT"] = port.toString()
                pb.environment()["NODE_ENV"] = "production"
                pb.environment()["PATH"] = binDir.absolutePath + ":/system/bin:/vendor/bin:/system/xbin"
                pb.environment()["LD_LIBRARY_PATH"] = libDir.absolutePath + ":" + binDir.absolutePath
                pb.redirectErrorStream(true)
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(File(binDir, "$jsName.log")))
                val proc = pb.start()
                synchronized(processes) { processes.add(proc) }
                android.util.Log.i("ServerService", "STARTED $jsName on $port")
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun extractTarGz(tarGz: File, dest: File) {
        GZIPInputStream(FileInputStream(tarGz)).use { gz ->
            val buf = ByteArray(512)
            while (true) {
                var read = 0
                while (read < 512) {
                    val r = gz.read(buf, read, 512 - read)
                    if (r == -1) return
                    read += r
                }
                if (buf.all { it == 0.toByte() }) break
                val name = String(buf, 0, 100).trimEnd('\u0000')
                val prefix = String(buf, 345, 155).trimEnd('\u0000')
                val fullName = if (prefix.isNotEmpty()) "$prefix/$name" else name
                val sizeStr = String(buf, 124, 12).trimEnd('\u0000').trim()
                val size = if (sizeStr.isEmpty()) 0L else sizeStr.toLong(8)
                val type = buf[156]
                val outFile = File(dest, fullName)
                if (type == '5'.code.toByte()) { outFile.mkdirs(); continue }
                if (type == '0'.code.toByte() || type == 0.toByte()) {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { out ->
                        var remaining = size
                        val data = ByteArray(8192)
                        while (remaining > 0) {
                            val toRead = minOf(data.size.toLong(), remaining).toInt()
                            val n = gz.read(data, 0, toRead)
                            if (n == -1) break
                            out.write(data, 0, n)
                            remaining -= n
                        }
                        val pad = (512 - (size % 512)) % 512
                        if (pad > 0) gz.skip(pad)
                    }
                } else {
                    var remaining = size + (512 - (size % 512)) % 512
                    while (remaining > 0) {
                        val skipped = gz.skip(remaining)
                        if (skipped <= 0) break
                        remaining -= skipped
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        running = false
        synchronized(processes) {
            for (p in processes) { try { p.destroy() } catch (e: Exception) {} }
            processes.clear()
        }
        super.onDestroy()
    }
}