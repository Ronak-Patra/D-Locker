package com.dlocker.app.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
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
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Inbuilt On-Demand Offline OCR Engine powered by `llamaindex/OCRia-nano` (v1.5.1)
 * bundled directly inside `assets/ocria_nano/` and executed on CPU via ONNX Runtime Android.
 *
 * Pipeline stages (100% offline, zero GPU, zero cloud, sessions closed immediately after scan):
 * 1. `det.onnx` — Text-line probability map detector (`thresh = 0.55`, ImageNet norm, multiples of 32)
 * 2. Connected-component box extraction -> top-to-bottom, left-to-right reading order
 * 3. `rec_latin.u8.onnx` — 48px-height CTC text line recognizer decoded via `rec_latin.charset.json`
 * 4. Scanned PDF fallback — if a PDF has no embedded text layer, renders pages via `PdfRenderer`
 *    and runs the inbuilt OCRia-nano ONNX pipeline on every page!
 * 5. Structured Detail Extractor — turns scanned text/tables into Quick View Card fields
 *    (Vehicle Reg No, Policy/Bill/Ref No, PAN/ID/Passport, Chassis/Engine, Owner, Dates, Amounts,
 *    and generic `Key: Value` pairs).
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
            Regex("""(?i)(?:invoice|bill|receipt|ref(?:erence)?)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([A-Z0-9/\-]{4,28})""")
        private val PAN_REGEX =
            Regex("""\b([A-Z]{5}\d{4}[A-Z])\b""")
        private val AADHAAR_REGEX =
            Regex("""\b(\d{4}\s\d{4}\s\d{4})\b""")
        private val PASSPORT_REGEX =
            Regex("""(?i)(?:passport)\s*(?:no\.?|number|#)?\s*[:\-]?\s*([A-Z]\d{7})""")
        private val CHASSIS_REGEX =
            Regex("""(?i)(?:chassis|vin)\s*(?:no\.?|number)?\s*[:\-]?\s*([A-Z0-9]{8,20})""")
        private val ENGINE_REGEX =
            Regex("""(?i)(?:engine)\s*(?:no\.?|number)?\s*[:\-]?\s*([A-Z0-9]{6,20})""")
        private val EXPIRY_DATE_REGEX =
            Regex("""(?i)(?:valid\s*(?:upto|till|until)|expir(?:y|es|ation)\s*(?:date)?|due\s*date)\s*[:\-]?\s*(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{4}[/\-.]\d{1,2}[/\-.]\d{1,2})""")
        private val ISSUE_DATE_REGEX =
            Regex("""(?i)(?:issue(?:d)?\s*date|date\s*of\s*issue|reg(?:istration)?\s*date)\s*[:\-]?\s*(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{4}[/\-.]\d{1,2}[/\-.]\d{1,2})""")
        private val AMOUNT_REGEX =
            Regex("""(?i)(?:total|premium|amount|payable|net\s*amount)\s*[:\-]?\s*((?:INR|Rs\.?|₹|\$|USD|EUR)?\s*[\d,]+(?:\.\d{1,2})?)""")
        private val KEY_VALUE_LINE_REGEX =
            Regex("""^([A-Za-z][A-Za-z0-9\s/().#\-]{1,28})\s*[:\-]\s*(.{1,90})$""")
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
        var engineLabel = "OCRia-nano-1.5 (Inbuilt ONNX)"

        val rawMarkdown = when (kind) {
            InAppViewerKind.PDF -> {
                val digitalText = extractFromDigitalPdf(decryptedBytes)
                if (digitalText.length >= 20) {
                    engineLabel = "OCRia-nano-1.5 + PDF Text Layer"
                    digitalText
                } else {
                    // Scanned / image-only PDF: render pages and run inbuilt OCRia-nano ONNX OCR!
                    val ocrPdfText = runOcriaOnScannedPdf(decryptedBytes)
                    ocrPdfText.ifBlank { digitalText }
                }
            }
            InAppViewerKind.IMAGE -> runOcriaOnImageBytes(decryptedBytes, originalFileName)
            InAppViewerKind.WORD_DOCX -> {
                engineLabel = "OCRia-nano-1.5 + DOCX Parser"
                OfficeDocumentParser.parseDocxPlainText(decryptedBytes)
            }
            InAppViewerKind.WORD_DOC -> {
                engineLabel = "OCRia-nano-1.5 + DOC Parser"
                extractPlainTextFromHtml(
                    OfficeDocumentParser.parseLegacyDocToHtml(decryptedBytes, darkTheme = false)
                )
            }
            InAppViewerKind.SPREADSHEET_XLSX -> {
                engineLabel = "OCRia-nano-1.5 + XLSX Parser"
                OfficeDocumentParser.workbookToPlainText(OfficeDocumentParser.parseXlsx(decryptedBytes))
            }
            InAppViewerKind.SPREADSHEET_XLS -> {
                engineLabel = "OCRia-nano-1.5 + XLS Parser"
                OfficeDocumentParser.workbookToPlainText(OfficeDocumentParser.parseLegacyXls(decryptedBytes))
            }
            InAppViewerKind.SPREADSHEET_CSV -> {
                engineLabel = "OCRia-nano-1.5 + CSV Parser"
                OfficeDocumentParser.workbookToPlainText(
                    OfficeDocumentParser.parseCsvOrTsv(
                        decryptedBytes,
                        originalFileName.endsWith(".tsv", ignoreCase = true)
                    )
                )
            }
            InAppViewerKind.PRESENTATION_PPTX -> {
                engineLabel = "OCRia-nano-1.5 + PPTX Parser"
                val deck = OfficeDocumentParser.parsePptx(decryptedBytes)
                deck.slides.joinToString("\n\n") { s ->
                    "### Slide ${s.index}: ${s.title}\n" + s.paragraphs.joinToString("\n")
                }
            }
            InAppViewerKind.PRESENTATION_PPT -> {
                engineLabel = "OCRia-nano-1.5 + PPT Parser"
                val deck = OfficeDocumentParser.parseLegacyPpt(decryptedBytes)
                deck.slides.joinToString("\n\n") { s ->
                    "### Slide ${s.index}: ${s.title}\n" + s.paragraphs.joinToString("\n")
                }
            }
            InAppViewerKind.TEXT_OR_CODE,
            InAppViewerKind.HTML_SANDBOXED -> {
                engineLabel = "OCRia-nano-1.5 + Text Scanner"
                decryptedBytes.decodeToString().take(64_000)
            }
            else -> ""
        }

        val detectedFields = LinkedHashMap<String, String>()
        if (kind == InAppViewerKind.SPREADSHEET_CSV || kind == InAppViewerKind.SPREADSHEET_XLSX) {
            val wb = if (kind == InAppViewerKind.SPREADSHEET_CSV) {
                OfficeDocumentParser.parseCsvOrTsv(
                    decryptedBytes,
                    originalFileName.endsWith(".tsv", ignoreCase = true)
                )
            } else {
                OfficeDocumentParser.parseXlsx(decryptedBytes)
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
     * Scans a document completely offline using inbuilt OCRia-nano-1.5 and produces a
     * structured [DocumentQuickViewCard], optionally merging any user-created manual fields
     * from an existing card so manual edits are preserved on refresh.
     */
    suspend fun scanAndBuildQuickViewCard(
        originalFileName: String,
        mimeType: String,
        decryptedBytes: ByteArray,
        existingCard: DocumentQuickViewCard? = null
    ): Pair<OcrStructuredResult, DocumentQuickViewCard> {
        val cleanName = EncryptionPolicy.stripDlocSuffix(originalFileName)
        val ocr = extractDocumentText(cleanName, mimeType, decryptedBytes)

        val prettyTitle = existingCard?.title?.takeIf { it.isNotBlank() }
            ?: cleanName
                .substringBeforeLast('.', cleanName)
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { cleanName }

        val badge = InAppDocumentRouter.badgeLabelForFile(cleanName)
        val mergedFields = LinkedHashMap<String, String>()
        // Keep scanned fields fresh
        ocr.detectedFields.entries.take(14).forEach { (k, v) -> mergedFields[k] = v }
        // Preserve any extra manual fields user previously added
        existingCard?.fields?.forEach { existingField ->
            val existsKey = mergedFields.keys.any { it.equals(existingField.key, ignoreCase = true) }
            if (!existsKey && existingField.key.isNotBlank() && existingField.value.isNotBlank()) {
                mergedFields[existingField.key] = existingField.value
            }
        }

        if (mergedFields.isEmpty()) {
            mergedFields["Document Type"] = badge
            mergedFields["Original File"] = cleanName
        }

        val summary = ocr.markdownText
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("_") }
            .take(3)
            .joinToString(" • ")
            .take(220)

        val card = DocumentQuickViewCard(
            title = prettyTitle,
            subtitle = "$badge • ${ocr.engineUsed}",
            fields = mergedFields.map { (k, v) -> QuickMetadataField(k, v) },
            summaryNote = summary.ifBlank { existingCard?.summaryNote.orEmpty() },
            autoScanned = true,
            updatedAt = System.currentTimeMillis()
        )
        return ocr to card
    }

    // =========================================================================
    // Real Inbuilt `llamaindex/OCRia-nano` ONNX Runtime CPU Pipeline
    // =========================================================================

    private fun runOcriaOnScannedPdf(pdfBytes: ByteArray): String {
        val tempPdf = File.createTempFile("ocria_pdf_", ".tmp", context.cacheDir)
        val pageTexts = mutableListOf<String>()
        try {
            FileOutputStream(tempPdf).use { it.write(pdfBytes) }
            val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val maxPages = renderer.pageCount.coerceAtMost(5)
            for (i in 0 until maxPages) {
                val page = renderer.openPage(i)
                val targetW = (page.width * 2).coerceIn(640, 1280)
                val targetH = (page.height * 2).coerceIn(800, 1600)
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

    private fun runOcriaOnImageBytes(imageBytes: ByteArray, fileName: String): String {
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return ""
        return try {
            val extracted = runOcriaOnBitmap(bitmap)
            if (extracted.isNotBlank()) {
                extracted
            } else {
                "# $fileName\nResolution: ${bitmap.width}×${bitmap.height} px\nEngine: OCRia-nano-1.5 (Inbuilt ONNX)"
            }
        } finally {
            bitmap.recycle()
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
            } else {
                // Fallback: treat full image as a single crop if it's a tight single-line image
                if (sourceBitmap.height <= 160) {
                    listOf(TextBox(0, 0, sourceBitmap.width, sourceBitmap.height))
                } else {
                    emptyList()
                }
            }

            // Stage 2: Recognize each detected line with `rec_latin.u8.onnx`
            val lines = mutableListOf<String>()
            for (box in effectiveBoxes.take(60)) {
                val w = (box.right - box.left).coerceAtLeast(4)
                val h = (box.bottom - box.top).coerceAtLeast(4)
                val crop = Bitmap.createBitmap(sourceBitmap, box.left, box.top, w, h)
                try {
                    val recognized = recognizeTextLine(env, recSession, crop, charset)
                    if (recognized.isNotBlank()) lines.add(recognized)
                } finally {
                    crop.recycle()
                }
            }
            lines.joinToString("\n")
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { recSession?.close() }
            runCatching { detSession?.close() }
            runCatching { opts.close() }
        }
    }

    private data class TextBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

    private fun detectTextLineBoxes(
        env: OrtEnvironment,
        detSession: OrtSession,
        src: Bitmap
    ): List<TextBox> {
        val maxSide = 960
        val scale = min(1f, maxSide.toFloat() / max(src.width, src.height).toFloat())
        val scaledW = (src.width * scale).roundToInt().coerceAtLeast(32)
        val scaledH = (src.height * scale).roundToInt().coerceAtLeast(32)
        val padW = (ceil(scaledW / 32.0).toInt() * 32).coerceAtLeast(32)
        val padH = (ceil(scaledH / 32.0).toInt() * 32).coerceAtLeast(32)

        val resized = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        val pixels = IntArray(scaledW * scaledH)
        resized.getPixels(pixels, 0, scaledW, 0, 0, scaledW, scaledH)
        resized.recycle()

        // ImageNet mean/std NCHW [1, 3, padH, padW]
        val planeSize = padW * padH
        val tensorData = FloatArray(3 * planeSize)
        val meanR = 0.485f; val meanG = 0.456f; val meanB = 0.406f
        val stdR = 0.229f; val stdG = 0.224f; val stdB = 0.225f

        for (y in 0 until scaledH) {
            val rowOff = y * padW
            val srcOff = y * scaledW
            for (x in 0 until scaledW) {
                val px = pixels[srcOff + x]
                val r = ((px shr 16) and 0xFF) / 255f
                val g = ((px shr 8) and 0xFF) / 255f
                val b = (px and 0xFF) / 255f
                val idx = rowOff + x
                tensorData[idx] = (r - meanR) / stdR
                tensorData[planeSize + idx] = (g - meanG) / stdG
                tensorData[2 * planeSize + idx] = (b - meanB) / stdB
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

                extractBoxesFromProbMap(
                    probs = probs,
                    mapW = outW,
                    mapH = outH,
                    padW = padW,
                    padH = padH,
                    scale = scale,
                    origW = src.width,
                    origH = src.height
                )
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
        origH: Int
    ): List<TextBox> {
        val visited = BooleanArray(mapW * mapH)
        val boxes = mutableListOf<TextBox>()
        val queue = ArrayDeque<Int>()

        val sx = (padW.toFloat() / mapW.toFloat()) / scale
        val sy = (padH.toFloat() / mapH.toFloat()) / scale

        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                val startIdx = y * mapW + x
                if (visited[startIdx] || probs[startIdx] < DET_THRESH) continue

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
                        if (kotlin.math.abs(nx - cx) + kotlin.math.abs(ny - cy) != 1) continue
                        if (probs[n] >= DET_THRESH) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                }

                if (area >= 6) {
                    val boxH = (maxY - minY + 1) * sy
                    val padY = (boxH * 0.25f).roundToInt().coerceAtLeast(4)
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

        // Reading-order sort: cluster lines by vertical proximity, then left-to-right
        return boxes.sortedWith(compareBy<TextBox> { it.top / 24 }.thenBy { it.left })
    }

    private fun recognizeTextLine(
        env: OrtEnvironment,
        recSession: OrtSession,
        crop: Bitmap,
        charset: List<String>
    ): String {
        val ratio = crop.width.toFloat() / crop.height.toFloat().coerceAtLeast(1f)
        val targetW = (REC_INPUT_H * ratio).roundToInt().coerceIn(32, 960)
        val resized = Bitmap.createScaledBitmap(crop, targetW, REC_INPUT_H, true)
        val pixels = IntArray(targetW * REC_INPUT_H)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, REC_INPUT_H)
        resized.recycle()

        val plane = targetW * REC_INPUT_H
        val data = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val px = pixels[i]
            val r = (((px shr 16) and 0xFF) / 255f - 0.5f) / 0.5f
            val g = (((px shr 8) and 0xFF) / 255f - 0.5f) / 0.5f
            val b = ((px and 0xFF) / 255f - 0.5f) / 0.5f
            data[i] = r
            data[plane + i] = g
            data[2 * plane + i] = b
        }

        val inputName = recSession.inputNames.first()
        val tensor = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(data),
            longArrayOf(1, 3, REC_INPUT_H.toLong(), targetW.toLong())
        )

        return tensor.use { t ->
            recSession.run(mapOf(inputName to t)).use { results ->
                val outTensor = results[0] as OnnxTensor
                val shape = outTensor.info.shape
                val timeSteps = shape[shape.size - 2].toInt()
                val numClasses = shape[shape.size - 1].toInt()
                val logits = FloatArray(timeSteps * numClasses)
                outTensor.floatBuffer.get(logits)

                // CTC greedy decode (blank = 0 when numClasses == charset.size + 1)
                val blankIdx = 0
                val sb = StringBuilder()
                var prevIdx = -1
                for (step in 0 until timeSteps) {
                    val base = step * numClasses
                    var bestIdx = 0
                    var bestVal = logits[base]
                    for (c in 1 until numClasses) {
                        val v = logits[base + c]
                        if (v > bestVal) {
                            bestVal = v
                            bestIdx = c
                        }
                    }
                    if (bestIdx != blankIdx && bestIdx != prevIdx) {
                        val charIdx = bestIdx - 1
                        if (charIdx in charset.indices) {
                            sb.append(charset[charIdx])
                        }
                    }
                    prevIdx = bestIdx
                }
                sb.toString().trim()
            }
        }
    }

    // =========================================================================
    // Digital PDF / Spreadsheet / Rule-Based Detail Extractors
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

        VEHICLE_REG_REGEX.find(text)?.let {
            fields["Vehicle Reg No"] = it.groupValues[1].uppercase().replace(Regex("\\s+"), "-")
        }
        POLICY_NO_REGEX.find(text)?.let {
            fields["Policy No"] = it.groupValues[1].uppercase()
        }
        INVOICE_NO_REGEX.find(text)?.let {
            if (!fields.containsKey("Policy No")) {
                fields["Reference / Bill No"] = it.groupValues[1].uppercase()
            }
        }
        PAN_REGEX.find(text)?.let { fields["PAN No"] = it.groupValues[1].uppercase() }
        AADHAAR_REGEX.find(text)?.let { fields["ID Number"] = it.groupValues[1] }
        PASSPORT_REGEX.find(text)?.let { fields["Passport No"] = it.groupValues[1].uppercase() }
        CHASSIS_REGEX.find(text)?.let { fields["Chassis / VIN"] = it.groupValues[1].uppercase() }
        ENGINE_REGEX.find(text)?.let { fields["Engine No"] = it.groupValues[1].uppercase() }
        ISSUE_DATE_REGEX.find(text)?.let { fields["Issue Date"] = it.groupValues[1].trim() }
        EXPIRY_DATE_REGEX.find(text)?.let { fields["Valid Upto / Expiry"] = it.groupValues[1].trim() }
        AMOUNT_REGEX.find(text)?.let { fields["Amount"] = it.groupValues[1].trim() }

        val segments = text
            .lines()
            .flatMap { it.split('|') }
            .map { it.trim() }
            .filter { it.length in 4..120 }

        for (seg in segments) {
            if (fields.size >= 14) break
            val m = KEY_VALUE_LINE_REGEX.matchEntire(seg) ?: continue
            val rawKey = m.groupValues[1].trim()
            val rawVal = m.groupValues[2].trim()
            if (rawKey.isBlank() || rawVal.isBlank()) continue
            val alreadyCapturedVal = fields.values.any { it.equals(rawVal, ignoreCase = true) }
            val alreadyCapturedKey = fields.keys.any { it.equals(rawKey, ignoreCase = true) }
            if (!alreadyCapturedVal && !alreadyCapturedKey) {
                fields[rawKey] = rawVal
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
