# SleepKit

Make your own sleep screen for KompaktOS on the Mudita Kompakt.

The sleep screen is the picture the e-ink panel keeps while the phone is locked. KompaktOS lets
one app draw it. This repo is a small working app that does that: fork it, change what it draws,
and install it.

## What the demo does

- Draws a 480 × 800 picture: a line of text and the date (`Picture.kt`).
- Its screen looks like Kompakt Sleep's: tabs at the bottom (Preview, Settings, About), rows with
  dashed section headings, and sheets from the bottom for each setting (`ui/Kit.kt`).
- Choosing it as the sleep screen happens in Kompakt Sleep, not here.
- It sends its picture when it is chosen, on every unlock (`SleepReceiver.kt`), and when a
  setting changes.

## Try it

1. Install KompaktOS 1.4 or later on the phone.
2. Build and install this app:
   ```
   ./gradlew installDebug
   ```
3. On the phone, open **Kompakt → Display → Sleep screen**. Kompakt Sleep opens: tap
   **Sleep screen** and pick **My Sleep Screen** from the list. This app opens.
4. Lock the phone.

## Make it yours

1. Fork this repo.
2. Change the package name in `app/build.gradle.kts` (`namespace` and `applicationId`) and move
   the Kotlin files to match. Two apps with the same package name cannot both be installed.
3. Change `app_name` in `res/values/strings.xml`. That name is what users see in Kompakt Sleep.
4. Draw your picture in `Picture.kt`. For each setting, store it there and add a row in
   `settingsPage()` in `MainActivity.kt`: `kit.sheet` for a choice, `kit.inputSheet` for text,
   `kit.switchRow` for on and off.
5. Decide when to send a new one: when chosen and on unlock (as here), from an alarm, from
   WorkManager, or when your data changes.

## The API

Everything is in `SleepScreenApi.kt`. Copy that file into your app as it is.

In your manifest:

```xml
<uses-permission android:name="com.kompakt.permission.SET_SLEEP_SCREEN" />
<queries>
    <provider android:authorities="com.kompakt.sleepscreen" />
</queries>
```

| Call | What it does |
| --- | --- |
| `isSelected(context)` | `true` if the user picked your app as the sleep screen. |
| `push(context, bitmap)` | Sends a picture. It is painted at once if the phone sleeps, otherwise at the next lock. |

Two broadcasts tell your app when to send (see `SleepReceiver.kt`):

- `com.kompakt.sleepscreen.action.SELECTED`: the user just picked your app. Send a picture now.
- `com.kompakt.sleepscreen.action.UNLOCKED`: the phone was unlocked. Send a fresh one for the
  next lock, if it should change.

Protect the receiver with `android:permission="android.permission.DEVICE_POWER"`, so only the
system can send them.

Under the hood it is a content provider at `content://com.kompakt.sleepscreen`:

- write `/image` with `openOutputStream(uri, "w")`: a PNG or JPEG;
- read `/image` with `openInputStream`: the picture on the panel now, as a PNG;
- `delete` `/image`: back to the default picture;
- `query` `/image`: one row with `selected`, `width` and `height`;
- `call(root, method, arg, null)`: `getState` (returns `aod`, `quality`, `aodRefresh`,
  `aodWallpaper`), `setAod` (`"true"`/`"false"`), `setQuality` (`"true"` for Quality, `"false"`
  for Fast), `setAodRefresh` (`"0"` for Auto, or `"1"`, `"5"`, `"10"`, `"60"` minutes),
  `setAodWallpaper` (`"true"`/`"false"`).

## Rules

- **Only the picked app.** Every call except `query` throws a `SecurityException` if the user
  has not picked your app (Kompakt → Display → Sleep screen, then the Sleep screen list).
- **480 × 800, portrait.** Any other size is fitted whole onto white.
- **One picture a minute while the phone sleeps.** A newer picture replaces the one waiting.
  While the phone is awake, pictures are taken at once.
- **Off the main thread.** The calls do file and binder work.
- **Settings screen.** When the user picks your app, Kompakt Sleep opens the activity that
  handles `com.kompakt.sleepscreen.action.SETTINGS`, or your launcher activity if there is none.
  Every app holding the permission is listed there; nothing else is needed to appear.
- **The e-ink mode and the always-on display** are set in Kompakt Sleep. Picking your app there
  turns the always-on display off, so your picture is what shows.

## Drawing for e-ink

The panel shows 16 greys.

- Use black and white. Greys between about `#555555` and `#AAAAAA` show as a dot pattern.
- No transparency: there is nothing behind your picture.
- Large, bold text reads best. Thin lines under 2 px can break up.
- Colour pictures are turned to greys. Check them on the phone.

## Licence

MIT. See [LICENSE](LICENSE).
