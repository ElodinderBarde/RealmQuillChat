package ch.elodin.realmquill.chat.framework.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** Starts the service only from a visible activity: Android 12+ refuses a start from the background. */
class ConnectionServiceControl(private val context: Context) {

    fun start() {
        ContextCompat.startForegroundService(context, intent())
    }

    fun stop() {
        context.stopService(intent())
    }

    private fun intent() = Intent(context, ChatConnectionService::class.java)
}
