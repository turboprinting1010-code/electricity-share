# Electricity Share — Native Android App (Kotlin + Jetpack Compose)

This is a native Android application built with Kotlin and Jetpack Compose (not a website or browser app). It splits one main electricity meter bill between two shop sub-meters. It works offline and stores records in a local SQLite database.

## Included features

- Monthly bill entry: billing month, main-meter total bill, and main-meter total units.
- Two sub-meter readings: previous reading and current reading for each shop.
- First month: enter both starting/previous readings once.
- Following months: previous readings are filled automatically from the latest earlier saved month.
- Automatic calculation of each shop's consumption and its share of the main-meter units and total bill.
- The difference between main-meter units and combined sub-meter units is distributed by the same consumption ratio.
- Custom shop names.
- Month-wise history, edit and delete.
- Delete a month's record and enter its readings again; later months' previous readings are recalculated.
- A simple red/white bill summary showing only total bill, total units, and each shop's bill and units.
- PDF generation and Android share sheet.
- Local SQLite persistence; Android Auto Backup is enabled in the manifest for supported device backup settings.

## Allocation formula

Let `u1 = shop1_current - shop1_previous` and `u2 = shop2_current - shop2_previous`.

- Shop 1 share = `u1 / (u1 + u2)`
- Shop 2 share = `u2 / (u1 + u2)`
- Each shop's bill and allocated main-meter units are calculated using that share.
- Any rounding remainder is assigned to Shop 2 so totals always equal the main-meter bill and units.
- If both sub-meters have zero consumption, the app uses a 50/50 split.

Example: shop readings consume 600 and 400 units, while the main meter records 1,100 units and the bill is Rs. 15,000. The result is Shop 1: 660 allocated units and Rs. 9,000; Shop 2: 440 allocated units and Rs. 6,000.

## Build the APK on Windows

1. Install the current stable Android Studio and Android SDK Platform 35.
2. Install JDK 17 (Android Studio's bundled JBR is also suitable).
3. Extract this ZIP.
4. In Android Studio, choose **Open** and select the `ElectricityShare` folder (the one containing `settings.gradle.kts`).
5. Allow Gradle sync and install any requested Android SDK components.
6. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
7. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
8. Transfer that APK to your Android phone, allow installation from that source if Android asks, and install.

Alternative: if Gradle 8.9 and JDK 17/21 are installed and available on PATH, run `BUILD_APK_WINDOWS.bat` from the project folder.

## App details

- App name: Electricity Share
- Application ID: `com.turbo.electricityshare`
- Version: `1.0.0`
- Minimum Android: 6.0 (API 23)
- Compile/target SDK: 35

## Important testing notes

This source project is ready to open in Android Studio. The current build environment does not include the Android SDK or Gradle, so an APK could not be compiled or run on a device here. Install and test the generated APK on your phone. Check first-month starting readings, a normal next-month carry-forward, editing an older month, deleting/re-entering a month, custom shop names, and PDF sharing.


## Android device compatibility

- Native Android UI; no browser, hosting, or internet connection is required for daily use.
- Minimum supported Android version: Android 6.0 (API 23).
- Designed for phones in portrait orientation and uses Android system-window insets.
- Records are stored locally on the phone in SQLite.
- Internet is only needed on the development computer to download Android Gradle/SDK dependencies during the first Android Studio build.

## Build and install on a phone

1. On a Windows PC, install Android Studio and use its bundled JDK.
2. In Android Studio, open this `ElectricityShare` project folder.
3. Install Android SDK Platform 35 when Android Studio prompts.
4. Let Gradle sync complete.
5. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. Copy `app/build/outputs/apk/debug/app-debug.apk` to the Android phone and install it.
7. On the phone, allow installation from the file manager/browser if Android asks.

The APK has not been compiled or device-tested in this environment; Android Studio is required for that final build step.
