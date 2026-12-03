package com.blackstrings
import android.content.Context
import java.io.File
object NodeRunner {
  fun copyAssetsOnce(ctx: Context) {
    val dir = ctx.filesDir
    val binDir = File(dir, "bin"); if (!binDir.exists()) binDir.mkdirs()
    val dlDir = File("/sdcard/Download/BlackStrings"); if (!dlDir.exists()) dlDir.mkdirs()
    fun copy(name: String, out: File) {
      if (out.exists() && out.length() > 0) return
      try { ctx.assets.open(name).use { inp -> out.outputStream().use { inp.copyTo(it) } } } catch (_: Exception) {}
    }
    copy("bin/yt-dlp", File(binDir, "yt-dlp"))
    copy("bin/ffmpeg", File(binDir, "ffmpeg"))
    try { Runtime.getRuntime().exec(arrayOf("chmod", "+x", File(binDir, "yt-dlp").absolutePath)) } catch (_: Exception) {}
    for (f in listOf("server_3000.js","server_4000.js","server_4002.js","server_5001.js","server_7000.js")) {
      copy(f, File(dir, f))
    }
    copyHtmlOnce(ctx)
  }
  // YOUR HTMLs - Copy once, never overwrite updated HTML
  fun copyHtmlOnce(ctx: Context) {
    val htmlDir = File(ctx.filesDir, "html")
    if (!htmlDir.exists()) htmlDir.mkdirs()
    for (name in listOf("index", "search", "player", "setting")) {
      val out = File(htmlDir, "$name.html")
      if (out.exists() && out.length() > 0) continue
      try { ctx.assets.open("$name.html").use { inp -> out.outputStream().use { inp.copyTo(it) } } } catch (_: Exception) {}
    }
  }
  fun run(ctx: Context, file: String, port: Int) {
    copyAssetsOnce(ctx)
    val f = File(ctx.filesDir, file)
    android.util.Log.d("NodeRunner", "START $file on $port at ${f.absolutePath} - YTDLP at ${File(ctx.filesDir, "bin/yt-dlp").absolutePath}")
    // NodeMobile / LiquidCore: Node.start(f.absolutePath) with env YTDLP, DL_DIR
  }
  fun restart(ctx: Context, file: String, port: Int) {
    val f = File(ctx.filesDir, file)
    try { ctx.assets.open(file).use { inp -> f.outputStream().use { inp.copyTo(it) } } } catch (_: Exception) {}
    run(ctx, file, port)
  }
}
