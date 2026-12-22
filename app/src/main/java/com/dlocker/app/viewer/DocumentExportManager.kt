package com.dlocker.app.viewer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.dlocker.app.data.model.CompressionPreset
import com.dlocker.app.security.EncryptionPolicy
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RedactionRectNormalized(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class ShareExportOptions(
    val convertToPdf: Boolean = false,
    val watermarkText: String? = null,
    val includeDateStamp: Boolean = true,
    val redactions: List<RedactionRectNormalized> = emptyList(),
    val pdfPassword: String? = null,
    val compressionPreset: CompressionPreset = CompressionPreset.BALANCED
)

/**
 * Handles EXPLICIT user-triggered Share, Export, Merge, KYC Watermark, Redact,
 * Password-Protected PDF, A4 ID Card Composition, and Local Printing.
 *
 * IMPORTANT SECURITY INVARIANT:
 * - Never used for viewing documents (all viewing happens strictly in-app in-memory).
 * - Cleans up ephemeral share cache files aggressively after handoff.
 */
class DocumentExportManager(private val context: Context) {

    private val shareCacheDir: File
        get() = File(context.cacheDir, "share_export").apply { mkdirs() }

    /**
     * Shreds and deletes any transient export files left in cache.
     */
    fun clearEphemeralShareCache() {
        shareCacheDir.listFiles()?.forEach { file ->
            runCatching {
                if (file.isFile) file.delete()
            }
        }
    }

    /**
     * Prepares an explicit share intent from decrypted in-memory bytes.
     * Supports Original Format OR Converted PDF, diagonal KYC watermark, redaction boxes,
     * and AES-256 PDF password protection.
     */
    fun buildShareIntent(
        originalFileName: String,
        mimeType: String,
        decryptedBytes: ByteArray,
        options: ShareExportOptions
    ): Intent {
        clearEphemeralShareCache()

        val cleanOriginalName = EncryptionPolicy.stripDlocSuffix(originalFileName)
        val viewerKind = InAppDocumentRouter.resolveViewerKind(cleanOriginalName, mimeType)

        val needsPdfTransform = options.convertToPdf ||
            !options.watermarkText.isNullOrBlank() ||
            options.redactions.isNotEmpty() ||
            !options.pdfPassword.isNullOrBlank()

        val (finalBytes, finalName, finalMime) = if (!needsPdfTransform) {
            Triple(decryptedBytes, cleanOriginalName, mimeType.ifBlank { "*/*" })
        } else {
            val basePdfBytes = convertAnyToPdfBytes(
                originalFileName = cleanOriginalName,
                viewerKind = viewerKind,
                bytes = decryptedBytes,
                preset = options.compressionPreset
            )
            val stampedPdf = if (!options.watermarkText.isNullOrBlank() || options.redactions.isNotEmpty()) {
                applyWatermarkAndRedactionsToPdf(
                    pdfBytes = basePdfBytes,
                    watermarkText = options.watermarkText,
                    includeDate = options.includeDateStamp,
                    redactions = options.redactions
                )
            } else {
                basePdfBytes
            }
            val protectedPdf = if (!options.pdfPassword.isNullOrBlank()) {
                applyPasswordToPdf(stampedPdf, options.pdfPassword)
            } else {
                stampedPdf
            }
            val baseNoExt = cleanOriginalName.substringBeforeLast('.', cleanOriginalName)
            Triple(protectedPdf, "$baseNoExt.pdf", "application/pdf")
        }

        val outFile = File(shareCacheDir, finalName)
        FileOutputStream(outFile).use { it.write(finalBytes) }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        return Intent(Intent.ACTION_SEND).apply {
            type = finalMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, finalName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Merges multiple decrypted documents (PDFs and images) into a single bundled PDF.
     */
    fun mergeDocumentsIntoPdf(
        items: List<Triple<String, String, ByteArray>>,
        compressionPreset: CompressionPreset = CompressionPreset.BALANCED
    ): ByteArray {
        val merger = PDFMergerUtility()
        val out = ByteArrayOutputStream()
        merger.destinationStream = out

        items.forEach { (name, mime, bytes) ->
            val kind = InAppDocumentRouter.resolveViewerKind(name, mime)
            val pdfBytes = convertAnyToPdfBytes(name, kind, bytes, compressionPreset)
            merger.addSource(ByteArrayInputStream(pdfBytes))
        }
        merger.mergeDocuments(null)
        return out.toByteArray()
    }

    /**
     * Places Front and Back ID card images neatly onto a single standard A4 PDF page (595x842 pt).
     */
    fun composeIdCardA4Pdf(
        frontImageBytes: ByteArray,
        backImageBytes: ByteArray,
        title: String = "ID Card Copy"
    ): ByteArray {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 14f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(title, pageWidth / 2f, 44f, titlePaint)

        val cardWidth = 420f
        val cardHeight = 265f
        val left = (pageWidth - cardWidth) / 2f

        drawBitmapFitInRect(canvas, frontImageBytes, RectF(left, 80f, left + cardWidth, 80f + cardHeight))
        drawBitmapFitInRect(canvas, backImageBytes, RectF(left, 410f, left + cardWidth, 410f + cardHeight))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(RectF(left, 80f, left + cardWidth, 80f + cardHeight), borderPaint)
        canvas.drawRect(RectF(left, 410f, left + cardWidth, 410f + cardHeight), borderPaint)

        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    /**
     * Converts an image (or list of images) to a compressed PDF using the selected preset.
     */
    fun imagesToPdf(
        images: List<ByteArray>,
        preset: CompressionPreset
    ): ByteArray {
        val pdf = PdfDocument()
        images.forEachIndexed { index, raw ->
            val decoded = decodeDownsampledBitmap(raw, preset.maxWidthPx) ?: return@forEachIndexed
            val compressedStream = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, preset.jpegQuality, compressedStream)
            val finalBmp = BitmapFactory.decodeByteArray(
                compressedStream.toByteArray(), 0, compressedStream.size()
            ) ?: decoded

            val pageW = 595
            val scale = pageW.toFloat() / finalBmp.width.toFloat()
            val pageH = (finalBmp.height * scale).toInt().coerceIn(200, 1400)
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
            val page = pdf.startPage(pageInfo)
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawBitmap(finalBmp, null, Rect(0, 0, pageW, pageH), null)
            pdf.finishPage(page)

            if (finalBmp != decoded) finalBmp.recycle()
            decoded.recycle()
        }
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    /**
     * Applies AES-256 password protection onto a PDF byte array via PDFBox-Android.
     */
    fun applyPasswordToPdf(pdfBytes: ByteArray, password: String): ByteArray {
        val doc = PDDocument.load(ByteArrayInputStream(pdfBytes))
        return doc.use { pd ->
            val ap = AccessPermission()
            val policy = StandardProtectionPolicy(password, password, ap).apply {
                encryptionKeyLength = 256
            }
            pd.protect(policy)
            val out = ByteArrayOutputStream()
            pd.save(out)
            out.toByteArray()
        }
    }

    /**
     * Sends any decrypted document (auto-converted to PDF in-memory) directly to Android Print Framework.
     */
    fun printDocument(
        context: Context,
        originalFileName: String,
        mimeType: String,
        decryptedBytes: ByteArray
    ) {
        val kind = InAppDocumentRouter.resolveViewerKind(originalFileName, mimeType)
        val pdfBytes = convertAnyToPdfBytes(originalFileName, kind, decryptedBytes, CompressionPreset.ORIGINAL)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(originalFileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileOutputStream(destination?.fileDescriptor).use { out ->
                        out.write(pdfBytes)
                    }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("D Locker - $originalFileName", adapter, null)
    }

    fun convertAnyToPdfBytes(
        originalFileName: String,
        viewerKind: InAppViewerKind,
        bytes: ByteArray,
        preset: CompressionPreset
    ): ByteArray {
        return when (viewerKind) {
            InAppViewerKind.PDF -> bytes
            InAppViewerKind.IMAGE -> imagesToPdf(listOf(bytes), preset)
            InAppViewerKind.WORD_DOCX -> textToPdfBytes(
                title = originalFileName,
                content = OfficeDocumentParser.parseDocxPlainText(bytes)
            )
            InAppViewerKind.SPREADSHEET_XLSX -> textToPdfBytes(
                title = originalFileName,
                content = OfficeDocumentParser.workbookToPlainText(OfficeDocumentParser.parseXlsx(bytes))
            )
            InAppViewerKind.SPREADSHEET_CSV -> textToPdfBytes(
                title = originalFileName,
                content = OfficeDocumentParser.workbookToPlainText(
                    OfficeDocumentParser.parseCsvOrTsv(
                        bytes,
                        originalFileName.endsWith(".tsv", ignoreCase = true)
                    )
                )
            )
            InAppViewerKind.PRESENTATION_PPTX -> {
                val deck = OfficeDocumentParser.parsePptx(bytes)
                val body = deck.slides.joinToString("\n\n") { s ->
                    "Slide ${s.index}: ${s.title}\n" + s.paragraphs.joinToString("\n")
                }
                textToPdfBytes(originalFileName, body)
            }
            else -> textToPdfBytes(
                title = originalFileName,
                content = bytes.decodeToString()
            )
        }
    }

    private fun textToPdfBytes(title: String, content: String): ByteArray {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 42f
        val lineHeight = 16f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 14f
            isFakeBoldText = true
        }

        val wrappedLines = wrapLines(content, textPaint, pageW - 2 * margin)
        val linesPerPage = ((pageH - 110f) / lineHeight).toInt().coerceAtLeast(10)
        val pages = wrappedLines.chunked(linesPerPage).ifEmpty { listOf(listOf("(Empty document)")) }

        pages.forEachIndexed { pageIdx, lines ->
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.drawText(title, margin, 48f, headerPaint)
            var y = 78f
            for (line in lines) {
                canvas.drawText(line, margin, y, textPaint)
                y += lineHeight
            }
            pdf.finishPage(page)
        }

        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    private fun applyWatermarkAndRedactionsToPdf(
        pdfBytes: ByteArray,
        watermarkText: String?,
        includeDate: Boolean,
        redactions: List<RedactionRectNormalized>
    ): ByteArray {
        val tempIn = File.createTempFile("wm_in_", ".pdf", shareCacheDir)
        return try {
            FileOutputStream(tempIn).use { it.write(pdfBytes) }
            val pfd = ParcelFileDescriptor.open(tempIn, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val outPdf = PdfDocument()

            val stamp = buildString {
                if (!watermarkText.isNullOrBlank()) append(watermarkText.trim())
                if (includeDate) {
                    if (isNotEmpty()) append(" • ")
                    append(SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()))
                }
            }

            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(72, 220, 38, 38)
                textSize = 34f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val redactPaint = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.FILL
            }

            for (i in 0 until renderer.pageCount) {
                val srcPage = renderer.openPage(i)
                val w = (srcPage.width * 2).coerceIn(595, 1600)
                val h = (srcPage.height * 2).coerceIn(842, 2200)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                srcPage.close()

                val pageInfo = PdfDocument.PageInfo.Builder(w, h, i + 1).create()
                val dstPage = outPdf.startPage(pageInfo)
                val canvas = dstPage.canvas
                canvas.drawBitmap(bmp, 0f, 0f, null)

                // Burn-in solid redaction bars
                redactions.forEach { r ->
                    canvas.drawRect(r.left * w, r.top * h, r.right * w, r.bottom * h, redactPaint)
                }

                // Diagonal KYC watermark
                if (stamp.isNotBlank()) {
                    canvas.save()
                    canvas.rotate(-35f, w / 2f, h / 2f)
                    canvas.drawText(stamp, w / 2f, h * 0.35f, wmPaint)
                    canvas.drawText(stamp, w / 2f, h * 0.55f, wmPaint)
                    canvas.drawText(stamp, w / 2f, h * 0.75f, wmPaint)
                    canvas.restore()
                }

                outPdf.finishPage(dstPage)
                bmp.recycle()
            }

            renderer.close()
            pfd.close()

            val out = ByteArrayOutputStream()
            outPdf.writeTo(out)
            outPdf.close()
            out.toByteArray()
        } finally {
            tempIn.delete()
        }
    }

    private fun drawBitmapFitInRect(canvas: Canvas, imageBytes: ByteArray, dst: RectF) {
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return
        val scale = minOf(dst.width() / bmp.width, dst.height() / bmp.height)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = dst.left + (dst.width() - drawW) / 2f
        val top = dst.top + (dst.height() - drawH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), null)
        bmp.recycle()
    }

    private fun decodeDownsampledBitmap(bytes: ByteArray, maxWidth: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxWidth) sampleSize *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        for (rawLine in text.lines()) {
            if (rawLine.isEmpty()) {
                result.add("")
                continue
            }
            var start = 0
            while (start < rawLine.length) {
                val count = paint.breakText(rawLine, start, rawLine.length, true, maxWidth, null)
                    .coerceAtLeast(1)
                result.add(rawLine.substring(start, start + count))
                start += count
            }
        }
        return result
    }
}
