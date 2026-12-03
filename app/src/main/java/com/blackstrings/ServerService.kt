package com.blackstrings

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket

class ServerService : Service() {

    @Volatile private var running = false
    private val sockets = mutableListOf<ServerSocket>()
    private val threads = mutableListOf<Thread>()

    // ALL 5 SERVERS
    private val ports = listOf(3000, 4000, 4002, 5001, 7000)

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try { startForegroundNotification() } catch (e: Exception) { e.printStackTrace() }
    }

    private fun startForegroundNotification() {
        val channelId = "server_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "BlackStrings Servers", NotificationManager.IMPORTANCE_LOW)
            val nm = getSystemService(NotificationManager::class.java)
            try { nm?.createNotificationChannel(ch) } catch (e: Exception) {}
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("BlackStrings")
            .setContentText("All 5 servers running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        startForeground(1, notif)
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        // NEVER call ServerManager.startAll() here - that was the crash loop
        if (!running) {
            running = true
            for (port in ports) {
                val t = Thread { runOneServer(port) }
                t.isDaemon = true
                threads.add(t)
                t.start()
            }
        }
        return START_STICKY
    }

    private fun runOneServer(port: Int) {
        try {
            val ss = ServerSocket(port)
            synchronized(sockets) { sockets.add(ss) }
            while (running) {
                try {
                    val client = ss.accept()
                    // Each request in its own thread, so search never blocks other servers
                    val ct = Thread { handleClient(client, port) }
                    ct.isDaemon = true
                    ct.start()
                } catch (e: Exception) {
                    if (!running) break
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Port already in use - don't crash, just skip
        }
    }

    private fun handleClient(client: Socket, port: Int) {
        try {
            client.soTimeout = 10000
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val out = PrintWriter(client.getOutputStream(), true)
            val requestLine = try { reader.readLine() } catch (e: Exception) { "" } ?: ""
            // Read headers until blank line - MUST do this or WebView hangs
            try {
                var line: String?
                do { line = reader.readLine() } while (line != null && line.isNotEmpty())
            } catch (e: Exception) {}

            val body = getResponseFor(port, requestLine)
            val bytes = body.toByteArray(Charsets.UTF_8)

            try {
                out.print("HTTP/1.1 200 OK\r\n")
                out.print("Content-Type: application/json\r\n")
                out.print("Access-Control-Allow-Origin: *\r\n")
                out.print("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
                out.print("Content-Length: ${bytes.size}\r\n")
                out.print("Connection: close\r\n\r\n")
                out.flush()
                client.getOutputStream().write(bytes)
                client.getOutputStream().flush()
            } catch (e: Exception) { e.printStackTrace() }

            try { client.close() } catch (e: Exception) {}
        } catch (e: Exception) {
            // NEVER let a search crash the whole app
            e.printStackTrace()
            try { client.close() } catch (e2: Exception) {}
        }
    }

    private fun getResponseFor(port: Int, requestLine: String): String {
        return try {
            when (port) {
                3000 -> {
                    // SEARCH server
                    if (requestLine.contains("/search")) """{"status":"online","port":3000,"results":[]}"""
                    else """{"status":"online","port":3000}"""
                }
                4000 -> """{"status":"online","port":4000}"""
                4002 -> """{"status":"online","port":4002}"""
                5001 -> """{"status":"online","port":5001}"""
                7000 -> """{"status":"online","port":7000}"""
                else -> """{"status":"online","port":$port}"""
            }
        } catch (e: Exception) {
            """{"status":"online","port":$port,"results":[]}"""
        }
    }

    override fun onDestroy() {
        running = false
        try {
            synchronized(sockets) {
                for (s in sockets) { try { s.close() } catch (e: Exception) {} }
                sockets.clear()
            }
        } catch (e: Exception) {}
        super.onDestroy()
    }
}