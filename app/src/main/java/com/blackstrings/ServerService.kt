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
import java.net.URL
import java.util.zip.GZIPInputStream

class ServerService : Service() {

    private val processes = mutableListOf<Process>()
    @Volatile private var running = false

    // Your real servers - no change
    private val servers = listOf(
        "server_3000.js" to 3000,
        "server_4000.js" to 4000,
        "server_4002.js" to 4002,
        "server_5001.js" to 5001,
        "server_7000.js" to 7000
    )

    // Node for Android ARM64 - works on all new phones
    private val NODE_URL = "https://nodejs.org/dist/v20.11.0/node-v20.11.0-linux-arm64.tar.gz"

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
            .setContentText("Starting Node servers...")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        startForeground(1, notif)
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (!running) {
            running = true
            Thread { try { startAllNodeServers() } catch (e: Exception) { e.printStackTrace() } }.start()
        }
        return START_STICKY
    }

    private fun startAllNodeServers() {
        val dir = File(filesDir, "servers")
        if (!dir.exists()) dir.mkdirs()
        val nodeFile = File(dir, "node")

        // STEP 1 - Download Node if not there (only first time)
        if (!nodeFile.exists() || nodeFile.length() < 1000000) {
            try {
                android.util.Log.i("ServerService", "Downloading Node...")
                val tmpGz = File(dir, "node.tar.gz")
                URL(NODE_URL).openStream().use { input ->
                    FileOutputStream(tmpGz).use { out -> input.copyTo(out) }
                }
                // Extract only bin/node from tar.gz
                extractNodeBinary(tmpGz, nodeFile)
                tmpGz.delete()
                Runtime.getRuntime().exec(arrayOf("chmod", "755", nodeFile.absolutePath)).waitFor()
                android.util.Log.i("ServerService", "Node ready: ${nodeFile.length()}")
            } catch (e: Exception) {
                e.printStackTrace()
                android.util.Log.e("ServerService", "Node download failed: ${e.message}")
                return
            }
        }

        // STEP 2 - Run all 5 real servers
        for ((jsName, port) in servers) {
            try {
                // Your server files come from UpdateWorker -> files/html/
                // Fallback to files/servers/ if you put them there
                val fromUpdate = File(filesDir, "html/$jsName")
                val jsFile = File(dir, jsName)
                if (fromUpdate.exists()) fromUpdate.copyTo(jsFile, overwrite = true)
                if (!jsFile.exists()) {
                    android.util.Log.e("ServerService", "Missing $jsName, skip $port")
                    continue
                }

                val pb = ProcessBuilder(nodeFile.absolutePath, jsFile.absolutePath)
                pb.directory(dir)
                pb.environment()["PORT"] = port.toString()
                pb.environment()["NODE_ENV"] = "production"
                pb.redirectErrorStream(true)
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(File(dir, "$jsName.log")))
                val proc = pb.start()
                synchronized(processes) { processes.add(proc) }
                android.util.Log.i("ServerService", "Node $jsName on $port started")
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    // Simple TAR.GZ extractor - only extracts bin/node
    private fun extractNodeBinary(tarGz: File, outNode: File) {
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
                val sizeStr = String(buf, 124, 12).trimEnd('\u0000').trim()
                val size = if (sizeStr.isEmpty()) 0L else sizeStr.toLong(8)
                val type = buf[156]
                if (type == '0'.code.toByte() || type == 0.toByte()) {
                    if (name.endsWith("bin/node")) {
                        FileOutputStream(outNode).use { out ->
                            var remaining = size
                            val data = ByteArray(8192)
                            while (remaining > 0) {
                                val toRead = minOf(data.size.toLong(), remaining).toInt()
                                val n = gz.read(data, 0, toRead)
                                if (n == -1) break
                                out.write(data, 0, n)
                                remaining -= n
                            }
                            // skip padding to 512
                            val pad = (512 - (size % 512)) % 512
                            if (pad > 0) gz.skip(pad)
                        }
                        return
                    } else {
                        // skip file data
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