package com.example.sleepscreen

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.sleepscreen.ui.Kit
import com.example.sleepscreen.ui.PagedColumn

/**
 * This app's screen, in Kompakt Sleep's style: a title, a page that turns a screenful at a time,
 * and tabs at the bottom. Preview shows the picture alone, Settings holds this app's own settings,
 * About says whether it is the sleep screen and how to choose it. Choosing it as the sleep
 * screen happens in Kompakt Sleep.
 *
 * To add a setting: store it in Picture.kt, then add a row in settingsPage(). A row opens a
 * sheet (kit.sheet for a choice, kit.inputSheet for text) or is a switch (kit.switchRow).
 */
class MainActivity : Activity() {

    private val kit by lazy { Kit(this) }
    private lateinit var body: FrameLayout
    private val tabPills = ArrayList<View>()
    private val tabIcons = ArrayList<ImageView>()
    private val tabLabels = ArrayList<TextView>()
    private var tab = TAB_PREVIEW
    /** Whether this app is the sleep screen now; null until asked. */
    private var selected: Boolean? = null

    private companion object {
        const val TAB_PREVIEW = 0
        const val TAB_SETTINGS = 1
        const val TAB_ABOUT = 2
        const val KOMPAKT_SLEEP = "com.kompakt.sleep"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(kit.paper)
        }
        root.addView(titleBar())
        body = FrameLayout(this)
        root.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(tabBar())
        // Edge-to-edge is enforced: without this the title sits under the status bar.
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        setContentView(root)
        select(tab)
    }

    override fun onResume() {
        super.onResume()
        // It may have been chosen, or another sleep screen picked, while away.
        Thread {
            val now = SleepScreenApi.isSelected(this)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                selected = now
                select(tab)
            }
        }.start()
    }

    // ------------------------------------------------------------------ chrome

    private fun titleBar(): View = TextView(this).apply {
        text = getString(R.string.app_name)
        textSize = 26f
        setTextColor(kit.ink)
        setPadding(kit.dp(Kit.GUTTER), kit.dp(4), kit.dp(Kit.GUTTER), kit.dp(4))
    }

    /** Bottom tabs: an icon over a label, the current one in an ink pill. */
    private fun tabBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
            setPadding(0, kit.dp(10), 0, kit.dp(10))
        }
        val heads = listOf(
            "Preview" to R.drawable.ic_picture,
            "Settings" to R.drawable.ic_tune,
            "About" to R.drawable.ic_info,
        )
        heads.forEachIndexed { i, (name, icon) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { select(i) }
            }
            val pill = FrameLayout(this)
            val image = ImageView(this).apply {
                setImageResource(icon)
                contentDescription = name
                scaleType = ImageView.ScaleType.CENTER_INSIDE
            }
            pill.addView(image, FrameLayout.LayoutParams(kit.dp(24), kit.dp(24), Gravity.CENTER))
            cell.addView(pill, LinearLayout.LayoutParams(kit.dp(64), kit.dp(32)))
            val label = TextView(this).apply {
                text = name
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(kit.ink)
                setPadding(0, kit.dp(4), 0, 0)
            }
            cell.addView(label, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            tabPills.add(pill)
            tabIcons.add(image)
            tabLabels.add(label)
            bar.addView(cell, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        return bar
    }

    private fun select(index: Int) {
        tab = index
        tabPills.indices.forEach { i ->
            val on = i == index
            tabPills[i].background = if (on) GradientDrawable().apply {
                cornerRadius = kit.dp(16).toFloat()
                setColor(kit.ink)
            } else null
            tabIcons[i].imageTintList = ColorStateList.valueOf(if (on) kit.paper else kit.ink)
            tabLabels[i].typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val paged = PagedColumn(this)
        paged.setPadding(0, 0, 0, kit.dp(8))
        when (index) {
            TAB_PREVIEW -> previewPage(paged.content)
            TAB_SETTINGS -> settingsPage(paged.content)
            else -> aboutPage(paged.content)
        }
        body.removeAllViews()
        body.addView(paged)
    }

    // ------------------------------------------------------------------ the tabs

    /** The picture as the sleep screen shows it, as large as the page allows. */
    private fun previewPage(page: LinearLayout) {
        page.addView(kit.previewView(Picture.draw(this), "", previewHeight()))
    }

    /** This app's own settings. Add yours here: a section, then one row per setting. */
    private fun settingsPage(page: LinearLayout) {
        page.addView(kit.section("Text"))
        page.addView(kit.valueRow("Text", Picture.text(this), null, R.drawable.ic_brush) {
            kit.inputSheet("Text", Picture.text(this)) {
                Picture.setText(this, it)
                changed()
            }
        })
        page.addView(kit.valueRow("Size", Picture.SIZES[Picture.size(this)], null, R.drawable.ic_tune) {
            kit.sheet("Size", Picture.SIZES, Picture.size(this)) {
                Picture.setSize(this, it)
                changed()
            }
        })
        page.addView(kit.section("Layout"))
        page.addView(kit.valueRow("Position", Picture.POSITIONS[Picture.position(this)], null,
            R.drawable.ic_align) {
            kit.sheet("Position", Picture.POSITIONS, Picture.position(this)) {
                Picture.setPosition(this, it)
                changed()
            }
        })
        page.addView(kit.switchRow("Show the date", Picture.showDate(this), null, R.drawable.ic_calendar) {
            Picture.setShowDate(this, it)
            changed()
        })
    }

    private fun aboutPage(page: LinearLayout) {
        page.addView(kit.section("About"))
        page.addView(kit.note(getString(R.string.about_what)))
        page.addView(kit.note(getString(R.string.about_when)))
        page.addView(kit.section("Choose it"))
        page.addView(kit.valueRow("Sleep screen", when (selected) {
            true -> "On"
            false -> "Off"
            null -> ""
        }, if (selected == true) "Changes show at the next lock" else "Choose it in Kompakt Sleep",
            R.drawable.ic_sleep) { openKompaktSleep() })
    }

    // ------------------------------------------------------------------ helpers

    /** The preview's height: the whole page, less the frame's margins, at the screen's 3:5. */
    private fun previewHeight(): Int? {
        if (body.height <= 0) return null
        val fits = body.height - kit.dp(4 + 4 + 8 + 16)
        val widest = (body.width - 2 * kit.dp(Kit.GUTTER)) * 5 / 3
        return minOf(fits, widest).takeIf { it > kit.dp(160) }
    }

    /** Kompakt Sleep, where the user picks this app as the sleep screen. */
    private fun openKompaktSleep() {
        val intent = Intent("com.kompakt.sleepscreen.action.SETTINGS")
            .setComponent(ComponentName(KOMPAKT_SLEEP, "$KOMPAKT_SLEEP.MainActivity"))
        runCatching { startActivity(intent) }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val send = Runnable { Thread { Picture.send(applicationContext) }.start() }

    /** A setting changed: the page again, and a second later a new picture if this is the sleep screen. */
    private fun changed() {
        select(tab)
        handler.removeCallbacks(send)
        handler.postDelayed(send, 1_000)
    }
}
