package com.example.model

import androidx.compose.runtime.Immutable

enum class DocFileType {
    PDF,
    DOCX,
    TXT,
    IMAGE
}

enum class ExplorerFilter(val label: String) {
    ALL("Semua"),
    PDF("PDF"),
    WORD("Word"),
    DOCS("Docs")
}

enum class ExplorerRoot {
    INTERNAL,
    EXTERNAL,
    WORKSPACE,
    EXPORTS
}

enum class ViewerMode {
    PREVIEW,
    READING,
    EDIT
}

enum class ImageExportFormat(val extension: String, val mimeType: String) {
    PNG("png", "image/png"),
    JPG("jpg", "image/jpeg")
}

enum class SortOption(val label: String) {
    DATE_DESC("Terbaru"),
    NAME_ASC("Nama A-Z"),
    SIZE_DESC("Ukuran")
}

@Immutable
data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val isPrimary: Boolean,
    val isRemovable: Boolean,
    val directoryPath: String?,
    val uuid: String?
)

@Immutable
data class PdfDocumentItem(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val pageCount: Int,
    val isEncrypted: Boolean,
    val fileType: DocFileType,
    val uriString: String? = null
)

@Immutable
data class ExplorerEntry(
    val id: String,
    val name: String,
    val isDirectory: Boolean,
    val path: String,
    val uriString: String? = null,
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L,
    val subtitle: String = "",
    val documentItem: PdfDocumentItem? = null
)

@Immutable
data class TextAnnotationDraft(
    val id: String,
    val pageIndex: Int,
    val xNorm: Float,
    val yNorm: Float,
    val text: String,
    val fontSizePt: Float = 14f,
    val colorArgb: Int = 0xFF1A1A1A.toInt(),
    val coverBackground: Boolean = false
)

@Immutable
data class SignaturePlacement(
    val pageIndex: Int,
    val xNorm: Float,
    val yNorm: Float,
    val widthNorm: Float = 0.34f,
    val signatureFilePath: String,
    val signerName: String,
    val includeTimestampSeal: Boolean = true
)

@Immutable
data class ImagePlacement(
    val pageIndex: Int,
    val xNorm: Float,
    val yNorm: Float,
    val widthNorm: Float = 0.38f,
    val imageFilePath: String
)

@Immutable
data class SavedSignature(
    val id: String,
    val name: String,
    val filePath: String,
    val createdAt: Long
)

@Immutable
data class SearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val occurrenceInPage: Int
)

enum class SaveFormatCategory(val label: String) {
    PDF("PDF"),
    WORD("Word"),
    DOCS("Docs")
}

enum class PdfVersionOption(
    val label: String,
    val detail: String,
    val pdfBoxVersion: Float,
    val extension: String = "pdf",
    val mimeType: String = "application/pdf"
) {
    V1_4("PDF 1.4", "Kompatibel luas (Acrobat 5+)", 1.4f),
    V1_5("PDF 1.5", "Kompresi objek lebih efisien", 1.5f),
    V1_6("PDF 1.6", "Standar dokumen modern", 1.6f),
    V1_7("PDF 1.7", "ISO 32000-1 (Direkomendasikan)", 1.7f)
}

enum class WordVersionOption(
    val label: String,
    val detail: String,
    val extension: String,
    val mimeType: String,
    val compatMode: Int
) {
    WORD_2007(
        "Word 2007/2010 (.docx)",
        "OOXML compatibilityMode v12",
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        12
    ),
    WORD_2013(
        "Word 2013/2016 (.docx)",
        "OOXML compatibilityMode v15",
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        15
    ),
    WORD_365(
        "Word 2019/365 (.docx)",
        "Standar terbaru compatibilityMode v16",
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        16
    ),
    WORD_97_2003(
        "Word 97–2003 (.doc)",
        "Format RTF kompatibel Word lama",
        "doc",
        "application/msword",
        97
    )
}

enum class DocsVersionOption(
    val label: String,
    val detail: String,
    val extension: String,
    val mimeType: String
) {
    DOCS_TXT("Teks Polos (.txt)", "UTF-8 universal dan ringan", "txt", "text/plain"),
    DOCS_HTML("Docs Web (.html)", "Tata letak terformat untuk Docs/browser", "html", "text/html"),
    DOCS_RTF("Rich Text (.rtf)", "Kompatibel Google Docs, WordPad & LibreOffice", "rtf", "application/rtf"),
    DOCS_MD("Markdown (.md)", "Teks terstruktur per halaman", "md", "text/markdown")
}

enum class SaveDestination(val label: String) {
    ORIGINAL_FOLDER("Folder Asal"),
    WORKSPACE("PDroidF"),
    EXPORTS("Ekspor")
}

