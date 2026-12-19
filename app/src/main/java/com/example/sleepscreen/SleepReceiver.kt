package com.example.sleepscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * KompaktOS tells this app when to send a picture: when the user picks it, each time the phone
 * is unlocked, and when the sleep screen changes (Picture.send checks it is still picked).
 */
class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val done = goAsync()
        Thread {
            try {
                Picture.send(app)
            } finally {
                done.finish()
            }
        }.start()
    }
}
