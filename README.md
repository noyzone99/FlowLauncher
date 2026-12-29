<p align="center">
  <img src="docs/images/icon.svg" width="112" alt="FlowLauncher icon">
</p>

<h1 align="center">FlowLauncher</h1>

<p align="center">
  An Android launcher you can drive with one thumb.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-12%2B-3F6B4F" alt="Android 12+">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-3F6B4F" alt="Kotlin and Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-3F6B4F" alt="AGPL-3.0"></a>
</p>

<p align="center">
  <img src="docs/images/screenshots/home.png" width="200" alt="Home screen with the clock and the favorites on two arcs">
  <img src="docs/images/screenshots/flow.png" width="200" alt="Flow open from the bottom right corner">
  <img src="docs/images/screenshots/branch.png" width="200" alt="A branch of the Flow with its apps">
  <img src="docs/images/screenshots/drawer.png" width="200" alt="App list with search at the bottom and the alphabetical index">
</p>

<p align="center"><sub>Home, Flow, a branch and the app list, on the Android emulator.</sub></p>

## Why I'm building it

Phones with a 6 inch screen or bigger are the norm now, and using one with a single hand has become pretty much impossible. You hold it in your right hand, the app you want sits in the top left corner, and you either shuffle the phone around in your palm or give up and use both hands.

FlowLauncher is my answer to that. Your apps don't have to be where your finger can't go: you start a gesture in the bottom corner, where your thumb already rests, and everything opens up around it. One finger is enough for the whole phone.

The other half of the idea is that hands and phones are all different. So the launcher doesn't decide where things go: it asks you to move your thumb a few times and builds the home screen around *your* reach, on *your* device.

## How it works

The heart of it is the **Flow**, a tree of apps that fans out from the corner:

1. Slide outwards from the corner to open it.
2. Turn your thumb along its arc to move between apps and branches.
3. Slide outwards again to enter a branch, or back inwards to leave it.
4. On an app, slide outwards and lift your finger to launch it. Changed your mind? Pull back before lifting and nothing happens.

You can chain all of that in a single touch, or do it one gesture at a time. You never have to reach the icon you're choosing: the movement of your thumb is what selects it, however far up the screen it is drawn.

## What's inside

**Made for your hand**
- Right or left handed, with everything mirrored accordingly
- A short guided calibration that learns your gestures and how far your thumb gets
- A practice mode to try the Flow without opening anything

**The Flow**
- Up to 10 items per level, with branches inside branches
- Your 5 most recent apps, shown while the Flow is open
- A drag and drop editor, right on the branches or on a grid: drop an app on another one and you have a branch

**The home screen**
- A single page, no endless swiping
- Up to 8 favorites on two arcs, where your thumb can get to them
- Folders, which open as a regular panel or as a wedge in your corner
- Resizable widgets, both the system ones and two built in: a clock you can restyle and a player for whatever you're listening to
- Swipe down for the notifications, if you like

**All your apps**
- Swipe up for the full list, with the search box at the bottom, the best match right above it
- Alphabetical index on the side of your thumb

**Looks**
- Material 3, your wallpaper, light and dark themes
- Colors taken from the wallpaper or picked from a set of accents
- Themed icons, if you like
- Adjustable background opacity, with texts and colors that adapt to your wallpaper to stay readable

## Privacy

FlowLauncher doesn't even ask for the internet permission. No account, no analytics, no ads. Your setup stays on your phone: it is left out of cloud backups and only travels with you on a direct transfer to a new device.

### Permissions

This is everything the app asks for, and why:

- **Notification access**, optional and off until you turn it on: for the player and clock widgets. More on it below.
- **Expand the status bar** (`EXPAND_STATUS_BAR`): to open the notifications with a swipe down on the home screen.
- **Alarms** (`SET_ALARM`): to open your alarms from the clock widget. It doesn't create or change any.
You may also spot a `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` in the APK. The AndroidX libraries add it, it's private to the app and gives access to nothing.

And no permission is needed for this, but it's worth saying: like any launcher, FlowLauncher sees which apps you have installed.

### Notification access

This is a broad access: an app that has it *can* read your notifications. This is what FlowLauncher does with it:

- It checks whether a notification carries media controls, to know which apps are players.
- It reads the notifications of clock apps, to show your running timers and stopwatches. The text of all the others is left alone.
- It reads what those players are playing (title, artist, cover) and remembers the last track of up to 8 of them, so the widget can show it and start it again when the app is closed.

Of all this, those last tracks are the only thing saved. They stay on your phone, outside any backup, and you can wipe them from the launcher's settings with *Reset → Recent apps*. Without the internet permission, nothing can leave from here.

If you don't grant the access, everything else works the same. And you don't have to take my word for it: it's all in [`NotificationAccess.kt`](src/app/src/main/java/dev/noyzone99/flowlauncher/platform/NotificationAccess.kt) and [`PlayerHistory.kt`](src/app/src/main/java/dev/noyzone99/flowlauncher/platform/PlayerHistory.kt).

## Install

Signed APKs are published on the [Releases](../../releases) page: download the latest `FlowLauncher-x.y.z.apk`, open it on your phone and allow the installation when Android asks. You need Android 12 or newer.

### If Play Protect blocks it

You may get *App blocked to protect your device*, with no button to go ahead. FlowLauncher asks for [notification access](#notification-access), and in some countries Google Play Protect blocks any app that does when it comes from a browser, a chat or a file manager. It doesn't matter that the permission is optional, and I can't get around it without dropping the player and timer features.

There are two ways through.

**From a computer, with adb.** This is the one I'd pick. Enable *Developer options* and *USB debugging* on the phone, plug it in and, with Google's [Platform-Tools](https://developer.android.com/tools/releases/platform-tools), run:

```bash
adb install -r FlowLauncher-x.y.z.apk
```

The same command installs the updates, keeping your setup.

**With the phone alone.** Open the Play Store, tap your picture, then *Play Protect* and the gear, and turn off *Scan apps with Play Protect*. Install the APK, then **turn it back on right away**: while it's off, nothing else gets checked either. It may not be enough on every phone, and in that case adb is the way.

### Turning on notification access

It's optional ([here is what it's for](#notification-access)). If you installed the APK from the phone, Android will probably refuse at first, talking about a restricted setting: it does that with apps that don't come from a store. To allow it:

1. Try to turn on notification access once, so that Android shows the warning.
2. Open Android's *Settings → Apps → FlowLauncher*.
3. Tap the three dots in the top right and choose *Allow restricted settings*.
4. Go back and turn on notification access.

### What you need

If you'd rather build it yourself, it takes a few minutes. You need:

- A phone or emulator running **Android 12 or newer**
- **JDK 17** or newer
- The **Android SDK**, with `Android SDK Platform 37.1`, a recent `Build-Tools` and `Platform-Tools`

The project is set up *not* to download SDK components on its own, so install them first from Android Studio (SDK Manager) or with `sdkmanager`.

### Build

The Gradle project lives in the `src` folder.

```bash
git clone https://github.com/noyzone99/FlowLauncher.git
cd FlowLauncher/src
./gradlew assembleDebug
```

On Windows use `.\gradlew.bat` in place of `./gradlew`.

If Gradle can't find your SDK, set the `ANDROID_HOME` environment variable or create `src/local.properties` with:

```properties
sdk.dir=/path/to/your/Android/Sdk
```

The APK ends up in `src/app/build/outputs/apk/debug/app-debug.apk`. It's a separate app called **Flow Development**, with a blue icon: it installs next to the published FlowLauncher and has its own settings.

### Put it on your phone

Enable *Developer options* and *USB debugging* on the phone, plug it in and run:

```bash
./gradlew installDebug
```

Or copy the APK to the phone and open it, allowing the installation when Android asks.

On first start FlowLauncher walks you through a short guide, asks which hand you use, learns your gestures and offers to become your default home app. You can switch back to your old launcher whenever you like from Android's settings.

### Release build and tests

```bash
./gradlew assembleDevelopment   # Flow Development, as small and fast as the release
./gradlew assembleRelease       # FlowLauncher itself, unsigned: sign it with your own key
./gradlew testDebugUnitTest     # unit tests
```

> On some Motorola phones the background app management hides apps you haven't opened in a while from other apps, launchers included. If something is missing, set FlowLauncher to "always allow" there.

## Free, and it stays that way

FlowLauncher is an open project and will always be one. There will never be a paid version, a "Pro" tier, subscriptions, in-app purchases or ads. No features locked behind anything. What you see here is the whole launcher.

The [AGPL-3.0](LICENSE) license backs that up: you can use it, study it, change it and share it, and whoever distributes a modified version has to share its source under the same terms.

The bundled fonts keep their own licenses (SIL Open Font License or Apache 2.0).

## Project status

The current version is `0.2.0`, with a roomier Flow that you can edit right on its branches. FlowLauncher is still young though, so you may run into some rough edges. I develop it and try it on a Motorola Edge 50 Neo, so reports from other screen sizes and manufacturers are especially useful.

## Languages

The app currently speaks:

- English
- Italian

It follows the language of your phone, and from Android 13 you can also choose it just for this app.

More languages will come soon, but they're not at the top of the list: fixing functional bugs and other more important things go first. If you'd like to take care of one anyway, copy `src/app/src/main/res/values/strings.xml` into a `values-<language>` folder, translate it and open a pull request.

## Contributing

Every improvement and every request is welcome.

- Found a bug? [Open an issue](../../issues). Tell me the phone, the Android version and how to reproduce it.
- Have an idea, or a doubt about how something should work? [Start a discussion](../../discussions).
- Want to write the code yourself? [Send a pull request](../../pulls). For bigger changes let's talk about it first, so nobody wastes time.

If you only try it and tell me what felt awkward under your thumb, that helps a lot too. Hands are different, and I only have mine.
