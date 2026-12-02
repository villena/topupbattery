# Privacy Policy

**Last updated:** December 2026

TopUp Battery ("the App") is an independent, open-source utility for Google Pixel devices. Your privacy is fundamental to how the App is designed.

## 1. Data Collection
TopUp Battery **does not collect, store, transmit, or share** any personal data, usage analytics, crash reports, device identifiers, or telemetry.

- The App does **not** include any third-party analytics, advertising, or tracking SDKs.
- The App does **not** request the `INTERNET` permission and makes **no network connections** on its own.

## 2. Local Storage
All app state is stored strictly locally on your device using Android `SharedPreferences` (`charge_limit_prefs`), including:
- The active 24-hour 100% charge override deadline (if any).
- Your previous battery optimization state so it can be restored automatically.
- User preferences (such as keeping Adaptive Charging enabled during an override, Quick Settings tile status, and welcome notice acceptance).

This data never leaves your device and is deleted if you clear the App's data or uninstall the App.

## 3. Permissions Used
- **`WRITE_SECURE_SETTINGS`** *(required)*: Used solely to read and update Android's native charging optimization settings (`charge_optimization_mode` and `adaptive_charging_enabled`) between the 80% limit and a temporary 100% charge.
- **`POST_NOTIFICATIONS`** *(optional)*: Used solely to display the active 24-hour 100% charge countdown notification and alert you if system battery settings are changed manually while the timer is active.
- **Shizuku** *(optional, one-time setup)*: Used only if you choose to grant `WRITE_SECURE_SETTINGS` directly on-device without a PC.

## 4. Diagnostic Information
The **Permissions & system** dialog includes a **Copy diagnostic info** button. When tapped, it copies technical device and app state information (device model, Android version, security patch, permission status, and battery setting values) to your local clipboard. Nothing is sent automatically; it is only shared if you choose to paste it (for example, when reporting an issue on GitHub).

## 5. External Links
The App contains links to external web pages (such as the GitHub repository, license, and this privacy policy). Opening these links leaves the App and uses your device's web browser, which is governed by its own privacy practices.

## 6. Changes to This Policy
Any updates to this Privacy Policy will be published in this file in the project repository.
