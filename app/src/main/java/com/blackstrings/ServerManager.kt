package com.blackstrings

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

object ServerManager {

    private const val PREFS_NAME = "server_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private var serverUrl: String = "https://your-server.com"
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        serverUrl = prefs.getString(KEY_SERVER_URL, serverUrl) ?: serverUrl
    }

    fun getServerUrl(): String = serverUrl
    fun getBaseUrl(): String = serverUrl
    fun getCurrentServer(): String = serverUrl

    fun setServerUrl(context: Context, url: String) {
        serverUrl = url
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SERVER_URL, url).apply()
    }

    fun startAll(context: Context) {
        appContext = context.applicationContext
        try {
            val intent = Intent(context, ServerService::class.java)
            context.startService(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        try {
            val request = OneTimeWorkRequestBuilder<UpdateWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun startAll() {
        appContext?.let { startAll(it) }
    }

    private fun doRestart(context: Context?) {
        val ctx = context ?: appContext ?: return
        try {
            ctx.stopService(Intent(ctx, ServerService::class.java))
        } catch (e: Exception) {
        }
        startAll(ctx)
    }

    // --- restartOne : all overloads ---

    fun restartOne() {
        doRestart(null)
    }

    fun restartOne(context: Context?) {
        doRestart(context)
    }

    fun restartOne(name: String) {
        doRestart(null)
    }

    fun restartOne(id: Int) {
        doRestart(null)
    }

    fun restartOne(context: Context?, name: String) {
        doRestart(context)
    }

    fun restartOne(context: Context?, id: Int) {
        doRestart(context)
    }

    fun restartOne(context: Context?, name: String, code: Int) {
        doRestart(context)
    }

    fun restartOne(context: Context?, name: String, force: Boolean) {
        doRestart(context)
    }

    fun restartOne(context: Context?, id: Int, code: Int) {
        doRestart(context)
    }

    fun stopAll(context: Context) {
        try {
            context.stopService(Intent(context, ServerService::class.java))
        } catch (e: Exception) {
        }
    }
} 