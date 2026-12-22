# 🔐 D Locker — Your Personal Document Vault

A modern, zero-knowledge personal document vault for Android built with **Kotlin** and **Jetpack Compose**. Engineered with mandatory **`.dloc` AES-256-GCM** end-to-end encryption, strictly in-app offline viewers, modern **Quick View Cards**, inbuilt **`llamaindex/OCRia-nano v1.5.1`** offline OCR, single-folder Google Drive sync (`My Drive / D-Locker`), **Biometric + PIN** security, and automated daily **12:00 AM GitHub** update checking and installation.

---

## 📖 About The Project

**D Locker** (*Your Personal Document Vault*) is a standalone, offline-first personal document management and encryption platform designed for users who demand complete privacy without sacrificing convenience across devices.

Equipped with **Google Tink Streaming AEAD** encryption, an inbuilt **ONNX Runtime CPU** OCR engine, and a 4-theme Material 3 visual system, D Locker securely stores, organizes, and renders your critical personal records—from vehicle RCs and insurance policies to IDs, spreadsheets, and presentations—while keeping every synced file strictly encrypted.

Whether accessing offline documents in a low-signal area, syncing seamlessly across multiple devices via a single canonical Google Drive folder, or scanning documents for instant Quick View metadata extraction, D Locker guarantees zero-knowledge protection and 100% in-app viewing with no external app handoffs.

---

## ✨ Comprehensive Feature Details

### 🛡️ 1. Strict `.dloc` End-to-End Encryption
* **Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`):** Memory-safe chunked AES-256-GCM encryption protecting documents of any size before they touch storage or the cloud.
* **Mandatory Cloud & Synced-Offline E2EE:** Every file uploaded to Google Drive and every synced-offline copy stored in your local SAF folder is strictly encrypted as `.dloc` and cannot be disabled.
* **Optional Local-Only Plain Mode:** Dedicated **Local-Only** folders (never synced to Google Drive) encrypt as `.dloc` by default, with an optional toggle to store plain readable files strictly for non-synced local storage.
* **Master Passphrase Protection:** Zero-knowledge key architecture ensuring your cloud files remain completely unreadable outside D Locker.

### 📄 2. Original Format Preservation & Strictly In-App Viewing
* **Exact Format Integrity:** Every uploaded file is preserved in its exact original format (`.pdf`, `.doc`, `.docx`, `.xls`, `.xlsx`, `.csv`, `.ppt`, `.pptx`, images, and text) inside `.dloc`.
* **100% In-Memory Decryption:** Encrypted `.dloc` files are decrypted strictly in-memory when opened—never leaving unencrypted temporary files behind on disk.
* **Zero External Handoffs:** All supported document types render natively 100% inside D Locker with zero external `ACTION_VIEW` intents.
* **Personalized Display Names:** Assign custom human-friendly labels to any document (e.g., `Papa Bike RC`) while keeping its encrypted backend filename untouched.

### 🧠 3. Modern Quick View Cards & Inbuilt `llamaindex/OCRia-nano v1.5.1`
* **100% Offline CPU OCR:** Powered by bundled **`llamaindex/OCRia-nano v1.5.1`** ONNX Runtime models running locally on-device with no cloud APIs, GPU requirements, or background daemons.
* **Auto-Scan & Batch-Scan:** Automatically extract key fields on new uploads or batch-scan already-uploaded documents anytime.
* **Editable Quick View Cards:** Add, edit, or delete manual metadata fields directly on each document's Quick View Card for instant at-a-glance reference.
* **Global Quick View Toggle:** Enable or disable Quick View Cards globally anytime from **Settings**.

### ☁️ 4. Single Canonical Google Drive Sync (`My Drive / D-Locker`)
* **Native Google Sign-In:** Uses the non-sensitive `auth/drive.file` scope for clean, serverless cloud authentication.
* **Unified Multi-Device Folder:** Converges all signed-in devices onto a single canonical `My Drive / D-Locker` folder for effortless cross-device access.
* **Selective Offline SAF Access:** Mirror selected folders offline to your device while keeping Google Drive as your encrypted cloud hub.

### 🔒 5. Biometric, PIN & Anti-Screenshot Security
* **Flexible Authentication:** Add, change, remove, or toggle **Biometric** (Fingerprint / Face Unlock) and **PIN** login alongside your **Master Passphrase** anytime.
* **Anti-Screenshot Protection (`FLAG_SECURE`):** Prevents unauthorized screenshots, screen recordings, and hides sensitive vault previews in Android's Recent Apps switcher.

### 🎨 6. 4-Theme Jetpack Compose Design System
* **Curated Built-In Palettes:** Seamlessly switch between **Cyber-Vault Blue**, **Daylight Emerald**, **Sunset Amber**, and **Nordic Forest**.
* **Modern Material 3 UI:** Clean Bento-inspired layout, crisp typography, and adaptive dark/light surfaces engineered for readability indoors and outdoors.

### 🔄 7. Automated Daily GitHub Updates
* **Scheduled 12:00 AM Checks:** Uses Android `WorkManager` to check `version.json` in this repository once daily at 12:00 AM.
* **Direct In-App Download & Install:** Automatically notifies you when a new release is available and downloads & installs the signed APK directly inside the app.
* **On-Demand & Toggleable:** Trigger an instant check via **Settings → App Updates → Check for Updates Now**, or disable automatic checks anytime.

---

## 📊 Feature & Security Matrix

| Feature / Capability | Description | Mode / Engine | Configurable |
| :--- | :--- | :--- | :--- |
| **Cloud & Synced E2EE** | Mandatory `.dloc` encryption for Drive & synced-offline SAF | Google Tink `AES256_GCM_HKDF_1MB` | Always ON (Mandatory) |
| **Local-Only Storage** | Non-synced local vault folders | `.dloc` E2EE / Plain File | Per-Folder Toggle |
| **In-App Viewers** | Native offline rendering (PDF, Office, CSV, Images, Text) | In-Memory Decryption (Zero `ACTION_VIEW`) | Built-In |
| **Offline OCR** | Structured text & metadata extraction | `llamaindex/OCRia-nano v1.5.1` (ONNX CPU) | Auto-Scan / Batch-Scan |
| **Quick View Cards** | Pin, add, edit, and delete extracted & manual fields | On-Device Metadata | Global ON/OFF Toggle |
| **Google Drive Sync** | Single canonical `My Drive / D-Locker` folder | Native Google Sign-In (`auth/drive.file`) | Multi-Device Sync |
| **App Security** | Biometric, PIN, Master Passphrase & `FLAG_SECURE` | AndroidX Biometric + Keystore | Add / Change / Toggle |
| **Theme Engine** | Cyber-Vault Blue, Daylight Emerald, Sunset Amber, Nordic Forest | Jetpack Compose Material 3 | Settings → Appearance |
| **Auto-Updater** | Daily 12:00 AM GitHub `version.json` check & APK install | Android `WorkManager` | Auto Toggle + Manual Check |

---

## 🚀 Download & Installation

### Option A: Pre-Built Android APK (Recommended)

Download the latest signed Release APK directly from the GitHub Releases page:

* 📦 **Latest Release:** [Download D Locker Releases](https://github.com/Ronak-Patra/D-Locker/releases)

1. Download `D-Locker-vX.X.X-release.apk` on your Android device.
2. Open the APK and allow **Install from Unknown Sources** if prompted.
3. Launch **D Locker**, set up your Master Passphrase / Biometric lock, and sign in with Google Drive.

### Option B: Building from Source

#### Prerequisites
* **Android Studio:** Latest stable release (Kotlin + Gradle support)
* **JDK:** Version 17 or higher
* **Android Device / Emulator:** Android 10+ recommended

#### 1. Clone the Repository
```bash
git clone [https://github.com/Ronak-Patra/D-Locker.git](https://github.com/Ronak-Patra/D-Locker.git)
cd D-Locker
```

#### 2. Build the Signed Release APK
```powershell
.\gradlew.bat assembleRelease
```

The compiled APK will be generated in `app/build/outputs/apk/release/`.

---

## 🔄 Publishing a New Update (Auto-Updater Workflow)

1. Increment `versionCode` and `versionName` in `app/build.gradle.kts` and build the signed Release APK:
   ```powershell
   .\gradlew.bat assembleRelease
   ```
2. Create a new GitHub Release on [https://github.com/Ronak-Patra/D-Locker/releases](https://github.com/Ronak-Patra/D-Locker/releases) (e.g., tag `v1.5.1`) and upload the signed APK (e.g., `D-Locker-v1.5.1-release.apk`).
3. Update `version.json` on the `main` branch with the new `versionCode`, `versionName`, `changelog`, and matching `apkUrl`:
   ```json
   {
     "versionCode": 2,
     "versionName": "1.5.1",
     "changelog": "What changed in v1.5.1",
     "apkUrl": "[https://github.com/Ronak-Patra/D-Locker/releases/latest/download/D-Locker-v1.5.1-release.apk](https://github.com/Ronak-Patra/D-Locker/releases/latest/download/D-Locker-v1.5.1-release.apk)"
   }
   ```
4. Every installed copy of **D Locker** will detect the update automatically at **12:00 AM** (or immediately via **Settings → App Updates → Check for Updates Now**) and download & install the APK directly inside the app!

---

## 🛠️ Built With

* **Core UI:** Kotlin & Jetpack Compose (Material 3)
* **Encryption:** Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`) & Android Keystore
* **Offline OCR:** `llamaindex/OCRia-nano v1.5.1` via ONNX Runtime Android (CPU)
* **Cloud Sync & Auth:** Google Drive API (`auth/drive.file`) & Native Google Sign-In
* **Security:** AndroidX BiometricPrompt, PIN Lock & `FLAG_SECURE`
* **Background Tasks:** Android `WorkManager` (Daily 12:00 AM GitHub Update Checker)
* **Storage:** Android Storage Access Framework (SAF) & Local Database

---

## 📚 Documentation

* **Full Product & Technical Blueprint:** [`SPECIFICATION.md`](SPECIFICATION.md)

---

## ⚖️ Disclaimer

> [!NOTE]
> **D Locker** uses strict zero-knowledge client-side encryption (`.dloc`). Because your Master Passphrase and encryption keys are never stored on any external server, losing your Master Passphrase will permanently prevent decryption of your `.dloc` files. Always keep a secure backup of your passphrase.
