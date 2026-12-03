<p align="center">
  <img src="docs/icon.svg" width="96" height="96" alt="TopUp Battery icon" />
</p>

<h1 align="center">
  <img src="docs/title-dark.svg#gh-dark-mode-only" width="320" alt="TopUp Battery for Pixel" />
  <img src="docs/title-light.svg#gh-light-mode-only" width="320" alt="TopUp Battery for Pixel" />
</h1>

<p align="center">
  <a href="https://github.com/villena/topupbattery/releases"><img src="https://img.shields.io/github/v/release/villena/topupbattery?include_prereleases&style=for-the-badge&label=Release&color=16a34a" height="22" alt="Latest Release" /></a>
  <a href="https://villena.github.io/topupbattery/"><img src="https://img.shields.io/badge/Website-Docs%20%26%20Guide-2563eb?style=for-the-badge&logo=googlechrome&logoColor=white" height="22" alt="Website" /></a>
  <img src="https://img.shields.io/badge/Android-15%2B%20(API%2035%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white" height="22" alt="Android 15+" />
  <img src="https://img.shields.io/badge/Root-Not%20Required-0ea5e9?style=for-the-badge" height="22" alt="No Root Required" />
  <a href="https://github.com/villena/topupbattery/blob/main/LICENSE"><img src="https://img.shields.io/github/license/villena/topupbattery?style=for-the-badge&label=License" height="22" alt="License" /></a>
  <a href="https://github.com/villena/topupbattery/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/villena/topupbattery/ci.yml?style=for-the-badge&label=CI" height="22" alt="CI" /></a>
  <a href="https://www.buymeacoffee.com/tu-usuario"><img src="https://img.shields.io/badge/Buy%20Me%20a%20Coffee-Support-FFDD00?style=for-the-badge&logo=buymeacoffee&logoColor=000000" height="22" alt="Buy Me a Coffee" /></a>
  <a href="https://paypal.me/tu-usuario"><img src="https://img.shields.io/badge/PayPal-Donate-0070BA?style=for-the-badge&logo=paypal&logoColor=white" height="22" alt="PayPal Donate" /></a>
</p>

An independent Android utility for Google Pixel devices that lets you temporarily override the native **80% charging limit** to **100% for 24 hours**, then automatically restores your previous charging optimization setting.

<p align="center">
  <a href="https://github.com/villena/topupbattery/releases"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" height="48" alt="Get it on GitHub" /></a>
  <a href="#"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="48" alt="Get it on Google Play (Coming soon)" /></a>
  <a href="#"><img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" height="48" alt="Get it on F-Droid (Coming soon)" /></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.villena.topupbattery%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fvillena%2Ftopupbattery%22%2C%22author%22%3A%22villena%22%2C%22name%22%3A%22TopUp%20Battery%22%7D"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="48" alt="Get it on Obtainium" /></a>
  <br />
  <sub>Google Play &amp; F-Droid — Coming soon</sub>
</p>


## How It Works
Pixel phones running Android 15+ include a native **Limit to 80%** charging optimization setting (`charge_optimization_mode`), but disabling it manually in System Settings leaves it off until you remember to turn it back on. TopUp Battery automates the round-trip safely:

1. **Grant once:** Authorize `WRITE_SECURE_SETTINGS` once via **Shizuku** (on-device, no PC) or **ADB**. No root access is required, and Shizuku does not need to stay running afterward.
2. **Tap for 100%:** When the 80% limit is active, tap the button in the app—or the **Charge 100%** Quick Settings tile—to save your current battery settings and temporarily allow charging to 100% (optionally keeping **Adaptive Charging** enabled).
3. **Automatic 24h restore & safeguards:** A `WorkManager` task (`ResetChargeLimitWorker`) automatically restores your 80% limit after 24 hours. Use TopUp Battery's built-in **Charging optimization** screen (the **Charging optimization** card) to switch between *Limit to 80%*, *Adaptive charging*, and *Off* so the app always stays in sync (Android restricts reading manual changes made in System Settings unless Shizuku is running).

## Features
- **One-tap 24-hour 100% charge:** Temporarily switches off the 80% limit (optionally keeping Adaptive Charging enabled) and restores it automatically after 24 hours.
- **Built-in Charging Optimization Screen:** Replicates Pixel's Charging optimization settings (accessible via the the **Charging optimization** card) so you can switch between *Limit to 80%*, *Adaptive charging*, and *Off* directly inside the app.
- **Quick Settings Tile:** Enable or cancel the 24-hour 100% charge directly from your Pixel's Quick Settings panel.
- **Live Notification Countdown:** Shows the remaining time with a quick **Cancel and return to 80%** action.
- **External Change Detection:** When Shizuku is active (or on compatible builds), automatically cancels the override and notifies you if you manually change battery settings in Android Settings while the timer is active.
- **Reactive Battery Illustration:** Visualizes the current charging limit state (80% limit active, animating 80% → 100%, or disabled).
- **Per-app Language Support:** English (default) and Spanish (`values-es`).

## Requirements
- Google Pixel device with Android's native 80% charging limit (`charge_optimization_mode`).
- Android 15 or newer (`minSdk = 35`).
- `WRITE_SECURE_SETTINGS` permission (granted once via **Shizuku** or **ADB**; root is **not** required).

## How to Install
1. Download the latest `.apk` from [GitHub Releases](https://github.com/villena/topupbattery/releases) on your Pixel.
2. Open the downloaded `.apk` and allow **Install unknown apps** for your browser or file manager if prompted.
3. Complete the one-time permission step in **Setup** below.

## Setup
Android restricts `WRITE_SECURE_SETTINGS` from being granted via standard runtime dialogs. Grant it once using either method:

1. **Shizuku (on-device, no PC):** Install and start Shizuku, then tap **Open Shizuku** / **Grant with Shizuku** in the App. Once granted, Shizuku does not need to remain running for daily use (only if you want the app to read manual battery changes made in Android System Settings).
2. **ADB (from PC):** Enable USB or Wireless debugging in Developer options and run:
   ```bash
   adb shell pm grant io.github.villena.topupbattery android.permission.WRITE_SECURE_SETTINGS
   ```

## Building & Testing
- **Build debug APK:**
  ```bash
  ./gradlew assembleDebug
  ```
- **Run local unit tests (JVM / Robolectric):**
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Run instrumented UI tests (connected device or emulator):**
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```

## Disclaimer
TopUp Battery is an independent tool and is **not affiliated with Google LLC**. Use it at your own risk; the developer is not responsible for any changes in system or battery behavior. Because the App relies on internal Android system settings, a future Android update from Google could change or remove the behavior of those parameters.

## Support
If you find TopUp Battery useful, you can support its development:

<p>
  <a href="https://www.buymeacoffee.com/usuario">
    <img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" height="36" alt="Buy Me A Coffee" />
  </a>
  &nbsp;&nbsp;
  <a href="https://paypal.me/usuario">
    <img src="https://img.shields.io/badge/PayPal-Donate-0070BA?style=for-the-badge&logo=paypal&logoColor=white" height="36" alt="PayPal Donate" />
  </a>
</p>

## License
TopUp Battery is dual-licensed:
- **Open Source:** Licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE).
- **Commercial:** Proprietary/closed-source licensing is available upon request — see [COMMERCIAL-LICENSE.md](COMMERCIAL-LICENSE.md).
