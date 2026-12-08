# Monthly Bills v2 – Android

A native, offline-first Android recurring-bills tracker built with Kotlin, Jetpack Compose and Room.

## Premium UI refresh (v2.4)

- Refined navy and emerald financial overview with payment progress
- Cleaner typography, elevated cards, rounded controls and status chips
- Updated light and dark colour palettes
- Improved empty state and bill cards

## Features
- Add, edit and delete recurring monthly bill templates
- Each active bill automatically appears for each calendar month; payment status is tracked independently per month (no duplicate bill records are needed)
- Variable monthly amounts: set a month-specific amount for bills such as electricity and water while retaining a default amount for future months
- Flexible reminders: configurable notifications 5 days before, 1 day before and on the due date
- Search by bill name or category; filter by category and Paid, Pending or Overdue status
- System, Light and Dark appearance modes
- Optional biometric app lock using supported biometrics, with device PIN/password fallback
- Dashboard with monthly expected total and paid amount
- Payment history retained across months, including the amount actually paid
- Categories, due day and optional notes
- INR display and local Room database; no account or internet connection required for core features

## Upgrade and existing data
This version includes a Room database migration from v1 to v2. Existing bills and payment history are preserved when the app is upgraded over the previous installation. Uninstalling the app may remove its local database unless you have made a device backup.

## Build locally
Requirements: Android Studio with JDK 17 and Android SDK 36.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Build from GitHub
1. Extract this ZIP and open a terminal in the project folder.
2. Push the project to your GitHub repository:

```bash
git init -b main
git add .
git commit -m "Upgrade Monthly Bills to v2"
git remote add origin https://github.com/YOUR_USERNAME/MonthlyBills-Android.git
git push -u origin main
```

3. Open the repository on GitHub → **Actions**.
4. Select the latest **Build Monthly Bills APK** workflow run.
5. Download the `monthly-bills-debug-apk` artifact and extract `app-debug.apk`.

Every push to `main` triggers an APK build automatically.

## Notes and limitations
- WorkManager runs the reminder check approximately once per day. Android may defer background work, so notifications are not guaranteed at an exact minute.
- Notification permission must be granted on Android 13 and newer.
- Biometric lock requires the device to have secure screen lock and an enrolled supported biometric or device credential. The lock is applied when the app is launched; this version does not lock instantly on every app background transition.
- Debug APK is for personal testing. A signed release APK requires a signing key and GitHub repository secrets.


### App icon (v2.3)
The launcher icon is included in all standard Android density folders and as an adaptive icon for supported Android launchers.
