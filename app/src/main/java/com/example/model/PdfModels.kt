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
