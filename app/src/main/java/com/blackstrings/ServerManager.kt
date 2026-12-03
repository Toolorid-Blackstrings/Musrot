package com.blackstrings
import android.content.Context
import android.util.Log
data class ServerConfig(val name: String, val port: Int, val file: String)
object ServerManager {
  val servers = listOf(
    ServerConfig("MAIN-3000", 3000, "server_3000.js"),
    ServerConfig("SPOTIFY-4000", 4000, "server_4000.js"),
    ServerConfig("SUGGEST-4002", 4002, "server_4002.js"),
    ServerConfig("YTSEARCH-5001", 5001, "server_5001.js"),
    ServerConfig("DOWNLOAD-7000", 7000, "server_7000.js")
  )
  fun startAll(ctx: Context) {
    for (s in servers) {
      Thread {
        try { NodeRunner.run(ctx, s.file, s.port); Log.d("BLACKSTRINGS", s.name + " ON " + s.port) }
        catch (e: Exception) { try { Thread.sleep(2000); NodeRunner.run(ctx, s.file, s.port) } catch (_: Exception) {} }
      }.start()
    }
  }
  fun restartOne(ctx: Context, file: String, port: Int) {
    Thread { try { NodeRunner.restart(ctx, file, port) } catch (_: Exception) {} }.start()
  }
}
