# 🔐 D Locker — Your Personal Document Vault

A modern, offline-first personal document vault for Android built with **Kotlin** and **Jetpack Compose (Material 3)**. Engineered with a next-gen glassmorphic UI, end-to-end client-side encryption, strictly in-app offline viewers for all formats, on-demand **Cloud Streaming** + **Offline Available** local mirrors, **Capture by Camera** with a built-in **In-App Photo & Document Editor** (Crop, Rotate, Flip, Filters & Adjustments), **Quick View Cards** powered by inbuilt **`llamaindex/OCRia-nano v1.5.1`**, tag-backed folders with complete Add/Edit/Delete controls, automatic folder-mirrored **Google Drive Sync** (`My Drive / D-Locker`), and **Biometric HUD + Circular Glass PIN** security.

---

## 📖 About The Project

**D Locker** (*Your Personal Document Vault*) is a standalone personal document management and private vault app designed for users who want strong zero-knowledge privacy without sacrificing speed, visual polish, or multi-device convenience.

From vehicle RC books and insurance policies to ID cards, Word/Excel spreadsheets, PDFs, camera scans, and presentations, D Locker keeps every uploaded document in its exact original format, renders everything strictly inside the app with zero external handoffs, lets you capture & edit/crop photos directly before saving, reads **real document content 100% offline on CPU** to populate Quick View Cards, streams **cloud-only files directly in-memory online** (while **Offline Available** keeps encrypted local copies readable without internet), and mirrors every add, edit, rename, move, restore, and delete across both **Google Drive** and **local storage**.

---

## ✨ Key Features (`v1.5.7`)

### 📸 1. Capture by Camera & Full-Screen In-App Photo Editor
- **Capture by Camera Everywhere:** Every document intake flow—**Upload**, **Scan**, and **A4 ID Card Composer (Front & Back)**—supports both **Capture by Camera** and **Upload from Files** (plus **Smart Document Scanner** for multi-page PDF capture).
- **Interactive Visual Crop:** Automatically opens after capturing a photo (and via the **Edit** button on A4 ID photos) with draggable corner handles, drag-to-reposition frame, rule-of-thirds guides, and 1-tap aspect presets (**Full / Free**, **A4 Doc**, **ID Card**, **Square 1:1**, **4:3**, **3:4**).
- **Rotate, Flip & EXIF Auto-Upright:** **Rotate -90°**, **Rotate +90°**, **Flip H**, **Flip V**, and automatic EXIF orientation handling so portrait shots open upright every time.
- **Document & Photo Filters + Fine-Tune Adjustments:** 1-tap **Doc Scan**, **Enhance**, **Grayscale**, **B&W Copy**, and **Warm** filters, plus live **Brightness**, **Contrast**, and **Saturation** sliders, **Retake**, **Reset**, **Original**, and **Apply & Save** with edge-to-edge safe bottom controls.
- **Seamless Scanner & Camera Session Stability:** Returning from the ML Kit Document Scanner, Camera, File Picker, SAF Picker, or Google Sign-In keeps your unlocked vault session and Master Vault Key cleanly active so saving scans never hits a vault-locked error.

### 🧠 2. Real Content Scanning (`llamaindex/OCRia-nano v1.5.1`) & Quick View Cards
- **Verified Inbuilt 100% Offline ONNX Vision OCR:** Bundled `det.onnx` + `rec_latin.u8.onnx` ONNX Runtime CPU models scan the **actual text content** of camera captures, gallery images, and scanned/image-only PDFs—alongside native content parsers for digital PDFs, Word (`.doc`/`.docx`), Excel (`.xls`/`.xlsx`), CSV/TSV, PowerPoint (`.ppt`/`.pptx`), and text files.
- **Deep Content-First Field Extraction:** Extracts real structured fields from inside documents—Vehicle Reg No, Policy/Invoice/Bill/Ref No, PAN, Aadhaar/ID, Passport, Driving Licence, GSTIN, IFSC, Account No, Chassis/Engine No, Name, DOB, Issue/Expiry Dates, Amounts, Email, Phone, same-line `Key: Value` pairs, adjacent-line `Label → Value` pairs, and clean content highlights—instead of falling back to filename/file metadata.
- **Modern Quick View Cards:** 2×2 copyable field grid, horizontal action pill bar (`Offline ON/OFF`, `Tags`, `Move`, `Scan`, `Edit`, `Delete`), inline preview strips, full Add/Edit/Delete of manual fields, automatic Quick View generation on scanned PDFs & A4 ID cards, batch-scan for existing documents (including cloud-only files when online), and a global Quick View ON/OFF toggle in Settings.

### 🎨 3. Next-Gen Glassmorphic UI & 4-Theme Design Engine
- **Animated Splash & Cyber-Vault Lock Screen:** Swirling neon-cyan orbital splash screen, animated concentric **Biometric HUD fingerprint scanner ring**, and a custom **3×4 circular frosted-glass numeric PIN keypad**.
- **Floating Pill Glass Navigation Bar:** Translucent floating 3-tab capsule (`Vault` · `Sync` · `Settings`) with a luminous active-tab glow.
- **Customizable Bento Dashboard:** Horizontal 2×2 **Bento Tag Folders** and **My Folders** tiles, compact **Pinned Favorites** shelf, customizable Home sections, and a native Material 3 **Create New Folder** bottom sheet with visual Icon & Accent Color pickers.
- **Built-In 4-Theme Engine:** Preview and switch seamlessly via **2×2 live mini-phone theme cards** in *Settings → Appearance* (**Cyber-Vault Blue**, **Daylight Emerald**, **Sunset Amber**, and **Nordic Forest**), with **Dark / Light / Auto System** modes, **High-Contrast Mode**, and **Glassmorphic Blur FX**.

### 🏷️ 4. Complete Add / Edit / Delete Across Every Vault Item
- **Tags & Individual Tag Folders:** Default categories (**Vehicles**, **Personal IDs**, **Finance & Tax**) and every user-created tag own an individual folder locally and in Google Drive (`My Drive / D-Locker / <TagName>/`). Add, edit, or delete any tag from Home Bento cards, inside the Tag Folder, *Customize Home Page*, or *Manage Document Tags*.
- **Unlimited Custom Folders & Nested Subfolders:** Add, rename, restyle (icon & accent color), or delete any folder or subfolder directly from Home, Folder Detail, or Subfolder cards.
- **Folder Metadata, Linked Contacts & Quick Notes:** Add (`+ Add`), **1-tap Copy / Call**, **Edit**, or **Delete** any metadata field, linked contact, or quick note inline or in bulk.
- **Document Organization:** Personalized Display Names (e.g., `Papa Bike RC` while keeping backend filename untouched), **Move Document** between any folders, cross-folder tagging, and a **30-Day Soft-Delete Trash Bin** for both folders and documents.

### ☁️ 5. Automatic Google Drive & Local Storage Mirror Sync
- **Single Canonical Vault (`My Drive / D-Locker`):** Native Google Sign-In (`auth/drive.file`) converges all devices signed into your account onto one shared `D-Locker` root folder.
- **Synchronized Local + Cloud Lifecycle:** Adding, renaming, moving, restoring, or deleting any **folder, subfolder, tag folder, or file** automatically mirrors across **both Google Drive and local SAF / app vault storage**.
- **On-Demand Cloud Reading & True Offline Mode:**
  - **Without Local Copy (Offline OFF):** Every cloud file is still **100% readable, shareable, printable, and OCR-scannable online** by streaming and decrypting strictly in RAM without leaving permanent local files behind.
  - **With Local Copy (Offline ON):** Toggle **Offline Available ON** per document or per folder to download encrypted local mirrors so files remain **100% readable without internet**.
- **Redesigned Sync Hub:** Circular radial storage gauge ring, 3-card Storage Breakdown (`Google Drive Master`, `Offline SAF Mirror`, `Local-Only`), Pending Upload Queue, Conflict Resolution (`Keep Server` / `Keep New` / `Keep Both`), Large File inspector, and integrated 30-Day Trash recovery.

### 📄 6. Original Format Preservation, Strictly In-App Viewing & Zero-Knowledge Security
- **Exact Format Integrity & Strictly In-App Viewers:** Preserves `.pdf`, `.doc`, `.docx`, `.xls`, `.xlsx`, `.csv`, `.tsv`, `.ppt`, `.pptx`, images, text/code, and binary files in their exact original format. Decrypts strictly in-memory (zeroed on exit) with zero external `ACTION_VIEW` handoffs—including native PDF rendering with **1-tap Night Mode**, zoomable/rotatable Image viewer, hardened offline Word/HTML viewer, multi-sheet Excel/CSV grid, and PowerPoint slide deck viewer.
- **Secure On-the-Fly Share & Print:** Export in Original Format or 100% Offline Converted PDF with optional **KYC Diagonal Watermark + Date Stamp**, **One-Time PDF Password**, and direct Android Print support.
- **End-to-End Protected Storage & Flexible Lock:** Powered under the hood by **Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`)** with AEAD + MD5 integrity verification (with an optional Local-Only plain-file toggle strictly for non-synced folders), **Biometric + 4–8 digit PIN + Master Passphrase**, configurable **Auto-Lock**, **`FLAG_SECURE`** anti-screenshot/recording guard, **Multi-Device QR Key Transfer**, and minimal background battery usage.

---

## 📊 Feature & Architecture Matrix

| Feature / Capability | Details | Engine / Technology |
| :--- | :--- | :--- |
| **Vault Protection** | Mandatory client-side encryption for Drive & synced-offline copies; optional toggle on Local-Only folders | Google Tink `AES256_GCM_HKDF_1MB` + Android Keystore |
| **Authentication** | Biometric HUD ring, Circular Glass PIN keypad, Master Passphrase & `FLAG_SECURE` | AndroidX BiometricPrompt + PBKDF2 + Keystore |
| **Capture & Photo Edit** | Camera capture in Upload, Scan & A4 ID + Full-screen Crop, Rotate, Flip, Filters & Adjust | `TakePicture` + `FileProvider` + EXIF + ColorMatrix Canvas |
| **Offline OCR** | Real document content OCR & multi-line extraction feeding Quick View Cards and instant search | Bundled `llamaindex/OCRia-nano v1.5.1` (`det.onnx` + `rec_latin.u8.onnx`) |
| **Cloud + Offline Viewing** | Stream cloud-only files in-memory online; toggle Offline ON for internet-free local reading | Native `PdfRenderer`, Offline Parsers, Hardened WebView |
| **Tags, Folders & Meta** | Full Add/Edit/Delete for Tags, Folders, Subfolders, Metadata, Linked Contacts & Quick Notes | Room SQLite (`v5`) + FTS4 |
| **Cloud + Local Sync** | Automatic sync mirroring adds, renames, moves, restores & deletes across Drive and local storage | Google Drive API v3 (`auth/drive.file`) + SAF + `WorkManager` |
| **Document Tools** | Multi-page scanner, Interactive Front/Back A4 ID Composer, KYC Watermark & Password PDF share | ML Kit Document Scanner + PDFBox-Android |
| **Design System** | 4 Themes with live 2×2 visual previews, Floating Pill Nav Bar, High-Contrast & Blur FX | Jetpack Compose + Material 3 |

---

## 🚀 Download & Installation

### Option A: Pre-Built Android APK (Recommended)

Download the latest signed Release APK directly from the GitHub Releases page:

- 📦 **Releases:** https://github.com/Ronak-Patra/D-Locker/releases

1. Download `D-Locker-v1.5.7-release.apk` onto your Android device (Android 8.0+).
2. Open the APK and allow **Install from Unknown Sources** if prompted.
3. Launch **D Locker**, set up your Master Passphrase, PIN, and Biometrics, and sign in with Google to enable automatic Drive & local mirror sync.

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
- **Document & Imaging Tools:** Android `PdfRenderer`, PDFBox-Android, ExifInterface, Coil, Android Print Framework

---

## ⚖️ Privacy & Backup Notice

> [!IMPORTANT]
> **D Locker** uses zero-knowledge client-side encryption. Your Master Passphrase and vault key are never stored on any external server—if you lose your Master Passphrase and have no backup device or QR key transfer, previously encrypted cloud files cannot be recovered. Keep a secure backup of your Master Passphrase or QR key.
