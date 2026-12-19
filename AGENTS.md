# AGENTS.md

Instructions for coding agents (Claude Code and others) working in a fork of SleepKit. Read all of
it before changing code. It describes KompaktOS 1.4.

## What this is

- An Android app that makes the picture a Mudita Kompakt shows while it sleeps, on KompaktOS 1.4
  or later.
- The phone has a 480 × 800 e-ink screen. While the phone sleeps, the screen keeps its last picture
  without power. KompaktOS lets one app at a time supply that picture.
- The app makes a 480 × 800 bitmap and sends it to KompaktOS through a content provider. KompaktOS
  turns it into the greys the screen can show, and shows it.
- The sample shows a line of text and the date. What the user's app shows is up to the user: a
  clock, the weather, calendar events, notifications, a photo, or anything else that works as a
  still picture. If the request is vague, ask what the picture should show and what should change
  it.

## Build, install, check

- Android SDK platform 36 and JDK 17 or later. The app uses the Android framework only, no
  libraries. Keep it that way unless the user asks for one.
- Build: `./gradlew assembleDebug`. Install on the phone over USB debugging: `./gradlew installDebug`.
- There is no emulator path: the provider exists only on a Kompakt running KompaktOS. Anywhere
  else `SleepScreenApi.isSelected()` returns false and nothing is sent.
- The user picks the app once, on the phone:
  1. Kompakt app → Display → Sleep screen. Kompakt Sleep opens.
  2. Dynamic tab → Screen → the app's name.
  3. The Dynamic sleep screen switch must be on. Kompakt Sleep offers to turn it on when the app
     is picked. It is also in Kompakt Sleep's Settings tab, and it is the AOD tile in Quick
     Settings.
- Check with the log. Start it before testing:

  ```
  adb logcat -s KompaktSleep:I Kompakt:I
  ```

  | Log line | Meaning |
  | --- | --- |
  | `set by <package> (<n> bytes)` | Received. It shows right away if the phone is locked, otherwise at the next lock. |
  | `refused <package> (write, not the sleep app)` | The app is not picked in Kompakt Sleep. |
  | `refused <package> (write, the sleep screen is Static or Android AOD)` | Picked, but the Dynamic switch is off, Dynamic is paused, or the user chose Android's always-on display. |
  | `dropped <package> (over 4 MB)` | The picture is too large. |
  | `sleep: same picture as the last, not painted again` | The same picture as last time. Nothing changes. |

## Files

| File | What it holds |
| --- | --- |
| `app/src/main/AndroidManifest.xml` | The permission, the queries, the receiver, the SETTINGS action. |
| `.../SleepScreenApi.kt` | The calls to KompaktOS. |
| `.../SleepReceiver.kt` | The broadcasts KompaktOS sends. |
| `.../Picture.kt` | The picture (`draw()`), its settings, and `send()`. |
| `.../MainActivity.kt` | The app's own screen: Preview, Settings and About tabs. Settings rows go in `settingsPage()`. |
| `.../ui/Kit.kt` | E-ink UI parts: `section`, `valueRow`, `switchRow`, `choiceRow`, `sheet`, `inputSheet`, `textSheet`, `previewView`. |
| `.../ui/PagedColumn.kt` | Pages that turn instead of scrolling, which e-ink shows better. |

`...` is `app/src/main/java/com/example/sleepscreen`.

## First steps in a new fork

- Change `namespace` and `applicationId` in `app/build.gradle.kts`, move the Kotlin files to the
  new package and fix their `package` lines. Two apps with the same package name cannot both be
  installed.
- Change `app_name` in `res/values/strings.xml`. Users see that name in Kompakt Sleep.
- Build the app's own settings from Kit's parts, so they look like Kompakt Sleep: a `section`, then
  one row per setting, and a sheet for each choice. Use outlines instead of filled shapes, and
  pages instead of scrolling.

## The sleep screen API

### Manifest

```xml
<uses-permission android:name="com.kompakt.permission.SET_SLEEP_SCREEN" />
<queries>
    <provider android:authorities="com.kompakt.sleepscreen" />
</queries>
```

- The permission is a normal one. Holding it is what lists the app in Kompakt Sleep.
- An activity with the action `com.kompakt.sleepscreen.action.SETTINGS` (category `DEFAULT`) opens
  when the user picks the app in Kompakt Sleep. Without one, the launcher activity opens.
- The receiver for the broadcasts below: `android:exported="true"` and
  `android:permission="android.permission.DEVICE_POWER"`, so only the system can send to it.

### When the app's picture is shown

`query` returns `selected` = 1 only when all three are true:

- the user picked the app under Dynamic in Kompakt Sleep;
- the Dynamic sleep screen switch is on;
- Dynamic is not paused. Battery saver, a mode such as Bedtime, and a reading app that keeps its
  page on the screen while locked each pause it.

Otherwise the phone shows the Static picture chosen in Kompakt Sleep, and the app's pictures are
refused.

### Broadcasts

KompaktOS sends these to the app's package only.

| Action | Sent when | What to do |
| --- | --- | --- |
| `com.kompakt.sleepscreen.action.SELECTED` | The user just picked the app. | Send a picture now. |
| `com.kompakt.sleepscreen.action.UNLOCKED` | Every unlock. | Send the picture for the next lock, if it changes. |
| `com.kompakt.sleepscreen.action.REDRAW` | Something changed whether the app's picture is the sleep screen: the Dynamic switch, battery saver, a mode, a reading app, or the user chose another app or Android's always-on display. | Check `isSelected()`. True: send a picture. False: send nothing and cancel the app's alarms. |

- The sample's receiver handles all three. `Picture.send()` checks `isSelected()` first.
- No broadcast comes at lock. The picture for a lock is sent before it: at unlock, when the content
  changes, or from the app's own alarm.

### Calls

All go through `content://com.kompakt.sleepscreen/image`, and all belong off the main thread.

| Call | Allowed for | Result |
| --- | --- | --- |
| `query(uri, null, null, null, null)` | Any app | One row: `selected` (1 while the app's picture is the sleep screen), `width` (480), `height` (800). |
| `openOutputStream(uri, "w")` | The sleep app, while `selected` is 1 | Sends a picture: PNG or JPEG. |
| `openInputStream(uri)` | The sleep app | Its own last picture, as PNG. |
| `delete(uri, null, null)` | The sleep app | Removes its picture. The Static picture shows instead; the app stays picked. |
| `call(uri, "getState", null, null)` | The sleep app | A Bundle, below. |

`getState` returns:

| Key | Type | Meaning |
| --- | --- | --- |
| `dynamic` | Boolean | Dynamic is on now. |
| `dynamicSetting` | Boolean | The Dynamic switch as the user set it. |
| `dynamicOffBy` | String? | What pauses Dynamic while the switch is on: `saver`, `mode`, `reader`, or null. |
| `source` | String? | What Dynamic shows: `android` for Android's AOD, else the sleep app's package. |
| `quality` | Boolean | True: Quality, 16 greys. False (the default): Fast, black and white, with greys made of dots. |
| `clockFace` | String? | The lock screen clock saved in Wallpaper & style, as JSON. |
| `clockSize` | Int | That clock's size: 1 Dynamic, 0 Small. |
| `aodRefresh`, `aodWallpaper` | Int, Boolean | Settings of Android's always-on display. |

```kotlin
fun state(c: Context): Bundle? = try {
    c.contentResolver.call(Uri.parse("content://com.kompakt.sleepscreen/image"), "getState", null, null)
} catch (e: RuntimeException) {
    null    // not the sleep app, or not KompaktOS
}
```

- `setQuality`, `setAodRefresh`, `setAodWallpaper`, `setSource` and `setDynamicSetting` belong to
  Kompakt Sleep. Any other app gets a `SecurityException`. The user sets these in Kompakt Sleep.
- Every call except `query` throws `SecurityException` from an app that is not the picked sleep
  app. Sending a picture also throws while `selected` is 0. On a phone without KompaktOS the
  provider doesn't exist. Put every call in try/catch.

### Limits on a picture

- 480 × 800, portrait. A picture of another size is resized to fit, with white around it.
- Up to 4 MB. A black and white PNG of 480 × 800 is far smaller.
- Write the picture from start to end without stopping, as `Bitmap.compress` into
  `openOutputStream` does. If nothing arrives for 10 seconds, the picture is dropped.
- At most two pictures can be sending at the same time. A third fails with
  `FileNotFoundException` ("busy").
- If a new picture arrives before the last one is on the screen, the phone skips the older one.
  A picture identical to the last one is ignored.
- Phone locked: the picture shows right away, and KompaktOS keeps the phone awake until it is on
  the screen. Phone in use: it shows at the next lock.
- After a restart, the app can't run until the phone is unlocked once (it is not direct-boot
  aware). Until then the screen keeps the app's last picture.

## Making the picture for e-ink

- `Bitmap.createBitmap(480, 800, Bitmap.Config.ARGB_8888)`, filled white first. No transparency:
  there is nothing behind the picture.
- Black and white. Fast, the default, shows only black and white and makes greys out of dots, so
  plan for pure black and white. Quality shows 16 greys. Greys between about `#555555` and
  `#AAAAAA` look like a dot pattern in both.
- Large, bold text. Lines thinner than 2 px break up.
- Colours become greys by brightness. Check on the phone.
- Dark mode: KompaktOS does not invert the picture. To follow it, read
  `resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK` when making the picture,
  and use white on black, as Kompakt Sleep does. No broadcast comes when dark mode changes; the next
  picture sent picks it up.

## When to send

- Only when the picture changes. Each new picture wakes the phone and updates the screen, which
  uses battery.
- From `SELECTED`, `UNLOCKED` and `REDRAW`.
- A second after a setting changes in the app's own screen (`MainActivity.changed()`).
- From an alarm, only if the content changes with time (see the clock recipe).
- In a `BroadcastReceiver`: `goAsync()`, the work on a thread, `finish()` within about 10 s, as
  `SleepReceiver` does.
- When `isSelected()` is false: send nothing and cancel the app's alarms.

## Recipes

### A clock that changes every minute

An inexact alarm can come up to about 9 minutes late while the phone sleeps, so a clock needs an
exact one.

```xml
<!-- Granted at install. Google Play allows it only for alarm clock and calendar apps; for an app
     published there, use SCHEDULE_EXACT_ALARM, which the user allows in Settings. -->
<uses-permission android:name="android.permission.USE_EXACT_ALARM" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

<!-- Runs the alarm, and sets it again after a restart, an update or a time change. -->
<receiver android:name=".TickReceiver" android:exported="false">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED" />
        <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
        <action android:name="android.intent.action.TIME_SET" />
        <action android:name="android.intent.action.TIMEZONE_CHANGED" />
    </intent-filter>
</receiver>
```

```kotlin
object Ticker {
    private fun alarm(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, TickReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Sets an alarm for the next minute while this app's picture is the sleep screen, else cancels it. Off the main thread. */
    fun schedule(c: Context) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        if (!SleepScreenApi.isSelected(c)) {
            alarms.cancel(alarm(c))
            return
        }
        val next = (System.currentTimeMillis() / 60_000 + 1) * 60_000
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(c))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(c))
        }
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val done = goAsync()
        Thread {
            try {
                Picture.send(app)
                Ticker.schedule(app)
            } finally {
                done.finish()
            }
        }.start()
    }
}
```

- Call `Ticker.schedule(app)` after `Picture.send(app)` in `SleepReceiver` too, so picking the app
  starts the clock and `REDRAW` stops it.
- Show the time with `DateFormat.getTimeFormat(c)`, so it follows the user's 12 or 24 hour choice.
- If the picture shows only the hour or the date, set an inexact alarm for the next change
  instead of every minute.

### Weather from Mudita Weather

Mudita Weather (`com.mudita.weather`) is not part of KompaktOS; the user installs it. Any app may
read its weather: the permission below is granted at install, without asking the user.

```xml
<uses-permission android:name="com.mudita.weather.PERMISSION_READ_WEATHER_DATA" />
<queries>
    <provider android:authorities="com.mudita.weather" />
</queries>
```

```kotlin
object MuditaWeather {
    class Now(val temperature: Int, val unit: String, val conditionId: Int, val icon: String?)

    private val URI: Uri = Uri.parse("content://com.mudita.weather/widget_weather")

    fun installed(c: Context) = c.packageManager.resolveContentProvider("com.mudita.weather", 0) != null

    /** Null without the app, without a reading, or on its error. Off the main thread. */
    fun now(c: Context): Now? = try {
        c.contentResolver.query(URI, null, null, null, null)?.use { cur ->
            if (!cur.moveToFirst() || int(cur, "is_error") != 0) return@use null
            val t = int(cur, "temperature") ?: return@use null
            Now(t, str(cur, "measurement_unit").orEmpty(), int(cur, "weather_icon_id") ?: 0,
                str(cur, "weather_icon_info"))
        }
    } catch (e: Exception) {
        null
    }

    private fun int(cur: Cursor, name: String): Int? =
        cur.getColumnIndex(name).takeIf { it >= 0 && !cur.isNull(it) }?.let { cur.getInt(it) }

    private fun str(cur: Cursor, name: String): String? =
        cur.getColumnIndex(name).takeIf { it >= 0 && !cur.isNull(it) }?.let { cur.getString(it) }
}
```

- The columns above are the ones Kompakt Sleep relies on. `weather_icon_id` is an OpenWeather
  condition id; `weather_icon_info` is an OpenWeather icon code such as `10d`, ending in `d` by day
  and `n` by night. The row may have more: log `cursor.columnNames` once on the phone before using
  any other column.
- Condition ids: 200-232 thunderstorm, 300-321 drizzle, 500-531 rain (511 freezing rain), 600-622
  snow (611-616 sleet), 701-781 fog, mist or haze, 800 clear, 801-802 a few clouds, 803-804 cloudy.
- Mudita Weather updates on its own schedule. Read it each time the picture is made.
- If `checkSelfPermission("com.mudita.weather.PERMISSION_READ_WEATHER_DATA")` is denied while Mudita
  Weather is installed, the app was installed before Mudita Weather: reinstalling the app grants it.

### Weather from Google's At a Glance

Only on phones with the Google app (KompaktOS GApps editions). The app loads Google's At a Glance
widget where nobody sees it and reads the temperature from its text. That needs the user's permission once, through Android's "Allow
... to create widgets" dialog. Google can change what the widget says at any time, so keep the last
good reading and show nothing rather than something wrong.

```xml
<queries>
    <package android:name="com.google.android.googlequicksearchbox" />
</queries>
```

```kotlin
object Glance {
    private const val GOOGLE = "com.google.android.googlequicksearchbox"
    private const val HOST_ID = 4712            // any number, fixed for this app
    private val TEMPERATURE = Regex("(-?\\d{1,3})\\s*°\\s*([CF](?![A-Za-z]))?")

    private var host: AppWidgetHost? = null
    private var view: AppWidgetHostView? = null

    private fun host(c: Context) = host ?: AppWidgetHost(c.applicationContext, HOST_ID).also { host = it }
    private fun prefs(c: Context) = c.getSharedPreferences("glance", Context.MODE_PRIVATE)

    private fun provider(c: Context): AppWidgetProviderInfo? =
        AppWidgetManager.getInstance(c).installedProviders.firstOrNull {
            it.provider.packageName == GOOGLE && it.provider.className.contains("SmartspaceWidgetProvider")
        }

    /** The widget id, once the user allowed this app to host At a Glance; -1 before. */
    fun boundId(c: Context): Int {
        val info = provider(c) ?: return -1
        val id = prefs(c).getInt("id", -1)
        if (id == -1) return -1
        return if (AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider == info.provider) id else -1
    }

    /** From an activity: start it with startActivityForResult. Null when allowed already or no widget. */
    fun allowIntent(c: Context): Intent? {
        val info = provider(c) ?: return null
        if (boundId(c) != -1) return null
        prefs(c).getInt("id", -1).takeIf { it != -1 }?.let { host(c).deleteAppWidgetId(it) }
        val id = host(c).allocateAppWidgetId()
        prefs(c).edit().putInt("id", id).apply()
        if (AppWidgetManager.getInstance(c).bindAppWidgetIdIfAllowed(id, info.provider)) return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
    }

    /** The temperature and its unit ("C", "F" or ""), or null. Off the main thread; waits up to 3 s. */
    fun temperature(c: Context): Pair<Int, String>? {
        val id = boundId(c)
        if (id == -1) return null
        var result: Pair<Int, String>? = null
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {      // widget views live on the main thread
            try {
                val app = c.applicationContext
                val m = app.resources.displayMetrics
                val v = view ?: host(app).run {
                    startListening()
                    createView(app, id, AppWidgetManager.getInstance(app).getAppWidgetInfo(id))
                }.also {
                    it.updateAppWidgetSize(Bundle(), listOf(SizeF(m.widthPixels / m.density, 100f)))
                    view = it
                }
                v.measure(View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec((100 * m.density).toInt(), View.MeasureSpec.AT_MOST))
                v.layout(0, 0, v.measuredWidth, v.measuredHeight)
                val texts = ArrayList<String>()
                collect(v, texts)
                texts.lastOrNull { TEMPERATURE.containsMatchIn(it) }?.let { TEMPERATURE.find(it) }?.let {
                    result = it.groupValues[1].toInt() to it.groupValues[2]
                }
            } catch (e: Exception) {
            } finally {
                done.countDown()
            }
        }
        done.await(3, TimeUnit.SECONDS)
        return result
    }

    private fun collect(v: View, out: MutableList<String>) {
        if (v is TextView) v.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        v.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i), out)
    }
}
```

- Put a row in Settings that starts `allowIntent()` when it is not null, and says At a Glance is
  allowed when it is.
- The first reading after the app starts can be empty while the widget loads. Save each good reading and use the saved one when a reading fails.
- The words beside the temperature name the sky ("Cloudy", "Light rain"). Match them by keyword if
  the picture needs a condition.
- Prefer Mudita Weather when it is installed: it gives a condition id and needs no dialog.

### Calendar events

```xml
<uses-permission android:name="android.permission.READ_CALENDAR" />
```

Ask for it from the app's own screen: `requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 1)`.

```kotlin
object Agenda {
    class Event(val title: String, val begin: Long, val end: Long, val allDay: Boolean)

    fun allowed(c: Context) =
        c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Events not yet ended within [days] days, soonest first. Off the main thread. */
    fun next(c: Context, now: Long = System.currentTimeMillis(), days: Int = 7): List<Event> {
        if (!allowed(c)) return emptyList()
        val out = ArrayList<Event>()
        try {
            CalendarContract.Instances.query(c.contentResolver,
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.VISIBLE, CalendarContract.Instances.SELF_ATTENDEE_STATUS),
                now - DateUtils.DAY_IN_MILLIS, now + days * DateUtils.DAY_IN_MILLIS)?.use { cur ->
                while (cur.moveToNext()) {
                    if (cur.getInt(4) == 0) continue        // a calendar the user hid
                    if (cur.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    val allDay = cur.getInt(3) != 0
                    val begin = if (allDay) localDay(cur.getLong(1)) else cur.getLong(1)
                    val end = if (allDay) localDay(cur.getLong(2)) else cur.getLong(2)
                    if (end > now) out.add(Event(cur.getString(0) ?: "", begin, end, allDay))
                }
            }
        } catch (e: RuntimeException) {
            return emptyList()
        }
        return out.sortedBy { it.begin }
    }

    /** All-day events are stored as UTC midnights: the same date at local midnight. */
    private fun localDay(utcMidnight: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMidnight }
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
}
```

- Send a new picture when the first event shown begins or ends: an inexact alarm
  (`setAndAllowWhileIdle`) at that time is enough.
- Show times with `DateFormat.getTimeFormat(c)`.
- Let the user hide titles if the phone is often seen by others: show "Busy" instead.

### Notifications

```xml
<service android:name=".NotificationWatcher" android:exported="true"
    android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
    <intent-filter>
        <action android:name="android.service.notification.NotificationListenerService" />
    </intent-filter>
</service>
```

```kotlin
class NotificationWatcher : NotificationListenerService() {
    companion object {
        /** Apps with a notification now, newest first. Read it when making the picture. */
        @Volatile var apps: List<String> = emptyList()
    }

    private val handler = Handler(Looper.getMainLooper())
    private val send = Runnable {
        apps = try {
            (activeNotifications ?: emptyArray())
                .filter { !it.isOngoing && it.notification.visibility != Notification.VISIBILITY_SECRET }
                .sortedByDescending { it.postTime }
                .map { it.packageName }
                .distinct()
        } catch (e: RuntimeException) {
            emptyList()
        }
        val app = applicationContext
        Thread { Picture.send(app) }.start()
    }

    override fun onListenerConnected() = changed()
    override fun onNotificationPosted(sbn: StatusBarNotification) = changed()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = changed()

    /** Notifications often come several at once: one picture for them. */
    private fun changed() {
        handler.removeCallbacks(send)
        handler.postDelayed(send, 2_000)
    }
}
```

- The user allows it in Android's settings. Open the page for this app:
  `Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(this, NotificationWatcher::class.java).flattenToString())`.
- Show app names or icons rather than message text: the sleep screen is visible to anyone.

### A photo the user picks

No permission is needed when the user picks the file:

```kotlin
// In the activity:
startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK_PHOTO)

// In onActivityResult, with the returned uri: keep access after a restart, then save uri.toString().
contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
```

```kotlin
/** The photo, resized to fill the screen and cropped. Off the main thread. */
fun photo(c: Context, uri: Uri): Bitmap? = try {
    val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val s = maxOf(480f / info.size.width, 800f / info.size.height)
        if (s < 1f) d.setTargetSize((info.size.width * s).toInt().coerceAtLeast(480),
            (info.size.height * s).toInt().coerceAtLeast(800))
    }
    val out = Bitmap.createBitmap(480, 800, Bitmap.Config.ARGB_8888)
    val s = maxOf(480f / src.width, 800f / src.height)
    val w = src.width * s
    val h = src.height * s
    Canvas(out).apply {
        drawColor(Color.WHITE)
        drawBitmap(src, null, RectF((480 - w) / 2, (800 - h) / 2, (480 + w) / 2, (800 + h) / 2),
            Paint(Paint.FILTER_BITMAP_FLAG))
    }
    src.recycle()
    out
} catch (e: Exception) {
    null
}
```

- KompaktOS turns the photo into greys made of dots. Photos with strong contrast look best;
  raising the contrast before sending helps.

## Don'ts

- Don't call `setQuality`, `setAodRefresh`, `setAodWallpaper`, `setSource` or `setDynamicSetting`.
- Don't call the provider on the main thread.
- Don't send on a fast fixed timer or in a loop. Send when the picture changes.
- Don't use transparency, gradients, mid greys or anything that moves.
- Don't hold a wake lock or run a foreground service for the sleep screen. KompaktOS keeps the
  phone awake while it shows a new picture.
- Don't count on a picture showing at once while the phone is awake: it shows at the next lock.
- Don't publish under `com.example.sleepscreen`.

## Before saying it works

- `./gradlew assembleDebug` passes.
- On the phone: installed, picked in Kompakt Sleep, and the log shows `set by <package>` right
  after the pick.
- Lock the phone: the picture shows.
- Turn the Dynamic switch off in Kompakt Sleep: the app sends nothing, cancels its alarms and does
  not crash.
- The Preview tab shows the same picture as the phone's sleep screen.
