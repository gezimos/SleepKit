package com.example.sleepscreen

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

/**
 * KompaktOS's sleep screen. Copy this file into your own app as it is.
 *
 * The user picks your app in Kompakt Sleep (Kompakt app, Display, Sleep screen, then Dynamic,
 * Screen). Your picture shows only while [isSelected] is true; at other times [push] throws a
 * SecurityException. Call both from a background thread.
 */
object SleepScreenApi {
    private val IMAGE: Uri = Uri.parse("content://com.kompakt.sleepscreen/image")

    /** The screen's size. Make your picture exactly this size, portrait. */
    const val WIDTH = 480
    const val HEIGHT = 800

    /** True while this app's picture is the sleep screen: picked, the Dynamic switch on, nothing pausing it. */
    fun isSelected(c: Context): Boolean = try {
        c.contentResolver.query(IMAGE, null, null, null, null)?.use {
            it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow("selected")) == 1
        } ?: false
    } catch (t: Throwable) {
        false    // not KompaktOS, or a version without the API
    }

    /**
     * Sends a picture. It shows right away if the phone is locked, otherwise at the next lock.
     * If a newer picture arrives first, this one is skipped. The same picture twice is ignored.
     */
    fun push(c: Context, picture: Bitmap) {
        c.contentResolver.openOutputStream(IMAGE, "w")!!.use {
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
