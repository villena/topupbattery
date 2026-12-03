# TopUp Battery — User Guide

Need to charge your Pixel to **100%** for a trip or a long day without forgetting to turn your **80% limit** back on? TopUp Battery handles it for you automatically.

---

## 1. Install the App
1. Download the latest `.apk` from [GitHub Releases](https://github.com/villena/topupbattery/releases) on your Pixel.
2. Tap the file to install it (allow **Install unknown apps** if your browser asks).

---

## 2. One-Time Setup (No PC Needed)
Android requires a one-time permission before the app can change your charging limit:

1. Install and start **Shizuku** from Google Play.
2. Open **TopUp Battery**, read the welcome notice, and tap **Accept and continue**.
3. Tap **Open Shizuku** (if Shizuku isn't running yet) or **Grant with Shizuku**.

> Once granted, you don't need to keep Shizuku running for daily use.  
> *(Prefer using a PC with ADB? See the [technical docs](docs/docs.html#setup) or [README](README.md#setup)).*

---

## 3. Daily Use
1. Open **TopUp Battery** and tap **Charge to 100% for 24 hours**.
2. *(Optional)* Turn on **Keep Adaptive Charging** if you want your Pixel to still pace overnight charging while allowing 100%.
3. After **24 hours**, your Pixel automatically goes back to the **80% limit**.

### Want to stop early?
Tap **Cancel and return to 80%** in the app, in the notification, or from the Quick Settings tile.

### Quick Settings Shortcut
After setup, tap **Add Quick Settings tile** on the main screen to pin **Charge 100%** to your notification shade. Once added, that setup card disappears automatically.

---

## 4. Changing Your Charging Mode
Need to switch between **Limit to 80%**, **Adaptive charging**, and **Off**?

- Always tap the **Charging optimization** card inside **TopUp Battery** instead of Android System Settings.
- That keeps the app in sync without needing Shizuku running in the background.
