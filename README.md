# 🔐 D Locker — Your Personal Document Vault

A modern, offline-first personal document vault for Android built with **Kotlin** and **Jetpack Compose (Material 3)**. Engineered with a next-gen glassmorphic UI, end-to-end client-side encryption, strictly in-app offline viewers for all formats, **Quick View Cards** powered by inbuilt **`llamaindex/OCRia-nano v1.5.1`**, tag-backed folders with complete Add/Edit/Delete controls, automatic folder-mirrored **Google Drive Sync** (`My Drive / D-Locker`), and **Biometric HUD + Circular Glass PIN** security.

---

## 📖 About The Project

**D Locker** (*Your Personal Document Vault*) is a standalone personal document management and private vault app designed for users who want strong zero-knowledge privacy without sacrificing speed, visual polish, or multi-device convenience.

From vehicle RC books and insurance policies to ID cards, Word/Excel spreadsheets, PDFs, and presentations, D Locker keeps every uploaded document in its exact original format, renders everything strictly inside the app with zero external handoffs, extracts searchable metadata 100% offline on CPU, and automatically mirrors your folder hierarchy—including uploads, moves, renames, restores, and deletions—inside a single canonical **`My Drive / D-Locker`** vault folder across all your devices.

---

## ✨ Key Features (`v1.5.5`)

### 🎨 1. Next-Gen Glassmorphic UI & 4-Theme Design Engine
- **Animated Splash & Cyber-Vault Lock Screen:** Swirling neon-cyan orbital splash screen, animated concentric **Biometric HUD fingerprint scanner ring**, and a custom **3×4 circular frosted-glass numeric PIN keypad**.
- **Floating Pill Glass Navigation Bar:** Translucent floating 3-tab capsule (`Vault` · `Sync` · `Settings`) with a luminous active-tab glow.
- **Customizable Bento Dashboard:** Horizontal 2×2 **Bento Tag Folders** and **My Folders** tiles, compact **Pinned Favorites** shelf, customizable Home sections, and a native Material 3 **Create New Folder** bottom sheet with visual Icon & Accent Color pickers.
- **Built-In 4-Theme Engine:** Preview and switch seamlessly via **2×2 live mini-phone theme cards** in *Settings → Appearance* (**Cyber-Vault Blue**, **Daylight Emerald**, **Sunset Amber**, and **Nordic Forest**), with **Dark / Light / Auto System** modes, **High-Contrast Mode**, and **Glassmorphic Blur FX**.

### 🏷️ 2. Complete Add / Edit / Delete Across Every Vault Item
- **Tags & Individual Tag Folders:** Default categories (**Vehicles**, **Personal IDs**, **Finance & Tax**) and every user-created tag own an individual folder locally and in Google Drive (`My Drive / D-Locker / <TagName>/`). Add, edit, or delete any tag from Home Bento cards, inside the Tag Folder, *Customize Home Page*, or *Manage Document Tags*.
- **Unlimited Custom Folders & Nested Subfolders:** Add, rename, restyle (icon & accent color), or delete any folder or subfolder directly from Home, Folder Detail, or Subfolder cards.
- **Folder Metadata Fields:** Add (`+ Add`), **1-tap Copy**, **Edit**, or **Delete** any individual metadata field inline on the folder card or in bulk via *Manage Metadata & Contacts*.
- **Linked Contacts & Quick Notes:** Add (`+ Add Contact` with Name, Role & Phone), **1-tap Call**, **Edit**, or **Delete** any linked contact or quick note directly inline or in bulk.
- **Document Organization:** Personalized Display Names (e.g., `Papa Bike RC` while keeping backend filename untouched), **Move Document** between any folders, cross-folder tagging, and a **30-Day Soft-Delete Trash Bin** for both folders and documents.

### ☁️ 3. Automatic Google Drive Sync (Mirroring Uploads, Moves, Renames & Deletes)
- **Single Canonical Vault (`My Drive / D-Locker`):** Native Google Sign-In (`auth/drive.file`) converges all devices signed into your account onto one shared `D-Locker` root folder.
- **Exact Folder & Subfolder Mirroring:** Saving a file inside any folder or nested subfolder (e.g., `vijay` or `Vehicles / Bike 1`) mirrors that exact folder tree in Google Drive.
- **Full Lifecycle Auto-Sync:** Uploads, scans, A4 ID PDFs, moves, renames, **Trash deletions**, **Trash restores**, and **Permanent Deletions** automatically sync to Google Drive in the background—backed by Doze-friendly `WorkManager` retries when offline.
- **Redesigned Sync Hub:** Circular radial storage gauge ring, 3-card Storage Breakdown (`Google Drive Master`, `Offline SAF Mirror`, `Local-Only`), Pending Upload Queue, Conflict Resolution (`Keep Server` / `Keep New` / `Keep Both`), Large File inspector, and integrated 30-Day Trash recovery.
- **Per-Document & Per-Folder Offline Control:** Toggle **Offline Available ON/OFF** on individual documents or entire folders, with custom **SAF Offline Mirror Folder** selection and **Wi-Fi-Only Sync**.

### 📄 4. Original Format Preservation & Strictly In-App Viewing
- **Exact Format Integrity:** Preserves `.pdf`, `.doc`, `.docx`, `.xls`, `.xlsx`, `.csv`, `.tsv`, `.ppt`, `.pptx`, images, text/code, and binary files in their exact original format.
- **100% Strictly In-App Viewers:** Decrypts strictly in-memory (zeroed on exit) with zero external `ACTION_VIEW` handoffs—including native PDF rendering with **1-tap Night Mode**, zoomable/rotatable Image viewer, hardened offline Word/HTML viewer, multi-sheet Excel/CSV grid with cell copy, PowerPoint slide deck viewer, and a 2-row uncut document title header.
- **Secure On-the-Fly Share & Print:** Export in Original Format or 100% Offline Converted PDF with optional **KYC Diagonal Watermark + Date Stamp**, **One-Time PDF Password**, and direct Android Print support.

### 🧠 5. Quick View Cards, Offline OCR & Document Creation
- **Inbuilt 100% Offline OCR (`llamaindex/OCRia-nano v1.5.1`):** Bundled ONNX Runtime CPU models extract document text and structured fields completely offline on-device—running strictly on-demand with zero background battery drain.
- **Modern Quick View Cards:** 2×2 copyable field grid, horizontal action pill bar (`Offline ON/OFF`, `Tags`, `Move`, `Scan`, `Edit`, `Delete`), inline preview strips, full Add/Edit/Delete of manual fields, batch-scan for existing documents, and a global Quick View ON/OFF toggle in Settings.
- **Document Scanner & Interactive A4 ID Card Composer:** Built-in ML Kit document scanner with AI cleanup plus a live white **A4 Sheet Composer** to place Front & Back ID photos onto a print-ready A4 PDF (`Low` / `Balanced` / `High`).

### 🔒 6. Zero-Knowledge Security & Ultra-Low Battery Footprint
- **End-to-End Protected Storage:** Powered under the hood by **Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`)** with AEAD + MD5 integrity verification for all cloud and synced-offline copies (with an optional Local-Only plain-file toggle strictly for non-synced folders).
- **Flexible Vault Lock:** Add, change, toggle, or remove **Biometric** (Fingerprint / Face) and **4–8 digit PIN** login alongside your **Master Passphrase**, plus configurable **Auto-Lock** (`Immediate` / `1 min` / `5 min`), **`FLAG_SECURE`** anti-screenshot/recording guard, and **Multi-Device QR Key Transfer**.
- **Minimal Background Battery Usage:** Zero persistent background services, zero wake locks, on-demand OCR, and Doze-friendly `WorkManager` jobs only.

---

## 📊 Feature & Architecture Matrix

| Feature / Capability | Details | Engine / Technology |
| :--- | :--- | :--- |
| **Vault Protection** | Mandatory client-side encryption for Drive & synced-offline copies; optional toggle on Local-Only folders | Google Tink `AES256_GCM_HKDF_1MB` + Android Keystore |
| **Authentication** | Biometric HUD ring, Circular Glass PIN keypad, Master Passphrase & `FLAG_SECURE` | AndroidX BiometricPrompt + PBKDF2 + Keystore |
| **In-App Viewers** | PDF (Night Mode), Word, Excel/CSV, PowerPoint, Images, Text/Code (Zero `ACTION_VIEW`) | Native `PdfRenderer`, Offline Parsers, Hardened WebView |
| **Offline OCR** | On-demand extraction & batch-scan feeding Quick View Cards and instant search | Bundled `llamaindex/OCRia-nano v1.5.1` (ONNX CPU) |
| **Tags, Folders & Meta** | Full Add/Edit/Delete for Tags, Folders, Subfolders, Metadata, Linked Contacts & Quick Notes | Room SQLite (`v5`) + FTS4 |
| **Cloud Sync** | Automatic sync mirroring folders, uploads, moves, renames, restores & deletions in `My Drive / D-Locker` | Google Drive API v3 (`auth/drive.file`) + `WorkManager` |
| **Document Tools** | Multi-page scanner, Interactive Front/Back A4 ID Composer, KYC Watermark & Password PDF share | ML Kit Document Scanner + PDFBox-Android |
| **Design System** | 4 Themes with live 2×2 visual previews, Floating Pill Nav Bar, High-Contrast & Blur FX | Jetpack Compose + Material 3 |

---

## 🚀 Download & Installation

### Option A: Pre-Built Android APK (Recommended)

Download the latest signed Release APK directly from the GitHub Releases page:

- 📦 **Releases:** https://github.com/Ronak-Patra/D-Locker/releases

1. Download `D-Locker-v1.5.5-release.apk` onto your Android device (Android 8.0+).
2. Open the APK and allow **Install from Unknown Sources** if prompted.
3. Launch **D Locker**, set up your Master Passphrase, PIN, and Biometrics, and sign in with Google to enable automatic Drive folder sync.

### Option B: Building from Source

#### Prerequisites
- **Android Studio:** Latest stable release (Kotlin + Gradle support)
- **JDK:** Version 17 or higher
- **Android SDK:** Compile/Target SDK 35 (Min SDK 26)

#### 1. Clone the Repository
```bash
git clone https://github.com/Ronak-Patra/D-Locker.git
cd D-Locker
```

#### 2. Run Unit Tests & Build the Release APK
```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

The compiled APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## 🛠️ Built With

- **UI & Architecture:** Kotlin, Jetpack Compose (Material 3), Coroutines & StateFlow
- **Security:** Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`), Android Keystore, BiometricPrompt, `FLAG_SECURE`, ZXing QR Key Transfer
- **Database & Storage:** Room SQLite + FTS4, DataStore Preferences, Android Storage Access Framework (SAF)
- **Offline OCR & Scanning:** `llamaindex/OCRia-nano v1.5.1` (ONNX Runtime Android CPU) & ML Kit Document Scanner
- **Cloud & Background Jobs:** Google Drive REST API v3 (`auth/drive.file`), Play Services Authorization, OkHttp, Android `WorkManager`
- **Document Tools:** Android `PdfRenderer`, PDFBox-Android, Coil, Android Print Framework

---

## ⚖️ Privacy & Backup Notice

> [!IMPORTANT]
> **D Locker** uses zero-knowledge client-side encryption. Your Master Passphrase and vault key are never stored on any external server—if you lose your Master Passphrase and have no backup device or QR key transfer, previously encrypted cloud files cannot be recovered. Keep a secure backup of your Master Passphrase or QR key.
