# D Locker — Your Personal Document Vault

Native Android (Kotlin + Jetpack Compose) zero-knowledge personal document vault with mandatory `.dloc` AES-256-GCM end-to-end encryption, strictly in-app offline viewers, modern Quick View Cards, inbuilt `llamaindex/OCRia-nano` v1.5.1 offline OCR, single-folder Google Drive sync (`My Drive / D-Locker`), Biometric + PIN security, and automated daily 12:00 AM GitHub update checking & installation.

---

## Key Features
- **Strict `.dloc` E2EE (Google Tink `AES256_GCM_HKDF_1MB`):** Mandatory encryption for Google Drive and synced-offline SAF copies; optional plain-file toggle strictly for Local-Only folders.
- **Original Format Preservation & Strictly In-App Viewing:** Every uploaded file is preserved in its exact original format (`.pdf`, `.doc`, `.docx`, `.xls`, `.xlsx`, `.csv`, `.ppt`, `.pptx`, images, text) inside `.dloc`, decrypted strictly in-memory, and viewed 100% inside D Locker with zero external `ACTION_VIEW` handoffs.
- **Personalized Display Names:** Give any document a custom label (e.g., `Papa Bike RC`) while keeping its encrypted backend filename untouched.
- **Modern Quick View Cards + Inbuilt `llamaindex/OCRia-nano` v1.5.1:** Auto-scan new uploads or batch-scan already-uploaded documents 100% offline via bundled ONNX Runtime CPU models, add/edit/delete manual fields, and toggle Quick View ON/OFF globally in Settings.
- **Single Canonical Google Drive `D-Locker` Folder:** Native Google Sign-In (`auth/drive.file` non-sensitive scope) converging all signed-in devices onto a single `My Drive / D-Locker` folder.
- **Biometric + PIN + Master Passphrase Lock:** Add, change, remove, or toggle Biometric (Fingerprint/Face) and PIN login anytime, plus `FLAG_SECURE` anti-screenshot protection and 4-theme Compose design system (*Cyber-Vault Blue*, *Daylight Emerald*, *Sunset Amber*, *Nordic Forest*).
- **Automated GitHub Updates:** Daily 12:00 AM WorkManager check against [`version.json`](version.json) in this repository with direct in-app APK download and installation.

---

## Publishing a New Update (Auto-Updater Workflow)
1. Increment `versionCode` and `versionName` in `app/build.gradle.kts` and build the signed Release APK:
   ```powershell
   .\gradlew.bat assembleRelease
   ```
2. Create a new **GitHub Release** on `https://github.com/Ronak-Patra/D-Locker/releases` (e.g., tag `v1.5.1`) and upload the signed APK (e.g., `D-Locker-v1.5.1-release.apk`).
3. Update `version.json` on the `main` branch with the new `versionCode`, `versionName`, `changelog`, and matching `apkUrl`:
   ```json
   {
     "versionCode": 2,
     "versionName": "1.5.1",
     "changelog": "What changed in v1.5.1",
     "apkUrl": "https://github.com/Ronak-Patra/D-Locker/releases/latest/download/D-Locker-v1.5.1-release.apk"
   }
   ```
4. Every installed copy of D Locker will detect the update automatically at 12:00 AM (or immediately via **Settings → App Updates → Check for Updates Now**) and download & install the APK directly inside the app!

---

## Documentation
- Full Product & Technical Blueprint: [`SPECIFICATION.md`](SPECIFICATION.md)
