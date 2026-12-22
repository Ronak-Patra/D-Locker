# D LOCKER — Master Product & Technical Specification

- **Tagline:** Your Personal Document Vault
- **Version:** 1.5.1 (Master Blueprint — Strict Cloud & Synced-Offline `.dloc` E2EE + Original-Format Preservation + Strictly In-App Viewing + OCRia-nano Default + Daily GitHub Auto-Update Checker)
- **Platform:** Android (Native Kotlin + Jetpack Compose)
- **Architecture:** Server-Master One-Sided Sync (Google Drive = Encrypted Master) + Encrypted Offline SAF Mirror + Optional Local-Only Folders
- **Core Pillars:** Secure Your Data | Sync with Google Drive | Access Offline | Mandatory `.dloc` E2EE | Be Productive Anywhere

---

## 1. Brand Identity & Official Logo
- **Primary Emblem:** Glowing neon-cyan and electric-blue stylized letter `"D"` enclosing a metallic-blue security padlock, encircled by a dynamic orbital ring, with a glowing blue document folder stamped with a white shield-and-checkmark badge at the bottom-right.
- **Wordmark:** Bold cyan-gradient `"D"` paired with crisp white `"Locker"`, underscored by a subtle horizontal neon-cyan light beam on dark backgrounds.
- **Launcher Icon:** Adaptive icon with obsidian black (`#000000`) background layer and glowing `D + Padlock + Shield Folder` foreground generated directly from the official brand artwork.

## 2. UI Architecture & 4-Theme Design System
Modern Bento-grid dashboard with glassmorphic translucent cards, ambient top/bottom radial lighting, and a 3-tab bottom navigation bar: **`[ Vault ]` `[ Sync ]` `[ Settings ]`**.

### Built-in 4-Theme Engine (Dark / Light / Auto System)
1. **Cyber-Vault Blue (Default Dark):** Canvas `#070B14`, Surface `#0F172A`, Accent `#00E5FF` / `#1D4ED8`
2. **Daylight Emerald (Light Mode):** Canvas `#F8FAFC`, Surface Frosted White & Pastel Tinted Cards, Accent `#10B981`
3. **Sunset Amber (Dark):** Canvas `#120E0A`, Surface `#231911`, Accent `#F59E0B`
4. **Nordic Forest (Dark):** Canvas `#07120D`, Surface `#0E2419`, Accent `#34D399`

- **Accessibility:** High-Contrast & Encrypted Blur FX override toggle.
- **Typography:** Inter / Plus Jakarta Sans (UI & Headings), JetBrains Mono (Reg Nos, Policy Nos, File Sizes, MD5, Dates).

### Semantic Status Colors
- Offline Available / Valid: Emerald Green (`#10B981`)
- Cloud Only (Server Master): Sky Blue (`#38BDF8`)
- Local-Only (No Sync): Slate Gray (`#94A3B8`)
- Encrypted (`.dloc`): Electric Violet (`#A855F7`)
- Expiring Soon / Pending: Amber (`#F59E0B`)
- Expired / Sync Conflict: Coral Red (`#EF4444`)

## 3. Strict `.dloc` E2EE, Original Format Preservation & Storage Modes
- **Algorithm:** Google Tink Streaming AEAD (`AES256_GCM_HKDF_1MB`) for memory-safe chunked encryption/decryption of any file size.
- **Original Format Preservation:** Every uploaded, imported, or captured file is stored in its exact original format and extension inside its `.dloc` encrypted container (e.g., `Statement.xlsx.dloc`, `Contract.docx.dloc`, `Report.doc.dloc`, `RC_Book.pdf.dloc`, `Photo.jpg.dloc`). Originals are never auto-converted on upload.
- **Google Drive (Mandatory E2EE — Cannot be disabled):** Every file & metadata JSON uploaded to `My Drive/D Locker/` is encrypted client-side as `.dloc`.
- **Synced Offline Copies (Mandatory E2EE — Cannot be disabled):** Offline-pinned Drive copies in the local SAF folder are always stored as `.dloc` and decrypted strictly in-memory when viewing.
- **Local-Only Folders (Default ON — Optional Toggle OFF):** Isolated non-synced folders default to `.dloc` encryption, with an explicit per-folder toggle to store plain local files.
- **Server-First One-Sided Sync:** Google Drive is the master source of truth; direct-to-server encrypted uploads; one-way delta pull via `changes.list`; multi-account access via Drive shared folder + Master Vault Key / QR transfer; conflict preservation (`(Conflict - <Device>)`); AEAD + MD5 integrity check.

## 4. Strictly In-App Viewing Only (Zero External App Handoff)
- **No External Viewer Intents:** D Locker never launches `ACTION_VIEW` to external apps for viewing any file format (PDF, Word, Excel, PowerPoint, Images, Text, etc.).
- **Built-In Offline Viewers (All In-Memory Decryption):**
  - **PDF (`.pdf`):** Native `PdfRenderer` with pinch-zoom, page navigation, and Night Mode.
  - **Images (`.jpg`, `.jpeg`, `.png`, `.webp`, `.heic`, `.gif`, `.bmp`):** Native Compose/Coil zoomable & pannable viewer.
  - **Word (`.doc`, `.docx`):** Offline in-app parser rendered in a hardened, network-disabled in-app WebView with zoom & theme-aware dark mode + offline DOCX-to-PDF conversion.
  - **Excel / Spreadsheets (`.xls`, `.xlsx`, `.csv`, `.tsv`):** Offline in-app parser rendered in a native multi-sheet Compose table grid with zoom and cell copy.
  - **PowerPoint (`.ppt`, `.pptx`):** Offline in-app slide-by-slide viewer.
  - **Text / Code / Markup (`.txt`, `.md`, `.json`, `.xml`, `.log`, `.rtf`, `.html`):** Native in-app reader.
  - **Other Binaries:** Stored intact in original format (`.dloc`) and opened in an in-app File Inspector (metadata, MD5, size). Files leave the app only via explicit user Share/Export (with optional KYC watermark, redaction, or PDF password lock).

## 5. Scanning, On-Demand Offline OCR (OCRia-nano-1.5), Automation & Updates
- **ML Kit Document Scanner (`SCANNER_MODE_FULL`):** Multi-page capture, auto-crop, deskew, AI cleanup (finger/shadow removal), A4 ID Card Front+Back composer.
- **OCRia-nano-1.5 via ONNX Runtime Android:** 100% offline CPU on-demand structured OCR producing Markdown/JSON indexed into Room FTS4/FTS5 for instant offline search and rule-based metadata/expiry extraction.
- **Organization:** Unlimited custom folders & subfolders, templates & missing-doc prompts, Quick Metadata Cards (1-tap copy), linked contacts & notes, cross-folder tags, Glovebox Quick-Show mode, auto-naming formatter, version history (`.archive/`), expiry alerts (30/7/1 days), 30-day soft-delete Trash Bin, Android Share-Sheet `"Save to D Locker"`.
- **Daily GitHub Auto-Update Checker (12:00 AM):** WorkManager periodic job aligned to next local 12:00 AM, fetches `version.json` from GitHub, compares `versionCode`, posts notification + in-app update banner, with Settings ON/OFF toggle (default ON) and manual "Check Now".
