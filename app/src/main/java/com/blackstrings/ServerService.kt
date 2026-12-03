package com.blackstrings
import android.app.Service
import android.content.Intent
import android.os.IBinder
class ServerService : Service() {
  override fun onBind(i: Intent?): IBinder? = null
  override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
    ServerManager.startAll(this); return START_STICKY
  }
}
