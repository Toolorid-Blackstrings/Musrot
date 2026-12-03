package com.blackstrings
import android.app.*
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.MediaItem
class MusicService : Service() {
  var player: ExoPlayer? = null
  override fun onBind(i: Intent?): IBinder? = null
  override fun onCreate() { super.onCreate(); player = ExoPlayer.Builder(this).build() }
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val ch = NotificationChannel("music", "Music", NotificationManager.IMPORTANCE_LOW)
    (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
    val title = intent?.getStringExtra("title") ?: "BlackStrings"
    val notif = NotificationCompat.Builder(this, "music").setContentTitle("BlackStrings").setContentText(title).setSmallIcon(android.R.drawable.ic_media_play).build()
    startForeground(1, notif)
    val url = intent?.getStringExtra("url")
    when (intent?.getStringExtra("action")) {
      "pause" -> player?.pause()
      "resume" -> player?.play()
      "stop" -> { player?.stop(); stopSelf() }
      else -> { if (!url.isNullOrEmpty()) { player?.setMediaItem(MediaItem.fromUri(url)); player?.prepare(); player?.play() } }
    }
    return START_STICKY
  }
  override fun onDestroy() { player?.release(); super.onDestroy() }
}
class MusicBridge(val ctx: android.content.Context) {
  @android.webkit.JavascriptInterface fun playMusic(url: String, title: String) {
    val i = Intent(ctx, MusicService::class.java); i.putExtra("url", url); i.putExtra("title", title); ctx.startService(i)
  }
  @android.webkit.JavascriptInterface fun pauseMusic() { val i = Intent(ctx, MusicService::class.java); i.putExtra("action", "pause"); ctx.startService(i) }
  @android.webkit.JavascriptInterface fun resumeMusic() { val i = Intent(ctx, MusicService::class.java); i.putExtra("action", "resume"); ctx.startService(i) }
  @android.webkit.JavascriptInterface fun stopMusic() { val i = Intent(ctx, MusicService::class.java); i.putExtra("action", "stop"); ctx.startService(i) }
}
class AppBridge(val ctx: android.content.Context) {
  @android.webkit.JavascriptInterface fun openUrl(url: String) {
    val i = Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i)
  }
}
