# RAM Monitor

Lightweight Android RAM monitor. Java 7, no XML layouts, no AppCompat.

**Package:** `com.dlna.memory`  
**Version:** 6.1.24 (versionCode 398)  
**SDK:** min 16 / target 29

---

## Screenshot

![Screenshot](screenshot_1.png)

---

## Features

- Full-screen **RAM MONITOR** (black background, centered canvas)
- Device RAM: **Total / Used / Free** in MB, plus GB and KB lines
- 20-cell usage bar and percent
- Color shifts green → yellow → red with usage
- Status from **EXCELLENT** through **CRITICAL — Low memory**
- App RAM from `/proc/self/status` `VmRSS`, plus heap **Max**
- Low-RAM threshold (`ActivityManager.MemoryInfo.threshold`)
- Low-RAM device flag (`isLowRamDevice`, API 19+)
- Device info: model, Android version, manufacturer
- Polls every **90 ms** on a background thread; the UI redraws only when values change
- Screen stays on while the activity is resumed

---

## Layout

```
AndroidManifest.xml
src/com/dlna/memory/MainActivity.java    all classes in one file
README.md
```

UI is drawn in code (`RootView`). There are no `res/layout` XML files.

Classes in `MainActivity.java`: `MainActivity`, `MemoryFetcher`, `MemFormatter`, `RootView`, `ColorHelper`, `StaticTexts`.

---

## Permissions

None. The manifest declares no storage, network, or special permissions.

---

## Build

Sources compile with `javac` against **Maven Android API stubs** (API 16–29). No Android SDK or Gradle project is included.

1. Fetch the API 29 stubs JAR (`org.robolectric:android-all:10-robolectric-5803371`) from Maven and put `MainActivity.java` on the classpath with it.
2. Package compiled DEX classes + `AndroidManifest.xml` + `res/` (app icon) into an APK.
3. Sign the APK.

Alternatively, you can build the application directly via **Code Studio** (available on Google Play).

`minSdkVersion` 16, `targetSdkVersion` 29.

---

## Usage

Open the app. Figures update by themselves. Close or leave the screen to stop polling.

Used RAM is `totalMem − availMem`. App RAM is process `VmRSS`.

---

## License

MIT. See `LICENSE` in the repository.
