package com.example.sleepscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.Log
import java.util.Date

/** The picture this app makes, and its settings. Change it to make your own. */
object Picture {
    private const val PREFS = "picture"
    private const val KEY_TEXT = "text"
    private const val KEY_DATE = "date"
    private const val KEY_SIZE = "size"
    private const val KEY_POSITION = "position"

    /** The choices of the Size and Position settings, as their sheets list them. */
    val SIZES = listOf("Small", "Medium", "Large")
    val POSITIONS = listOf("Top", "Middle", "Bottom")

    private val TEXT_PX = listOf(48f, 64f, 88f)
    private val CENTRE_Y = listOf(220f, 400f, 580f)

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun text(c: Context): String = prefs(c).getString(KEY_TEXT, null) ?: c.getString(R.string.default_text)
    fun setText(c: Context, text: String) = prefs(c).edit().putString(KEY_TEXT, text).apply()

    fun showDate(c: Context): Boolean = prefs(c).getBoolean(KEY_DATE, true)
    fun setShowDate(c: Context, on: Boolean) = prefs(c).edit().putBoolean(KEY_DATE, on).apply()

    /** An index into [SIZES]. */
    fun size(c: Context): Int = prefs(c).getInt(KEY_SIZE, 1).coerceIn(SIZES.indices)
    fun setSize(c: Context, i: Int) = prefs(c).edit().putInt(KEY_SIZE, i).apply()

    /** An index into [POSITIONS]. */
    fun position(c: Context): Int = prefs(c).getInt(KEY_POSITION, 1).coerceIn(POSITIONS.indices)
    fun setPosition(c: Context, i: Int) = prefs(c).edit().putInt(KEY_POSITION, i).apply()

    fun draw(c: Context): Bitmap {
        val bitmap = Bitmap.createBitmap(SleepScreenApi.WIDTH, SleepScreenApi.HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // E-ink: black on white. Greys between about #55 and #AA show as a dot pattern.
        canvas.drawColor(Color.WHITE)
        val cx = SleepScreenApi.WIDTH / 2f
        val cy = CENTRE_Y[position(c)]

        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = TEXT_PX[size(c)]
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val small = Paint(big).apply {
            textSize = 30f
            typeface = Typeface.DEFAULT
        }

        canvas.drawText(text(c), cx, cy, big)
        if (showDate(c)) {
            canvas.drawText(DateFormat.format("EEEE, d MMMM", Date()).toString(), cx, cy + 70f, small)
        }
        return bitmap
    }

    /** Makes the picture and sends it, if this app is the sleep screen. From a background thread. */
    fun send(c: Context) {
        if (!SleepScreenApi.isSelected(c)) return
        try {
            SleepScreenApi.push(c, draw(c))
        } catch (t: Throwable) {
            Log.w("SleepScreen", "not sent: $t")
        }
    }
}
