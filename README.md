# TezLoad Lite — Smart Ad-Free Browser & IDM Multi-Thread Download Manager

**TezLoad Lite** ek **Android Kotlin + Jetpack Compose** app hai jisme **Brave-style Ad/Popup/Redirect Blocker**, **Ad-Free Web Preview / WebView Browser**, **Smart Media Link Sniffer**, aur **IDM-style 1–16 Thread Fast Download Manager** shamil hai.

> ✅ **Kisi server ki zarurat nahi:** Saara adblocking, web preview aur downloading app ke andar hi hota hai. Internet connection sirf websites aur downloads ke liye chahiye.

---

## Ready APK Download Karein (GitHub Releases)

**Release:** https://github.com/mahesh1111567/TezLoad/releases/latest

- `TezLoad-Lite.apk` — release build (recommended)
- `TezLoad-Lite-debug.apk` — debug build

Android 8.0 (API 26) ya upar install karein.

---

## Features

- **Ad / Popup / Redirect Shield** — Strict / Standard / Off modes, custom domain blocklist, site whitelist, live blocked stats
- **Ad-Free Web Preview + Full Browser** — WebView browser with ad-block filtering, desktop mode, bookmarks, back/forward/reload
- **Media Link Sniffer** — Network + DOM scan se MP4/MKV/ZIP/APK links auto-detect, quality/size badge
- **Multi-Thread IDM Downloader** — 1–16 parallel HTTP Range workers, Pause/Resume, SQLite checkpoints, live speed/ETA notification
- **Smart Categorizer** — Files `/sdcard/Download/TezLoad/` ke andar `Movies_Videos`, `Music_Audio`, `APKs_Apps`, `Archives_Zip`, `Documents`, `Others` folders mein save

---

## GitHub Actions Se APK Build / Release

`.github/workflows/build-apk.yml` push ya manual **Run workflow** par:

1. JDK 17 + Android SDK 35 + Gradle 8.10.2 setup karta hai
2. `gradle assembleDebug assembleRelease` chala kar dono APK banata hai
3. APK ko Actions Artifacts (`TezLoad-Lite-apk`) mein upload karta hai
4. **GitHub Release** (`v1.0.0`) par `TezLoad-Lite.apk` aur `TezLoad-Lite-debug.apk` attach karta hai

---

## Local Development

Android Studio mein is folder ko open karein aur `Run` dabayein, ya:

```bash
gradle assembleDebug
```
