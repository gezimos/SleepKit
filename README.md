# SleepKit

Make your own sleep screen for the Mudita Kompakt running KompaktOS.

When the Kompakt is locked, its e-ink screen keeps showing one picture: the sleep screen.
KompaktOS lets an app make that picture. SleepKit is a small app that does it. Copy it, change
the picture, and install it on your phone.

## What the sample app does

- It makes a picture with a line of text and today's date (`Picture.kt`).
- It has its own screen with three tabs, Preview, Settings and About, in the same style as
  Kompakt Sleep (`ui/Kit.kt`).
- It sends a new picture when you choose it as your sleep screen, each time you unlock the
  phone, and when you change one of its settings.

## Try it

1. Your Kompakt needs KompaktOS 1.4 or later, with USB debugging on.
2. Connect it and install the app:
   ```
   ./gradlew installDebug
   ```
3. On the phone, open **Kompakt → Display → Sleep screen**. Kompakt Sleep opens.
4. Go to the **Dynamic** tab, tap **Screen** and pick **My Sleep Screen**.
5. Make sure the **Dynamic** switch is on. Kompakt Sleep offers to turn it on when you pick the app.
6. Lock the phone. Your picture is on the screen.

## Make your own

1. Fork this repo.
2. Give the app its own package name: change `namespace` and `applicationId` in
   `app/build.gradle.kts`, and move the Kotlin files to match. Two apps with the same package
   name can't be installed together.
3. Change `app_name` in `res/values/strings.xml`. This is the name people see in Kompakt Sleep.
4. Make your picture in `Picture.kt`.
5. To add a setting, save it in `Picture.kt` and add a row for it in `settingsPage()` in
   `MainActivity.kt`: `kit.sheet` for a list of choices, `kit.inputSheet` for text,
   `kit.switchRow` for on and off.

Using Claude Code or another coding agent? [AGENTS.md](AGENTS.md) tells it everything it needs,
with code ready to use for a clock, the weather, calendar events, notifications and photos.

## How it works

Copy `SleepScreenApi.kt` into your app. It has two functions:

| Function | What it does |
| --- | --- |
| `isSelected(context)` | `true` while your picture is the sleep screen. |
| `push(context, bitmap)` | Sends your picture. |

`isSelected` is `false` when the user picked another app, turned the Dynamic switch off, or when
battery saver, a mode such as Bedtime, or a reading app is using the sleep screen. While it is
`false`, `push` fails with a `SecurityException`.

Add this to your manifest. The permission puts your app in Kompakt Sleep's list; the
`queries` lines let your app reach KompaktOS.

```xml
<uses-permission android:name="com.kompakt.permission.SET_SLEEP_SCREEN" />
<queries>
    <provider android:authorities="com.kompakt.sleepscreen" />
</queries>
```

KompaktOS tells your app when to send a picture, with these broadcasts:

| Broadcast | When | What to do |
| --- | --- | --- |
| `com.kompakt.sleepscreen.action.SELECTED` | The user just picked your app. | Send a picture. |
| `com.kompakt.sleepscreen.action.UNLOCKED` | The phone was just unlocked. | Send the picture for the next lock, if it changed. |
| `com.kompakt.sleepscreen.action.REDRAW` | The Dynamic switch, battery saver, a mode or a reading app changed what the sleep screen shows, or the user picked something else. | Call `isSelected()`. If it is `true`, send a picture. If not, stop sending. |

The sample handles all three in `SleepReceiver.kt`. Give your receiver
`android:permission="android.permission.DEVICE_POWER"`, so only the system can send to it.

Nothing is sent when the phone locks. Send the picture before: at unlock, or when what it shows
changes.

When the user picks your app, Kompakt Sleep opens your app's activity with the action
`com.kompakt.sleepscreen.action.SETTINGS`, or your main activity if there is none.

## Rules

- **Size:** 480 × 800, portrait. A picture of another size is resized to fit, with white
  around it.
- **Up to 4 MB** a picture. A black and white PNG is far smaller.
- **When it shows:** right away if the phone is locked; at the next lock if the phone is in use.
- **Not on the main thread.** Call `isSelected()` and `push()` from a background thread.
- **Kompakt Sleep owns the sleep screen settings,** such as the Dynamic switch and Fast or
  Quality. Your app can't change them.

## Making a picture for e-ink

- Use black and white. In Fast, the default, the screen shows only black and white and makes
  greys out of dots. Quality shows 16 greys.
- Greys between about `#555555` and `#AAAAAA` look like a dot pattern.
- No transparency: fill the background white first.
- Big, bold text reads best. Lines thinner than 2 pixels can break up.
- Colours turn into greys. Check the result on the phone.
- KompaktOS doesn't invert your picture in dark mode. To follow dark mode, check it when you
  make the picture and use white on black.

## Licence

MIT. See [LICENSE](LICENSE).
