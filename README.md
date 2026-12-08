# Monthly Bills – Android

A native Android recurring-bills tracker built with Kotlin, Jetpack Compose and Room.

## Features
- Add, edit and delete recurring monthly bills
- Dashboard with monthly recurring total, paid total and pending count
- Track a bill as paid for the current month; undo if needed
- Local payment history retained across months
- Categories, due day and optional notes
- Offline-first local Room database
- INR display

## Build locally
Requirements: Android Studio with JDK 17 and Android SDK 36.

```bash
gradle assembleDebug
```

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Build from GitHub
1. Create a GitHub repository named `MonthlyBills-Android`.
2. Extract this ZIP and open a terminal in the project folder.
3. Run:

```bash
git init -b main
git add .
git commit -m "Initial Monthly Bills Android app"
git remote add origin https://github.com/YOUR_USERNAME/MonthlyBills-Android.git
git push -u origin main
```

4. Open the repository on GitHub → **Actions**.
5. Select **Build Monthly Bills APK** and wait for the workflow to finish.
6. Open the completed workflow run and download the artifact named `monthly-bills-debug-apk`.
7. Extract the artifact ZIP to get `app-debug.apk`, then install it on your Android phone.

Every push to `main` also triggers an APK build automatically.

## Notes
- Bills and payment history are stored locally on the device.
- This initial version records payment status per calendar month.
- Requests notification permission at first launch and schedules a daily background check for bills due in 5 days. Android WorkManager may run the check later than the exact clock time.
- Debug APK is suitable for personal testing. A signed release APK requires a signing key and GitHub repository secrets.
