package com.example.sleepscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * KompaktOS's two signals: this app was picked as the sleep screen (send a picture now),
 * and the phone was unlocked (send a fresh one for the next lock).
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
