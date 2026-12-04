Budget with envelopes
======================================
Take control of your money. It's easy.
--------------------------------------

Avoid overdraft fees, unexpected shortages, the minimum payment treadmill, and that sinking dread when you realize you actually couldn't afford to go out.

That's what Budget is for, and it's easy. You put money into the envelopes at payday, and take it out as you spend. An envelope can represent anything — a bank account, money set aside for groceries, or the cash you're saving to buy that new Android phone off-contract. Think of a checkbook, only more flexible.

Managing money is a drag, but it doesn't have to be painful or difficult.


## Android app

Budget runs on Android 6.0 and later and targets Android 16.

- Drag the dashed circle beside an envelope’s balance onto another envelope, then enter the amount and description. Tap the circle to choose a destination from a list.
- Open **Settings → AMOLED mode** to use a pure black background.
- Press and hold an envelope and choose **Move up** or **Move down** to change its position.
- To remove an envelope, press and hold its card, select **Delete**, and confirm.
- Use **Settings → Import** or **Export** to open or save budget files through Android's document picker.

## Build from source

Install JDK 17, Android SDK Platform 36, and Android SDK Build-Tools 36.0.0. Set
`ANDROID_HOME` to your SDK location (or configure the SDK in Android Studio).

```sh
./gradlew assembleDebug
./gradlew assembleRelease
```

Find the APKs under `build/outputs/apk/`. The release build is unsigned. Sign it
using your release key before distributing it. Reuse the same key for updates.

### Install or update the fork

The signed release APK installs as **Budget** using the same app ID
as this fork’s original side-by-side APK. It can coexist with the upstream
Budget app. To transfer transaction history from the upstream app, export a
CSV there and import it into this app.

The CSV carries transaction history by envelope name. It omits envelope
colors, last-paycheck amounts, and recurrence settings.
