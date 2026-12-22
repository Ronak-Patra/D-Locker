package com.dlocker.app.viewer

import com.dlocker.app.security.EncryptionPolicy

/**
 * Classifies every stored document strictly by its preserved original extension / MIME type
 * so D Locker renders ALL formats 100% INSIDE the app with ZERO external `ACTION_VIEW` handoffs.
 */
enum class InAppViewerKind {
    PDF,
    IMAGE,
    WORD_DOCX,
    WORD_DOC,
    SPREADSHEET_XLSX,
    SPREADSHEET_XLS,
    SPREADSHEET_CSV,
    PRESENTATION_PPTX,
    PRESENTATION_PPT,
    TEXT_OR_CODE,
    HTML_SANDBOXED,
    BINARY_INSPECTOR
}

object InAppDocumentRouter {

    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val textExts = setOf(
        "txt", "md", "markdown", "json", "xml", "yaml", "yml", "log", "ini", "cfg",
        "properties", "rtf", "kt", "java", "py", "js", "ts", "css", "sql", "sh"
    )

    fun resolveViewerKind(originalFileName: String, mimeType: String): InAppViewerKind {
        val ext = EncryptionPolicy.extractOriginalExtension(originalFileName)
        val mime = mimeType.lowercase()

        return when {
            ext == "pdf" || mime == "application/pdf" -> InAppViewerKind.PDF
            ext in imageExts || mime.startsWith("image/") -> InAppViewerKind.IMAGE
            ext == "docx" || mime.contains("wordprocessingml") -> InAppViewerKind.WORD_DOCX
            ext == "doc" || mime == "application/msword" -> InAppViewerKind.WORD_DOC
            ext == "xlsx" || mime.contains("spreadsheetml") -> InAppViewerKind.SPREADSHEET_XLSX
            ext == "xls" || mime == "application/vnd.ms-excel" -> InAppViewerKind.SPREADSHEET_XLS
            ext == "csv" || ext == "tsv" || mime == "text/csv" -> InAppViewerKind.SPREADSHEET_CSV
            ext == "pptx" || mime.contains("presentationml") -> InAppViewerKind.PRESENTATION_PPTX
            ext == "ppt" || mime == "application/vnd.ms-powerpoint" -> InAppViewerKind.PRESENTATION_PPT
            ext == "html" || ext == "htm" || mime == "text/html" -> InAppViewerKind.HTML_SANDBOXED
            ext in textExts || mime.startsWith("text/") -> InAppViewerKind.TEXT_OR_CODE
            else -> InAppViewerKind.BINARY_INSPECTOR
        }
    }

    fun badgeLabelForFile(originalFileName: String): String {
        val ext = EncryptionPolicy.extractOriginalExtension(originalFileName)
        return when {
            ext.isBlank() -> "FILE"
            ext == "jpeg" -> "JPG"
            ext.length > 4 -> ext.take(4).uppercase()
            else -> ext.uppercase()
        }
    }
}
