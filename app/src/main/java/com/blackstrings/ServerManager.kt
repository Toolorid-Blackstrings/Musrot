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

    fun init(context: Context) {
        val prefs: SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        serverUrl = prefs.getString(KEY_SERVER_URL, serverUrl) ?: serverUrl
    }

    fun getServerUrl(): String {
        return serverUrl
    }

    fun getBaseUrl(): String {
        return serverUrl
    }

    fun getCurrentServer(): String {
        return serverUrl
    }

    fun setServerUrl(context: Context, url: String) {
        serverUrl = url
        val prefs: SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SERVER_URL, url).apply()
    }

    // Called from MainActivity and ServerService
    fun startAll(context: Context) {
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

    // Called from UpdateWorker
    fun restartOne(context: Context) {
        try {
            val stopIntent = Intent(context, ServerService::class.java)
            context.stopService(stopIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        startAll(context)
    }

    // Overload if UpdateWorker passes a name/id
    fun restartOne(context: Context, name: String) {
        restartOne(context)
    }

    fun stopAll(context: Context) {
        try {
            val intent = Intent(context, ServerService::class.java)
            context.stopService(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}