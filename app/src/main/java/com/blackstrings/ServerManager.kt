package com.blackstrings

import android.content.Context
import android.content.SharedPreferences

object ServerManager {

    private const val PREFS_NAME = "server_prefs"
    private const val KEY_SERVER_URL = "server_url"

    // Default server, change this to your real server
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

    fun setServerUrl(context: Context, url: String) {
        serverUrl = url
        val prefs: SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SERVER_URL, url).apply()
    }

    fun getCurrentServer(): String {
        return serverUrl
    }
}