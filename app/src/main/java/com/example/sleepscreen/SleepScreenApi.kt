package com.example.sleepscreen

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

/**
 * KompaktOS's sleep screen API. Copy this file into your own app as it is.
 *
 * The user picks the sleep screen in Kompakt Sleep (Kompakt, Display, Sleep screen). Only the
 * app picked there may send pictures; for any other, [push] throws a SecurityException.
 * Call these off the main thread.
 */
object SleepScreenApi {
    private val IMAGE: Uri = Uri.parse("content://com.kompakt.sleepscreen/image")

    /** The panel: draw your picture at exactly this size, portrait. */
    const val WIDTH = 480
    const val HEIGHT = 800

    /** Whether the user picked this app as the sleep screen. */
    fun isSelected(c: Context): Boolean = try {
        c.contentResolver.query(IMAGE, null, null, null, null)?.use {
            it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow("selected")) == 1
        } ?: false
    } catch (t: Throwable) {
        false    // not KompaktOS, or a version without the API
    }

    /**
     * Sends a picture. It is painted at once if the phone sleeps, else at the next lock.
     * While the phone sleeps, at most one picture a minute is taken; a newer one replaces
     * the one waiting.
     */
    fun push(c: Context, picture: Bitmap) {
        c.contentResolver.openOutputStream(IMAGE, "w")!!.use {
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
