# TezLoad — Smart Ad-Free Browser & IDM Multi-Thread Download Manager (Hinglish)

**TezLoad** ek complete **Android Kotlin + Jetpack Compose** app project hai jisme **Brave-style Ad/Popup/Redirect Blocker**, **Smart Media Link Sniffer**, aur **IDM-style 16-Thread Fast Download Manager** shamil hai.

---

## Bina Phone Par Kuch Install Kiye Online Free `.apk` Kaise Banayein (GitHub Actions)

Aapke phone ki RAM/CPU bilkul use nahi hogi — saara compile kaam GitHub ke cloud server par free mein hoga:

1. **GitHub Account Banayein / Login Karein**:
   - Mobile browser mein https://github.com kholein aur free account sign-in karein.
2. **Nayi Repository Banayein**:
   - `+` → **New repository** par tap karein.
   - Naam rakhein `TezLoad` (Public ya Private kuch bhi) aur **Create repository** dabayein.
3. **Project Files Upload Karein**:
   - Termux se git push kar sakte hain, YA browser mein **uploading an existing file** par tap karke `TezLoad` folder ki saari files (`.github/workflows/build-apk.yml` samet!) upload karein aur **Commit changes** dabayein.
   - *Tip:* Agar browser upload mein `.github` hidden folder nahi dikhe, toh GitHub par **Add file → Create new file** mein filename `.github/workflows/build-apk.yml` type karke uska content paste kar dein.
4. **Cloud Build Chalayein**:
   - Repository ke **Actions** tab mein jayein.
   - **Build TezLoad Debug APK** workflow automatically chal padega (ya **Run workflow** button dabayein).
   - 3–5 minute mein build green tick (`✓`) ke saath complete ho jayega.
5. **Ready APK Download Karein**:
   - Us completed workflow run par click karein → neeche **Artifacts** section mein **`TezLoad-debug-apk`** milega.
   - Tap karke zip download karein, extract karein, aur andar maujood `app-debug.apk` ko phone par install kar lein!

---

## Android Studio Mein Chalane Ke Liye

1. Android Studio mein **File → Open** karke `TezLoad` folder select karein.
2. Gradle Sync complete hone ke baad phone/emulator par **Run** dabayein.
3. **Min SDK**: Android 8.0 (API 26) • **Target SDK**: Android 15 (API 35).
