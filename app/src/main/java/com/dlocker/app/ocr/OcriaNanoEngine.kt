package com.dlocker.app.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import com.dlocker.app.data.model.DocumentQuickViewCard
import com.dlocker.app.data.model.OcrStructuredResult
import com.dlocker.app.data.model.QuickMetadataField
import com.dlocker.app.security.EncryptionPolicy
import com.dlocker.app.viewer.InAppDocumentRouter
import com.dlocker.app.viewer.InAppViewerKind
import com.dlocker.app.viewer.OfficeDocumentParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Inbuilt On-Demand Offline OCR Engine powered by `llamaindex/OCRia-nano` (v1.5.1)
 * bundled directly inside `assets/ocria_nano/` and executed on CPU via ONNX Runtime Android.
 *
 * Verified ONNX Runtime pipeline (100% offline, zero GPU, zero cloud, sessions closed immediately):
 * 1. EXIF-aware upright decoding for camera & gallery images
 * 2. `det.onnx` — Text-line probability map detector (`input [1, 3, padH, padW]` in `[-1, 1]`,
 *    white-padded multiples of 32, `thresh = 0.55` with `0.35` low-contrast fallback)
 * 3. Connected-component box extraction + same-row horizontal line clustering (reading order)
 * 4. `rec_latin.u8.onnx` — Grayscale `[1, 1, 48, W]` in `[-1, 1]` -> INT64 CTC token `ids [1, T]`
 *    decoded via `rec_latin.charset.json` (blank = 0, chars = 1..818)
 * 5. Scanned PDF support — renders pages via `PdfRenderer` and runs full OCRia-nano ONNX OCR
 * 6. Deep Content Extractor — extracts real document fields (IDs, policies, names, dates, amounts,
 *    same-line & multi-line Key/Value pairs, and content highlights) into Quick View Cards.
 */
class OcriaNanoEngine(private val context: Context) {

    companion object {
        private const val ASSET_SUBDIR = "ocria_nano"
        private const val MODEL_DIR_NAME = "ocria_nano_1_5"
        private const val DET_MODEL = "det.onnx"
        private const val ROUTER_MODEL = "router.onnx"
        private const val REC_LATIN_MODEL = "rec_latin.u8.onnx"
        private const val REC_LATIN_CHARSET = "rec_latin.charset.json"
        private const val DET_THRESH = 0.55f
        private const val DET_FALLBACK_THRESH = 0.35f
        private const val REC_INPUT_H = 48

        private val BUNDLED_ASSETS = listOf(
            "config.json",
            "det.meta.json",
            DET_MODEL,
            ROUTER_MODEL,
            "rec_latin.meta.json",
            REC_LATIN_CHARSET,
            REC_LATIN_MODEL
        )

        private val VEHICLE_REG_REGEX =
            Regex("""\b([A-Z]{2}[-\s]?\d{1,2}[-\s]?[A-Z]{1,3}[-\s]?\d{4})\b""")
        private val POLICY_NO_REGEX =
            Regex("""(?i)(?:policy|certificate|pol)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([A-Z0-9/\-]{5,28})""")
        private val INVOICE_NO_REGEX =
            Regex("""(?i)(?:invoice|bill|receipt|order|ref(?:erence)?)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([A-Z0-9/\-]{4,28})""")
        private val PAN_REGEX =
            Regex("""\b([A-Z]{5}\d{4}[A-Z])\b""")
        private val AADHAAR_REGEX =
            Regex("""\b(\d{4}\s\d{4}\s\d{4})\b""")
        private val PASSPORT_REGEX =
            Regex("""(?i)(?:passport)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([A-Z]\d{7})""")
        private val DRIVING_LICENSE_REGEX =
            Regex("""(?i)(?:dl|driving\s*licen[cs]e)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([A-Z]{2}[-\s]?\d{2}[-\s]?\d{4,12})""")
        private val GSTIN_REGEX =
            Regex("""\b(\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z])\b""")
        private val IFSC_REGEX =
            Regex("""\b([A-Z]{4}0[A-Z0-9]{6})\b""")
        private val ACCOUNT_NO_REGEX =
            Regex("""(?i)(?:a/c|account|acct)\s*(?:no\.?|number|#)?\s*[:\-]?\s*(\d{9,18})""")
        private val CHASSIS_REGEX =
            Regex("""(?i)(?:chassis|vin)\s*(?:no\.?|number)?\s*[:\-]?\s*([A-Z0-9]{8,20})""")
        private val ENGINE_REGEX =
            Regex("""(?i)(?:engine)\s*(?:no\.?|number)?\s*[:\-]?\s*([A-Z0-9]{6,20})""")
        private val EMAIL_REGEX =
            Regex("""\b([A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,})\b""")
        private val PHONE_REGEX =
            Regex("""(?:\+?\d{1,3}[-\s]?)?\b([6-9]\d{9})\b""")
        private val DOB_REGEX =
            Regex("""(?i)(?:dob|date\s*of\s*birth|birth\s*date)\s*[:\-]?\s*(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{4}[/\-.]\d{1,2}[/\-.]\d{1,2})""")
        private val EXPIRY_DATE_REGEX =
            Regex("""(?i)(?:valid\s*(?:upto|till|until)|expir(?:y|es|ation)\s*(?:date)?|due\s*date)\s*[:\-]?\s*(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{4}[/\-.]\d{1,2}[/\-.]\d{1,2})""")
        private val ISSUE_DATE_REGEX =
            Regex("""(?i)(?:issue(?:d)?\s*date|date\s*of\s*issue|reg(?:istration)?\s*date|invoice\s*date|bill\s*date)\s*[:\-]?\s*(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{4}[/\-.]\d{1,2}[/\-.]\d{1,2})""")
        private val AMOUNT_REGEX =
            Regex("""(?i)(?:grand\s*total|net\s*amount|total\s*amount|total|premium|amount|payable)\s*[:\-]?\s*((?:INR|Rs\.?|₹|\$|USD|EUR)?\s*[\d,]+(?:\.\d{1,2})?)""")
        private val HOLDER_NAME_REGEX =
            Regex("""(?i)(?:owner(?:'s)?\s*name|holder(?:'s)?\s*name|customer\s*name|insured\s*name|patient\s*name|student\s*name|full\s*name|name)\s*[:\-]\s*([A-Za-z][A-Za-z .'\-]{2,48})""")
        private val KEY_VALUE_LINE_REGEX =
            Regex("""^([A-Za-z][A-Za-z0-9\s/().#\-]{1,28})\s*[:\-]\s*(.{1,90})$""")

        private val KNOWN_MULTILINE_LABELS = setOf(
            "name", "full name", "owner name", "owner's name", "holder name", "customer name",
            "father's name", "father name", "s/o", "d/o", "w/o",
            "date of birth", "dob", "gender", "sex", "blood group",
            "address", "registration no", "reg no", "regn no", "vehicle no",
            "policy no", "policy number", "invoice no", "bill no", "receipt no",
            "chassis no", "engine no", "model", "maker", "fuel", "fuel type", "colour", "color",
            "valid upto", "valid till", "expiry date", "issue date", "date of issue",
            "total", "amount", "premium", "account no", "ifsc", "pan", "passport no",
            "dl no", "license no", "licence no", "mobile", "phone", "email"
        )

        private val NOISE_KEYS = setOf("resolution", "engine", "original file", "document type")
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun getModelDir(): File = File(context.filesDir, MODEL_DIR_NAME).apply { mkdirs() }

    /**
     * Checks that the inbuilt `llamaindex/OCRia-nano` ONNX weights are available in APK assets or extracted dir.
     */
    fun isInbuiltOcriaReady(): Boolean {
        val dir = getModelDir()
        if (File(dir, DET_MODEL).exists() && File(dir, REC_LATIN_MODEL).exists()) return true
        return runCatching {
            val list = context.assets.list(ASSET_SUBDIR)?.toSet() ?: emptySet()
            DET_MODEL in list && REC_LATIN_MODEL in list
        }.getOrDefault(false)
    }

    /**
     * Extracts bundled `assets/ocria_nano/` model files to app-private storage once so ONNX Runtime
     * can memory-map them directly from disk without copying into Java heap.
     */
    private fun ensureBundledModelsExtracted(): File {
        val dir = getModelDir()
        for (assetName in BUNDLED_ASSETS) {
            val outFile = File(dir, assetName)
            if (!outFile.exists() || outFile.length() == 0L) {
                runCatching {
                    context.assets.open("$ASSET_SUBDIR/$assetName").use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
        return dir
    }

    /**
     * Runs strictly on-demand offline text & layout extraction for any supported document,
     * automatically invoking the inbuilt `llamaindex/OCRia-nano` ONNX pipeline on images and
     * scanned PDFs, and structured parsers on digital PDFs & Office documents.
     */
    suspend fun extractDocumentText(
        originalFileName: String,
        mimeType: String,
        decryptedBytes: ByteArray
    ): OcrStructuredResult = withContext(Dispatchers.Default) {
        val kind = InAppDocumentRouter.resolveViewerKind(originalFileName, mimeType)
        var engineLabel = "OCRia-nano-1.5"

        val rawMarkdown = when (kind) {
            InAppViewerKind.PDF -> {
                val digitalText = extractFromDigitalPdf(decryptedBytes)
                if (digitalText.length >= 40) {
                    engineLabel = "OCRia-nano-1.5 + PDF Content"
                    digitalText
                } else {
                    // Scanned / image-only PDF: render pages and run inbuilt OCRia-nano ONNX OCR!
                    val ocrPdfText = runOcriaOnScannedPdf(decryptedBytes)
                    if (ocrPdfText.length > digitalText.length) {
                        engineLabel = "OCRia-nano-1.5 Vision OCR"
                        ocrPdfText
                    } else {
                        digitalText
                    }
                }
            }
            InAppViewerKind.IMAGE -> {
                engineLabel = "OCRia-nano-1.5 Vision OCR"
                runOcriaOnImageBytes(decryptedBytes)
            }
            InAppViewerKind.WORD_DOCX -> {
                engineLabel = "OCRia-nano-1.5 + DOCX Content"
                OfficeDocumentParser.parseDocxPlainText(decryptedBytes)
            }
            InAppViewerKind.WORD_DOC -> {
                engineLabel = "OCRia-nano-1.5 + DOC Content"
                extractPlainTextFromHtml(
                    OfficeDocumentParser.parseLegacyDocToHtml(decryptedBytes, darkTheme = false)
                )
            }
            InAppViewerKind.SPREADSHEET_XLSX -> {
                engineLabel = "OCRia-nano-1.5 + XLSX Content"
                OfficeDocumentParser.workbookToPlainText(OfficeDocumentParser.parseXlsx(decryptedBytes))
            }
            InAppViewerKind.SPREADSHEET_XLS -> {
                engineLabel = "OCRia-nano-1.5 + XLS Content"
                OfficeDocumentParser.workbookToPlainText(OfficeDocumentParser.parseLegacyXls(decryptedBytes))
            }
            InAppViewerKind.SPREADSHEET_CSV -> {
                engineLabel = "OCRia-nano-1.5 + CSV Content"
                OfficeDocumentParser.workbookToPlainText(
                    OfficeDocumentParser.parseCsvOrTsv(
                        decryptedBytes,
                        originalFileName.endsWith(".tsv", ignoreCase = true)
                    )
                )
            }
            InAppViewerKind.PRESENTATION_PPTX -> {
                engineLabel = "OCRia-nano-1.5 + PPTX Content"
                val deck = OfficeDocumentParser.parsePptx(decryptedBytes)
                deck.slides.joinToString("\n\n") { s ->
                    "### Slide ${s.index}: ${s.title}\n" + s.paragraphs.joinToString("\n")
                }
            }
            InAppViewerKind.PRESENTATION_PPT -> {
                engineLabel = "OCRia-nano-1.5 + PPT Content"
                val deck = OfficeDocumentParser.parseLegacyPpt(decryptedBytes)
                deck.slides.joinToString("\n\n") { s ->
                    "### Slide ${s.index}: ${s.title}\n" + s.paragraphs.joinToString("\n")
                }
            }
            InAppViewerKind.TEXT_OR_CODE,
            InAppViewerKind.HTML_SANDBOXED -> {
                engineLabel = "OCRia-nano-1.5 + Text Content"
                val raw = decryptedBytes.decodeToString().take(64_000)
                if (kind == InAppViewerKind.HTML_SANDBOXED) extractPlainTextFromHtml(raw) else raw
            }
            else -> ""
        }

        val detectedFields = LinkedHashMap<String, String>()
        if (kind == InAppViewerKind.SPREADSHEET_CSV || kind == InAppViewerKind.SPREADSHEET_XLSX || kind == InAppViewerKind.SPREADSHEET_XLS) {
            val wb = when (kind) {
                InAppViewerKind.SPREADSHEET_CSV -> OfficeDocumentParser.parseCsvOrTsv(
                    decryptedBytes,
                    originalFileName.endsWith(".tsv", ignoreCase = true)
                )
                InAppViewerKind.SPREADSHEET_XLS -> OfficeDocumentParser.parseLegacyXls(decryptedBytes)
                else -> OfficeDocumentParser.parseXlsx(decryptedBytes)
            }
            extractSpreadsheetSummaryFields(wb, detectedFields)
        }

        detectedFields.putAll(extractRuleBasedMetadata(rawMarkdown))
        val detectedExpiry = extractExpiryEpochMillis(rawMarkdown)

        OcrStructuredResult(
            markdownText = rawMarkdown.trim(),
            detectedFields = detectedFields,
            detectedExpiryEpochMs = detectedExpiry,
            engineUsed = engineLabel
        )
    }

    /**
     * Scans a document's REAL content completely offline using inbuilt OCRia-nano-1.5 and produces
     * a structured [DocumentQuickViewCard], preserving any user-created manual fields on refresh.
     */
    suspend fun scanAndBuildQuickViewCard(
        originalFileName: String,
        mimeType: String,
        decryptedBytes: ByteArray,
        existingCard: DocumentQuickViewCard? = null
    ): Pair<OcrStructuredResult, DocumentQuickViewCard> {
        val cleanName = EncryptionPolicy.stripDlocSuffix(originalFileName)
        val ocr = extractDocumentText(cleanName, mimeType, decryptedBytes)
        val card = buildQuickViewCardFromOcr(
            originalFileName = cleanName,
            ocr = ocr,
            existingCard = existingCard
        )
        return ocr to card
    }

    /**
     * Builds a rich content-based [DocumentQuickViewCard] directly from an already-computed
     * [OcrStructuredResult] (avoids scanning twice during document import).
     */
    fun buildQuickViewCardFromOcr(
        originalFileName: String,
        ocr: OcrStructuredResult,
        existingCard: DocumentQuickViewCard? = null
    ): DocumentQuickViewCard {
        val cleanName = EncryptionPolicy.stripDlocSuffix(originalFileName)
        val badge = InAppDocumentRouter.badgeLabelForFile(cleanName)

        val contentLines = ocr.markdownText
            .lines()
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.length >= 2 }

        // Prefer existing user title; otherwise infer meaningful title from scanned content or filename
        val inferredDocTitle = contentLines.firstOrNull { line ->
            line.length in 4..48 &&
                !line.contains(':') &&
                line.count { it.isLetter() } >= 4
        }
        val prettyTitle = existingCard?.title?.takeIf { it.isNotBlank() }
            ?: cleanName
                .substringBeforeLast('.', cleanName)
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { inferredDocTitle ?: cleanName }

        val mergedFields = LinkedHashMap<String, String>()
        // 1. Add all real extracted content fields
        ocr.detectedFields.entries
            .filter { (k, v) -> k.lowercase() !in NOISE_KEYS && v.isNotBlank() }
            .take(14)
            .forEach { (k, v) -> mergedFields[k] = v }

        // 2. If content was extracted but had few/no explicit key-value pairs (e.g., letter/certificate/photo of text),
        //    populate clean content highlights directly from the scanned text lines!
        if (mergedFields.size < 2 && contentLines.isNotEmpty()) {
            val unusedLines = contentLines.filter { line ->
                mergedFields.values.none { existing ->
                    existing.equals(line, ignoreCase = true) || line.contains(existing, ignoreCase = true)
                }
            }
            if (unusedLines.isNotEmpty() && !mergedFields.containsKey("Heading")) {
                mergedFields["Heading"] = unusedLines.first().take(80)
            }
            val bodyLines = unusedLines.drop(1)
            bodyLines.take(3).forEachIndexed { idx, line ->
                val label = if (bodyLines.size == 1) "Key Content" else "Detail ${idx + 1}"
                if (mergedFields.size < 6) {
                    mergedFields[label] = line.take(110)
                }
            }
        }

        // 3. Preserve any extra manual fields user previously added (skip old metadata noise)
        existingCard?.fields?.forEach { existingField ->
            val keyLower = existingField.key.trim().lowercase()
            val existsKey = mergedFields.keys.any { it.equals(existingField.key, ignoreCase = true) }
            if (!existsKey &&
                keyLower !in NOISE_KEYS &&
                existingField.key.isNotBlank() &&
                existingField.value.isNotBlank()
            ) {
                mergedFields[existingField.key] = existingField.value
            }
        }

        // 4. Final safety fallback ONLY when the file genuinely contains no readable text (e.g., pure photo)
        if (mergedFields.isEmpty()) {
            mergedFields["Content Status"] = "No readable text detected (tap Edit to add details)"
            mergedFields["Format"] = badge
        }

        val summary = contentLines
            .take(4)
            .joinToString(" • ")
            .take(260)

        return DocumentQuickViewCard(
            title = prettyTitle,
            subtitle = "$badge • ${ocr.engineUsed}",
            fields = mergedFields.map { (k, v) -> QuickMetadataField(k, v) },
            summaryNote = summary.ifBlank { existingCard?.summaryNote.orEmpty() },
            autoScanned = true,
            updatedAt = System.currentTimeMillis()
        )
    }

    // =========================================================================
    // Verified Inbuilt `llamaindex/OCRia-nano` ONNX Runtime CPU Pipeline
    // =========================================================================

    private fun runOcriaOnScannedPdf(pdfBytes: ByteArray): String {
        val tempPdf = File.createTempFile("ocria_pdf_", ".tmp", context.cacheDir)
        val pageTexts = mutableListOf<String>()
        try {
            FileOutputStream(tempPdf).use { it.write(pdfBytes) }
            val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val maxPages = renderer.pageCount.coerceAtMost(6)
            for (i in 0 until maxPages) {
                val page = renderer.openPage(i)
                val aspect = page.width.toFloat() / page.height.toFloat().coerceAtLeast(1f)
                val targetH = (page.height * 2.5f).roundToInt().coerceIn(1000, 1800)
                val targetW = (targetH * aspect).roundToInt().coerceIn(700, 1600)
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                try {
                    val text = runOcriaOnBitmap(bmp)
                    if (text.isNotBlank()) pageTexts.add(text)
                } finally {
                    bmp.recycle()
                }
            }
            renderer.close()
            pfd.close()
        } catch (_: Exception) {
            // Fall back cleanly if PDF cannot be rasterized
        } finally {
            tempPdf.delete()
        }
        return pageTexts.joinToString("\n\n")
    }

    private fun runOcriaOnImageBytes(imageBytes: ByteArray): String {
        val bitmap = decodeUprightBitmapFromBytes(imageBytes, maxSide = 2200) ?: return ""
        return try {
            runOcriaOnBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Decodes raw image bytes with proper EXIF orientation correction (crucial for phone camera photos!)
     * and memory-safe downsampling.
     */
    private fun decodeUprightBitmapFromBytes(bytes: ByteArray, maxSide: Int): Bitmap? {
        val exifOrientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val rawMax = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (rawMax / sample > maxSide * 2) {
            sample *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null

        val matrix = Matrix()
        val needsTransform = when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> { matrix.postRotate(90f); true }
            ExifInterface.ORIENTATION_ROTATE_180 -> { matrix.postRotate(180f); true }
            ExifInterface.ORIENTATION_ROTATE_270 -> { matrix.postRotate(270f); true }
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> { matrix.postScale(-1f, 1f); true }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> { matrix.postScale(1f, -1f); true }
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f); true }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f); true }
            else -> false
        }
        val upright = if (needsTransform) {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        val curMax = max(upright.width, upright.height)
        return if (curMax > maxSide) {
            val scale = maxSide.toFloat() / curMax.toFloat()
            Bitmap.createScaledBitmap(
                upright,
                (upright.width * scale).roundToInt().coerceAtLeast(1),
                (upright.height * scale).roundToInt().coerceAtLeast(1),
                true
            ).also {
                if (it !== upright) upright.recycle()
            }
        } else {
            upright
        }
    }

    /**
     * Executes `det.onnx` + `rec_latin.u8.onnx` on CPU via ONNX Runtime Android and closes
     * both sessions immediately in a `finally` block so zero native memory lingers.
     */
    private fun runOcriaOnBitmap(sourceBitmap: Bitmap): String {
        val modelDir = ensureBundledModelsExtracted()
        val detFile = File(modelDir, DET_MODEL)
        val recFile = File(modelDir, REC_LATIN_MODEL)
        val charsetFile = File(modelDir, REC_LATIN_CHARSET)
        if (!detFile.exists() || !recFile.exists() || !charsetFile.exists()) return ""

        val charset = runCatching {
            json.decodeFromString<List<String>>(charsetFile.readText())
        }.getOrNull() ?: return ""

        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
        }

        var detSession: OrtSession? = null
        var recSession: OrtSession? = null
        return try {
            detSession = env.createSession(detFile.absolutePath, opts)
            recSession = env.createSession(recFile.absolutePath, opts)

            // Stage 1: Detect text line bounding boxes with `det.onnx`
            val boxes = detectTextLineBoxes(env, detSession, sourceBitmap)
            val effectiveBoxes = if (boxes.isNotEmpty()) {
                boxes
            } else if (sourceBitmap.height <= 220) {
                listOf(TextBox(0, 0, sourceBitmap.width, sourceBitmap.height))
            } else {
                emptyList()
            }

            if (effectiveBoxes.isEmpty()) return ""

            // Cluster boxes that sit on the same visual text row so "Key:" + "Value" stay on one line!
            val groupedRows = groupBoxesIntoVisualRows(effectiveBoxes.take(90))

            // Stage 2: Recognize each detected box with `rec_latin.u8.onnx`
            val assembledLines = mutableListOf<String>()
            for (row in groupedRows) {
                val rowTokens = mutableListOf<String>()
                for (box in row) {
                    val w = (box.right - box.left).coerceAtLeast(4)
                    val h = (box.bottom - box.top).coerceAtLeast(4)
                    val crop = Bitmap.createBitmap(sourceBitmap, box.left, box.top, w, h)
                    try {
                        val recognized = recognizeTextLine(env, recSession, crop, charset)
                        if (recognized.isNotBlank()) rowTokens.add(recognized)
                    } finally {
                        crop.recycle()
                    }
                }
                val line = rowTokens.joinToString(" ").replace(Regex("\\s{2,}"), " ").trim()
                if (line.isNotBlank()) assembledLines.add(line)
            }
            assembledLines.joinToString("\n")
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { recSession?.close() }
            runCatching { detSession?.close() }
            runCatching { opts.close() }
        }
    }

    private data class TextBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val height: Int get() = (bottom - top).coerceAtLeast(1)
        val centerY: Float get() = (top + bottom) * 0.5f
    }

    private fun groupBoxesIntoVisualRows(boxes: List<TextBox>): List<List<TextBox>> {
        val sortedByY = boxes.sortedBy { it.centerY }
        val rows = mutableListOf<MutableList<TextBox>>()
        for (box in sortedByY) {
            val matchingRow = rows.lastOrNull { row ->
                val avgCenterY = row.map { it.centerY }.average().toFloat()
                val avgH = row.map { it.height }.average().toFloat()
                abs(box.centerY - avgCenterY) <= max(avgH, box.height.toFloat()) * 0.55f
            }
            if (matchingRow != null) {
                matchingRow.add(box)
            } else {
                rows.add(mutableListOf(box))
            }
        }
        return rows.map { row -> row.sortedBy { it.left } }
    }

    private fun detectTextLineBoxes(
        env: OrtEnvironment,
        detSession: OrtSession,
        src: Bitmap
    ): List<TextBox> {
        val maxSide = 1280
        val scale = min(1f, maxSide.toFloat() / max(src.width, src.height).toFloat())
        val scaledW = (src.width * scale).roundToInt().coerceAtLeast(32)
        val scaledH = (src.height * scale).roundToInt().coerceAtLeast(32)
        val padW = (ceil(scaledW / 32.0).toInt() * 32).coerceAtLeast(32)
        val padH = (ceil(scaledH / 32.0).toInt() * 32).coerceAtLeast(32)

        val resized = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        val pixels = IntArray(scaledW * scaledH)
        resized.getPixels(pixels, 0, scaledW, 0, 0, scaledW, scaledH)
        resized.recycle()

        // Verified `det.onnx` input: NCHW [1, 3, padH, padW] normalized to [-1, 1], white-padded (+1.0f)
        val planeSize = padW * padH
        val tensorData = FloatArray(3 * planeSize) { 1.0f }

        for (y in 0 until scaledH) {
            val rowOff = y * padW
            val srcOff = y * scaledW
            for (x in 0 until scaledW) {
                val px = pixels[srcOff + x]
                val r = ((px shr 16) and 0xFF) / 127.5f - 1.0f
                val g = ((px shr 8) and 0xFF) / 127.5f - 1.0f
                val b = (px and 0xFF) / 127.5f - 1.0f
                val idx = rowOff + x
                tensorData[idx] = r
                tensorData[planeSize + idx] = g
                tensorData[2 * planeSize + idx] = b
            }
        }

        val inputName = detSession.inputNames.first()
        val tensor = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(tensorData),
            longArrayOf(1, 3, padH.toLong(), padW.toLong())
        )
        return tensor.use { t ->
            detSession.run(mapOf(inputName to t)).use { results ->
                val rawOut = results[0] as OnnxTensor
                val shape = rawOut.info.shape
                val outH = shape[shape.size - 2].toInt()
                val outW = shape[shape.size - 1].toInt()
                val probs = FloatArray(outH * outW)
                rawOut.floatBuffer.get(probs)

                val primary = extractBoxesFromProbMap(
                    probs = probs,
                    mapW = outW,
                    mapH = outH,
                    padW = padW,
                    padH = padH,
                    scale = scale,
                    origW = src.width,
                    origH = src.height,
                    threshold = DET_THRESH
                )
                if (primary.isNotEmpty()) {
                    primary
                } else {
                    extractBoxesFromProbMap(
                        probs = probs,
                        mapW = outW,
                        mapH = outH,
                        padW = padW,
                        padH = padH,
                        scale = scale,
                        origW = src.width,
                        origH = src.height,
                        threshold = DET_FALLBACK_THRESH
                    )
                }
            }
        }
    }

    private fun extractBoxesFromProbMap(
        probs: FloatArray,
        mapW: Int,
        mapH: Int,
        padW: Int,
        padH: Int,
        scale: Float,
        origW: Int,
        origH: Int,
        threshold: Float
    ): List<TextBox> {
        val visited = BooleanArray(mapW * mapH)
        val boxes = mutableListOf<TextBox>()
        val queue = ArrayDeque<Int>()

        val sx = (padW.toFloat() / mapW.toFloat()) / scale
        val sy = (padH.toFloat() / mapH.toFloat()) / scale

        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                val startIdx = y * mapW + x
                if (visited[startIdx] || probs[startIdx] < threshold) continue

                var minX = x; var maxX = x; var minY = y; var maxY = y; var area = 0
                visited[startIdx] = true
                queue.addLast(startIdx)

                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val cy = cur / mapW
                    val cx = cur % mapW
                    area++
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy

                    val neighbors = intArrayOf(cur - 1, cur + 1, cur - mapW, cur + mapW)
                    for (n in neighbors) {
                        if (n < 0 || n >= probs.size || visited[n]) continue
                        val ny = n / mapW
                        val nx = n % mapW
                        if (abs(nx - cx) + abs(ny - cy) != 1) continue
                        if (probs[n] >= threshold) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                }

                if (area >= 6) {
                    val boxH = (maxY - minY + 1) * sy
                    val padY = (boxH * 0.28f).roundToInt().coerceAtLeast(4)
                    val padX = (boxH * 0.35f).roundToInt().coerceAtLeast(6)
                    val left = ((minX * sx).roundToInt() - padX).coerceIn(0, origW - 1)
                    val top = ((minY * sy).roundToInt() - padY).coerceIn(0, origH - 1)
                    val right = (((maxX + 1) * sx).roundToInt() + padX).coerceIn(left + 1, origW)
                    val bottom = (((maxY + 1) * sy).roundToInt() + padY).coerceIn(top + 1, origH)
                    if (right - left >= 10 && bottom - top >= 8) {
                        boxes.add(TextBox(left, top, right, bottom))
                    }
                }
            }
        }

        return boxes
    }

    /**
     * Verified `rec_latin.u8.onnx` recognizer:
     * - Input `x`: FLOAT32 `[1, 1, 48, targetW]` (1-channel luminance grayscale in `[-1.0, +1.0]`)
     * - Output 0 `ids`: INT64 `[1, T]` (already argmaxed CTC token IDs; `0` = blank, `1..818` = charset)
     * - Output 1 `conf`: FLOAT32 `[1, T]` (per-timestep confidence)
     */
    private fun recognizeTextLine(
        env: OrtEnvironment,
        recSession: OrtSession,
        crop: Bitmap,
        charset: List<String>
    ): String {
        val ratio = crop.width.toFloat() / crop.height.toFloat().coerceAtLeast(1f)
        val targetW = (REC_INPUT_H * ratio).roundToInt().coerceIn(32, 1280)
        val resized = Bitmap.createScaledBitmap(crop, targetW, REC_INPUT_H, true)
        val pixels = IntArray(targetW * REC_INPUT_H)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, REC_INPUT_H)
        resized.recycle()

        val plane = targetW * REC_INPUT_H
        val data = FloatArray(plane)
        for (i in 0 until plane) {
            val px = pixels[i]
            val r = ((px shr 16) and 0xFF) / 255f
            val g = ((px shr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f
            val gray = 0.299f * r + 0.587f * g + 0.114f * b
            data[i] = gray * 2f - 1f
        }

        val inputName = recSession.inputNames.first()
        val tensor = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(data),
            longArrayOf(1, 1, REC_INPUT_H.toLong(), targetW.toLong())
        )

        return tensor.use { t ->
            recSession.run(mapOf(inputName to t)).use { results ->
                val idsTensor = results[0] as OnnxTensor
                val shape = idsTensor.info.shape
                val timeSteps = shape.last().toInt()
                val ids = LongArray(timeSteps)
                idsTensor.longBuffer.get(ids)

                val confs: FloatArray? = if (results.size() > 1) {
                    runCatching {
                        val confTensor = results[1] as OnnxTensor
                        FloatArray(timeSteps).also { confTensor.floatBuffer.get(it) }
                    }.getOrNull()
                } else null

                val sb = StringBuilder()
                var prevIdx = -1L
                for (step in 0 until timeSteps) {
                    val id = ids[step]
                    if (id != 0L && id != prevIdx) {
                        val conf = confs?.getOrNull(step) ?: 1f
                        val charIdx = (id - 1L).toInt()
                        if (charIdx in charset.indices && conf >= 0.18f) {
                            sb.append(charset[charIdx])
                        }
                    }
                    prevIdx = id
                }
                sb.toString().trim()
            }
        }
    }

    // =========================================================================
    // Digital PDF / Spreadsheet / Deep Content Detail Extractors
    // =========================================================================

    private fun extractSpreadsheetSummaryFields(
        wb: com.dlocker.app.viewer.SpreadsheetWorkbook,
        out: MutableMap<String, String>
    ) {
        val sheet = wb.sheets.firstOrNull() ?: return
        out["Sheets"] = "${wb.sheets.size} (${sheet.name})"
        out["Total Rows"] = "${(sheet.rows.size - 1).coerceAtLeast(0)} records"
        if (sheet.rows.size >= 2) {
            val headers = sheet.rows[0]
            val firstRow = sheet.rows[1]
            for (i in headers.indices) {
                val h = headers[i].trim()
                val v = firstRow.getOrNull(i)?.trim().orEmpty()
                if (h.isNotBlank() && v.isNotBlank() && out.size < 10) {
                    out[h] = v
                }
            }
        }
    }

    private fun extractFromDigitalPdf(bytes: ByteArray): String {
        return runCatching {
            PDDocument.load(ByteArrayInputStream(bytes)).use { pd ->
                PDFTextStripper().getText(pd).orEmpty().trim()
            }
        }.getOrDefault("")
    }

    private fun extractPlainTextFromHtml(html: String): String {
        return html
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), "\n")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    fun extractRuleBasedMetadata(text: String): Map<String, String> {
        if (text.isBlank()) return emptyMap()
        val fields = LinkedHashMap<String, String>()

        fun putIfNew(key: String, value: String) {
            val k = key.trim()
            val v = value.trim()
            if (k.isBlank() || v.isBlank() || k.lowercase() in NOISE_KEYS) return
            if (fields.keys.none { it.equals(k, ignoreCase = true) } &&
                fields.values.none { it.equals(v, ignoreCase = true) }
            ) {
                fields[k] = v
            }
        }

        // 1. High-value structured document identifiers
        VEHICLE_REG_REGEX.find(text)?.let {
            putIfNew("Vehicle Reg No", it.groupValues[1].uppercase().replace(Regex("\\s+"), "-"))
        }
        POLICY_NO_REGEX.find(text)?.let { putIfNew("Policy No", it.groupValues[1].uppercase()) }
        INVOICE_NO_REGEX.find(text)?.let {
            if (!fields.containsKey("Policy No")) {
                putIfNew("Reference / Bill No", it.groupValues[1].uppercase())
            }
        }
        PAN_REGEX.find(text)?.let { putIfNew("PAN No", it.groupValues[1].uppercase()) }
        AADHAAR_REGEX.find(text)?.let { putIfNew("ID Number", it.groupValues[1]) }
        PASSPORT_REGEX.find(text)?.let { putIfNew("Passport No", it.groupValues[1].uppercase()) }
        DRIVING_LICENSE_REGEX.find(text)?.let { putIfNew("Driving Licence No", it.groupValues[1].uppercase()) }
        GSTIN_REGEX.find(text)?.let { putIfNew("GSTIN", it.groupValues[1].uppercase()) }
        IFSC_REGEX.find(text)?.let { putIfNew("IFSC Code", it.groupValues[1].uppercase()) }
        ACCOUNT_NO_REGEX.find(text)?.let { putIfNew("Account No", it.groupValues[1]) }
        CHASSIS_REGEX.find(text)?.let { putIfNew("Chassis / VIN", it.groupValues[1].uppercase()) }
        ENGINE_REGEX.find(text)?.let { putIfNew("Engine No", it.groupValues[1].uppercase()) }
        HOLDER_NAME_REGEX.find(text)?.let { putIfNew("Name", it.groupValues[1].trim()) }
        DOB_REGEX.find(text)?.let { putIfNew("Date of Birth", it.groupValues[1].trim()) }
        ISSUE_DATE_REGEX.find(text)?.let { putIfNew("Issue Date", it.groupValues[1].trim()) }
        EXPIRY_DATE_REGEX.find(text)?.let { putIfNew("Valid Upto / Expiry", it.groupValues[1].trim()) }
        AMOUNT_REGEX.find(text)?.let { putIfNew("Amount", it.groupValues[1].trim()) }
        EMAIL_REGEX.find(text)?.let { putIfNew("Email", it.groupValues[1].trim()) }
        PHONE_REGEX.find(text)?.let { putIfNew("Phone", it.groupValues[1].trim()) }

        val lines = text
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // 2. Same-line `Key: Value` or `Key - Value` segments
        val segments = lines
            .flatMap { it.split('|') }
            .map { it.trim() }
            .filter { it.length in 4..120 }

        for (seg in segments) {
            if (fields.size >= 14) break
            val m = KEY_VALUE_LINE_REGEX.matchEntire(seg) ?: continue
            val rawKey = m.groupValues[1].trim()
            val rawVal = m.groupValues[2].trim()
            if (rawKey.length >= 2 && rawVal.isNotBlank()) {
                putIfNew(rawKey, rawVal)
            }
        }

        // 3. Adjacent-line `Label` (line i) -> `Value` (line i+1) extraction (very common on ID cards & forms!)
        var idx = 0
        while (idx < lines.size - 1 && fields.size < 14) {
            val line = lines[idx]
            val cleanLabel = line.trimEnd(':', '-', ' ').trim()
            val nextLine = lines[idx + 1]
            val isExplicitLabel = line.endsWith(":") || cleanLabel.lowercase() in KNOWN_MULTILINE_LABELS
            val nextLooksLikeValue = nextLine.length in 2..90 &&
                !nextLine.endsWith(":") &&
                nextLine.lowercase() !in KNOWN_MULTILINE_LABELS
            if (isExplicitLabel && cleanLabel.length in 2..30 && nextLooksLikeValue) {
                putIfNew(cleanLabel, nextLine)
                idx += 2
            } else {
                idx += 1
            }
        }

        return fields
    }

    fun extractExpiryEpochMillis(text: String): Long? {
        val match = EXPIRY_DATE_REGEX.find(text) ?: return null
        val rawDate = match.groupValues[1].trim()
        val patterns = listOf(
            "dd/MM/yyyy", "dd-MM-yyyy", "dd.MM.yyyy",
            "yyyy-MM-dd", "yyyy/MM/dd", "dd/MM/yy", "dd-MM-yy"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(rawDate)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }
}
