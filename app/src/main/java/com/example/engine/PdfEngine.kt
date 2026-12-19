package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaScannerConnection
import android.net.Uri
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Xml
import com.example.model.DocFileType
import com.example.model.DocsVersionOption
import com.example.model.ExplorerEntry
import com.example.model.ImageExportFormat
import com.example.model.ImagePlacement
import com.example.model.PdfDocumentItem
import com.example.model.PdfVersionOption
import com.example.model.SaveDestination
import com.example.model.SavedSignature
import com.example.model.SearchMatch
import com.example.model.SignaturePlacement
import com.example.model.StorageVolumeInfo
import com.example.model.TextAnnotationDraft
import com.example.model.WordVersionOption
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.rendering.ImageType
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min

class PdfPasswordRequiredException : Exception("Dokumen PDF dilindungi kata sandi.")
class PdfWrongPasswordException : Exception("Kata sandi salah.")

class PdfEngine(private val context: Context) {
    private val initMutex = Mutex()
    private val renderMutex = Mutex()
    @Volatile
    private var initialized = false

    private var cachedRenderPath: String? = null
    private var cachedRenderModified: Long = -1L
    private var cachedRenderLength: Long = -1L
    private var cachedPfd: ParcelFileDescriptor? = null
    private var cachedNativeRenderer: PdfRenderer? = null
    private var scratchRenderBitmap: Bitmap? = null

    val documentsDir: File by lazy {
        File(context.filesDir, "documents").apply { mkdirs() }
    }

    val exportsDir: File by lazy {
        File(context.filesDir, "exports").apply { mkdirs() }
    }

    val signaturesDir: File by lazy {
        File(context.filesDir, "signatures").apply { mkdirs() }
    }

    private suspend fun ensureInit() {
        if (!initialized) {
            initMutex.withLock {
                if (!initialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    initialized = true
                }
            }
        }
    }

    suspend fun ensureStarterDocumentIfEmpty() = withContext(Dispatchers.IO) {
        ensureInit()
        val existing = documentsDir.listFiles().orEmpty().filter { it.isFile }
        if (existing.isEmpty()) {
            val starter = File(documentsDir, "Panduan_PDroidF.pdf")
            PDDocument().use { doc ->
                val page1 = PDPage(PDRectangle.A4)
                doc.addPage(page1)
                PDPageContentStream(doc, page1).use { cs ->
                    cs.setNonStrokingColor(209, 41, 32)
                    cs.addRect(0f, PDRectangle.A4.height - 92f, PDRectangle.A4.width, 92f)
                    cs.fill()

                    cs.beginText()
                    cs.setNonStrokingColor(255, 255, 255)
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 24f)
                    cs.newLineAtOffset(48f, PDRectangle.A4.height - 56f)
                    cs.showText("PDroidF — Editor & Suite PDF")
                    cs.endText()

                    val lines = listOf(
                        "Selamat datang di PDroidF oleh Goldfimger.",
                        "",
                        "Fitur Utama yang Tersedia:",
                        "1. Edit Teks PDF: Ketuk tombol Edit Teks untuk menambah atau mengganti teks.",
                        "2. Tanda Tangan Digital: Gambar tanda tangan lalu tempel dengan segel SHA-256.",
                        "3. Pencarian Kata & Kalimat: Gunakan ikon Cari di bilah atas viewer.",
                        "4. Mode Baca & Fullscreen: Nikmati membaca bebas gangguan dengan bilah zoom.",
                        "5. Zoom Gestur & Slider: Cubit layar atau geser slider +/- di mode biasa & baca.",
                        "6. Keamanan Kata Sandi: Enkripsi dan buka kunci PDF dengan password.",
                        "7. Pindai Kamera & OCR: Pindai dokumen fisik dan ekstrak teks otomatis.",
                        "8. Konversi & Ekspor: Ekspor ke PDF, Word (.docx), Docs (.txt), PNG, dan JPG.",
                        "",
                        "Tip: Tahan lama berkas di tab Dokumen untuk Hapus, Rename, atau Info."
                    )
                    cs.beginText()
                    cs.setNonStrokingColor(30, 30, 30)
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(48f, PDRectangle.A4.height - 140f)
                    lines.forEach { line ->
                        cs.showText(sanitizePdfText(line))
                        cs.newLineAtOffset(0f, -22f)
                    }
                    cs.endText()
                }

                val page2 = PDPage(PDRectangle.A4)
                doc.addPage(page2)
                PDPageContentStream(doc, page2).use { cs ->
                    cs.beginText()
                    cs.setNonStrokingColor(209, 41, 32)
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 18f)
                    cs.newLineAtOffset(48f, PDRectangle.A4.height - 64f)
                    cs.showText("Halaman 2 — Contoh Pengujian Pencarian & Tanda Tangan")
                    cs.endText()

                    val p2Lines = listOf(
                        "Dokumen ini dapat dicari menggunakan fitur Search PDroidF.",
                        "Coba cari kata 'Material You', 'Goldfimger', atau 'tanda tangan'.",
                        "",
                        "Material You (Monet) secara dinamis menyesuaikan palet warna sistem",
                        "Android Anda dalam mode terang maupun mode gelap.",
                        "",
                        "Area Tanda Tangan:",
                        "________________________________________",
                        "Ditandatangani secara digital di PDroidF"
                    )
                    cs.beginText()
                    cs.setNonStrokingColor(40, 40, 40)
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(48f, PDRectangle.A4.height - 110f)
                    p2Lines.forEach { line ->
                        cs.showText(sanitizePdfText(line))
                        cs.newLineAtOffset(0f, -22f)
                    }
                    cs.endText()
                }
                doc.save(starter)
            }
        }
    }

    suspend fun listDocuments(): List<PdfDocumentItem> = withContext(Dispatchers.IO) {
        ensureInit()
        val files = documentsDir.listFiles().orEmpty().filter { it.isFile && isSupportedDocExt(it.extension) }
        files.map { file -> fileToDocItem(file) }.sortedByDescending { it.lastModified }
    }

    suspend fun listExplorerEntries(directory: File): List<ExplorerEntry> = withContext(Dispatchers.IO) {
        val children = directory.listFiles().orEmpty()
        children.mapNotNull { file ->
            if (file.isDirectory && !file.name.startsWith(".")) {
                ExplorerEntry(
                    id = file.absolutePath,
                    name = file.name,
                    isDirectory = true,
                    path = file.absolutePath,
                    lastModified = file.lastModified(),
                    subtitle = "Folder"
                )
            } else if (file.isFile && isSupportedDocExt(file.extension)) {
                val docItem = fileToDocItem(file, fastFolderScan = true)
                ExplorerEntry(
                    id = docItem.id,
                    name = docItem.name,
                    isDirectory = false,
                    path = docItem.path,
                    sizeBytes = docItem.sizeBytes,
                    lastModified = docItem.lastModified,
                    subtitle = buildDocSubtitle(docItem),
                    documentItem = docItem
                )
            } else {
                null
            }
        }
    }

    suspend fun listSafTreeEntries(treeUri: Uri, parentDocumentId: String? = null): List<ExplorerEntry> =
        withContext(Dispatchers.IO) {
            val targetDocId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val entries = mutableListOf<ExplorerEntry>()
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol) ?: ""
                    val size = if (!cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val lastMod = if (!cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (isDir) {
                        entries.add(
                            ExplorerEntry(
                                id = docId,
                                name = name,
                                isDirectory = true,
                                path = docId,
                                uriString = docUri.toString(),
                                lastModified = lastMod,
                                subtitle = "Folder"
                            )
                        )
                    } else if (isSupportedDocExt(ext) || isSupportedDocMime(mime)) {
                        val fileType = classifyFileType(ext, mime)
                        val item = PdfDocumentItem(
                            id = docUri.toString(),
                            name = name,
                            path = docId,
                            sizeBytes = size,
                            lastModified = lastMod,
                            pageCount = 0,
                            isEncrypted = false,
                            fileType = fileType,
                            uriString = docUri.toString()
                        )
                        entries.add(
                            ExplorerEntry(
                                id = docUri.toString(),
                                name = name,
                                isDirectory = false,
                                path = docId,
                                uriString = docUri.toString(),
                                sizeBytes = size,
                                lastModified = lastMod,
                                subtitle = buildDocSubtitle(item),
                                documentItem = item
                            )
                        )
                    }
                }
            }
            entries
        }

    fun detectStorageVolumes(): List<StorageVolumeInfo> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val volumes = storageManager?.storageVolumes.orEmpty()
        val mapped = volumes.mapIndexed { idx, vol ->
            val dirPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                vol.directory?.absolutePath
            } else if (vol.isPrimary) {
                @Suppress("DEPRECATION")
                Environment.getExternalStorageDirectory()?.absolutePath
            } else {
                null
            }
            val desc = vol.getDescription(context)?.takeIf { it.isNotBlank() }
                ?: if (vol.isPrimary) "Penyimpanan Internal" else "Penyimpanan Eksternal"
            StorageVolumeInfo(
                id = vol.uuid ?: if (vol.isPrimary) "primary" else "vol_$idx",
                label = desc,
                isPrimary = vol.isPrimary,
                isRemovable = vol.isRemovable || !vol.isPrimary,
                directoryPath = dirPath,
                uuid = vol.uuid
            )
        }
        return if (mapped.isEmpty()) {
            @Suppress("DEPRECATION")
            val fallbackPath = Environment.getExternalStorageDirectory()?.absolutePath
            listOf(
                StorageVolumeInfo(
                    id = "primary",
                    label = "Penyimpanan Internal",
                    isPrimary = true,
                    isRemovable = false,
                    directoryPath = fallbackPath,
                    uuid = null
                )
            )
        } else {
            mapped
        }
    }

    fun createOpenTreeIntentForVolume(isExternal: Boolean): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            val volumes = storageManager?.storageVolumes.orEmpty()
            val targetVol = if (isExternal) {
                volumes.firstOrNull { !it.isPrimary || it.isRemovable }
            } else {
                volumes.firstOrNull { it.isPrimary }
            }
            targetVol?.createOpenDocumentTreeIntent()?.let { return it }
        }
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
    }

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun createAllFilesAccessIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            if (appIntent.resolveActivity(context.packageManager) != null) {
                return appIntent
            }
            return Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }

    suspend fun listDirectDirectoryEntries(directory: File): List<ExplorerEntry> = withContext(Dispatchers.IO) {
        if (!directory.exists() || !directory.isDirectory || !directory.canRead()) {
            return@withContext emptyList()
        }
        listExplorerEntries(directory)
    }

    suspend fun listInternalRootWithQuickDocs(primaryDir: File?): List<ExplorerEntry> =
        withContext(Dispatchers.IO) {
            // Standard File Manager behavior: when primary storage root is readable,
            // show ONLY actual folders and files directly in /storage/emulated/0
            // so files from subfolders never overlap or duplicate at root.
            if (primaryDir != null && primaryDir.exists() && primaryDir.canRead()) {
                return@withContext listExplorerEntries(primaryDir)
            }

            // Fallback ONLY when All Files Access isn't granted yet and root isn't readable:
            // surface indexed documents so the screen isn't blank until permission is granted.
            val resultMap = LinkedHashMap<String, ExplorerEntry>()
            queryMediaStoreDocuments().forEach { entry ->
                resultMap.putIfAbsent(entry.id, entry)
            }
            if (resultMap.isEmpty()) {
                listExplorerEntries(documentsDir)
                    .filter { !it.isDirectory }
                    .forEach { entry -> resultMap.putIfAbsent(entry.id, entry) }
            }
            resultMap.values.toList()
        }

    private fun queryMediaStoreDocuments(): List<ExplorerEntry> {
        val entries = mutableListOf<ExplorerEntry>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )
        @Suppress("DEPRECATION")
        projection.add(MediaStore.Files.FileColumns.DATA)

        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} IN (?,?,?,?,?) OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "text/plain",
            "application/rtf",
            "%.pdf",
            "%.docx",
            "%.doc",
            "%.txt",
            "%.rtf",
            "%.odt"
        )

        runCatching {
            context.contentResolver.query(
                uri,
                projection.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                var count = 0
                while (cursor.moveToNext() && count < 80) {
                    val name = if (nameCol >= 0) cursor.getString(nameCol) else null
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val fileName = name ?: dataPath?.substringAfterLast('/') ?: continue
                    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    if (!isSupportedDocExt(ext) && !isSupportedDocMime(mime)) continue

                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val contentUri = android.content.ContentUris.withAppendedId(uri, rowId)
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val modSec = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                    val lastMod = modSec * 1000L
                    val fileType = classifyFileType(ext, mime)

                    val directFile = dataPath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
                    val item = if (directFile != null) {
                        fileToDocItem(directFile, fastFolderScan = true)
                    } else {
                        PdfDocumentItem(
                            id = contentUri.toString(),
                            name = fileName,
                            path = dataPath ?: fileName,
                            sizeBytes = size,
                            lastModified = lastMod,
                            pageCount = 0,
                            isEncrypted = false,
                            fileType = fileType,
                            uriString = contentUri.toString()
                        )
                    }
                    entries.add(
                        ExplorerEntry(
                            id = item.id,
                            name = item.name,
                            isDirectory = false,
                            path = item.path,
                            uriString = item.uriString,
                            sizeBytes = item.sizeBytes,
                            lastModified = item.lastModified,
                            subtitle = buildDocSubtitle(item),
                            documentItem = item
                        )
                    )
                    count++
                }
            }
        }
        return entries
    }

    private fun buildDocSubtitle(doc: PdfDocumentItem): String {
        val metaPrefix = if (doc.fileType == DocFileType.PDF && doc.pageCount > 0) {
            "${doc.pageCount} hal • "
        } else {
            "${doc.fileType.name} • "
        }
        val sizeStr = com.example.util.formatFileSize(doc.sizeBytes)
        val dateStr = com.example.util.formatTimestamp(doc.lastModified)
        return if (dateStr.isNotEmpty()) "$metaPrefix$sizeStr • $dateStr" else "$metaPrefix$sizeStr"
    }

    suspend fun copySafPdfToWorkspaceForEditing(item: PdfDocumentItem): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                val direct = File(item.path)
                if (direct.exists() && direct.canRead() && direct.canWrite()) {
                    return@runCatching direct
                }
                val uriStr = item.uriString ?: return@runCatching direct
                val uri = Uri.parse(uriStr)
                val target = File(documentsDir, item.name)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                } ?: error("Tidak dapat membuka berkas dari folder perangkat.")
                target
            }
        }

    suspend fun readWordOrDocsText(item: PdfDocumentItem): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = item.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val tempFile = if (item.uriString != null) {
                val tmp = File(context.cacheDir, "preview_${System.currentTimeMillis()}.$ext")
                context.contentResolver.openInputStream(Uri.parse(item.uriString))?.use { input ->
                    FileOutputStream(tmp).use { output -> input.copyTo(output) }
                } ?: error("Tidak dapat membaca berkas.")
                tmp
            } else {
                File(item.path)
            }
            try {
                when (ext) {
                    "docx" -> extractDocxParagraphs(tempFile).joinToString("\n\n")
                    else -> tempFile.readText(Charsets.UTF_8)
                }
            } finally {
                if (item.uriString != null) tempFile.delete()
            }
        }
    }

    suspend fun convertWordOrDocsToPdf(item: PdfDocumentItem): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val text = readWordOrDocsText(item).getOrThrow()
            val pdfName = item.name.substringBeforeLast('.') + ".pdf"
            val sourceParent = File(item.path).parentFile
            val targetDir = if (
                sourceParent != null &&
                sourceParent.exists() &&
                sourceParent.canWrite() &&
                !sourceParent.absolutePath.startsWith(context.cacheDir.absolutePath)
            ) {
                sourceParent
            } else {
                documentsDir
            }
            val target = uniqueFile(targetDir, pdfName)
            createTextPdfInternal(target, item.name.substringBeforeLast('.'), text)
            notifyMediaScanner(target, "application/pdf")
            target
        }
    }

    suspend fun renameExplorerItem(item: PdfDocumentItem, newName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = newName.trim().ifBlank { error("Nama berkas tidak boleh kosong.") }
                val ext = item.name.substringAfterLast('.', "")
                val targetName = if (ext.isNotBlank() && !clean.endsWith(".$ext", ignoreCase = true)) {
                    "$clean.$ext"
                } else {
                    clean
                }
                if (item.uriString != null) {
                    val uri = Uri.parse(item.uriString)
                    if (DocumentsContract.isDocumentUri(context, uri)) {
                        val renamedUri = DocumentsContract.renameDocument(
                            context.contentResolver,
                            uri,
                            targetName
                        ) ?: error("Folder perangkat menolak perubahan nama.")
                        resolveDisplayName(renamedUri) ?: targetName
                    } else {
                        error("Izinkan akses penyimpanan penuh untuk mengubah nama berkas ini.")
                    }
                } else {
                    renameDocument(File(item.path), targetName).getOrThrow().name
                }
            }
        }

    suspend fun deleteExplorerItem(item: PdfDocumentItem): Boolean = withContext(Dispatchers.IO) {
        if (item.uriString != null) {
            runCatching {
                val uri = Uri.parse(item.uriString)
                if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                } else {
                    context.contentResolver.delete(uri, null, null) > 0
                }
            }.getOrDefault(false)
        } else {
            deleteDocument(File(item.path))
        }
    }

    private fun fileToDocItem(file: File, fastFolderScan: Boolean = false): PdfDocumentItem {
        val ext = file.extension.lowercase(Locale.ROOT)
        val fileType = classifyFileType(ext, "")
        var pageCount = 0
        var isEncrypted = false
        if (!fastFolderScan && fileType == DocFileType.PDF) {
            val quickInfo = inspectPdfMetadata(file, false)
            pageCount = quickInfo.first
            isEncrypted = quickInfo.second
        }
        return PdfDocumentItem(
            id = file.absolutePath,
            name = file.name,
            path = file.absolutePath,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
            pageCount = pageCount,
            isEncrypted = isEncrypted,
            fileType = fileType
        )
    }

    private fun isSupportedDocExt(ext: String): Boolean =
        ext.lowercase(Locale.ROOT) in setOf("pdf", "docx", "doc", "txt", "rtf", "odt")

    private fun isSupportedDocMime(mime: String): Boolean =
        mime == "application/pdf" ||
            mime.contains("wordprocessingml") ||
            mime == "application/msword" ||
            mime.startsWith("text/")

    private fun classifyFileType(ext: String, mime: String): DocFileType = when {
        ext == "pdf" || mime == "application/pdf" -> DocFileType.PDF
        ext in setOf("docx", "doc", "odt") || mime.contains("word") -> DocFileType.DOCX
        ext in setOf("txt", "rtf") || mime.startsWith("text/") -> DocFileType.TXT
        else -> DocFileType.IMAGE
    }

    private fun inspectPdfMetadata(file: File, fastFolderScan: Boolean = false): Pair<Int, Boolean> {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount to false
                }
            }
        } catch (_: SecurityException) {
            1 to true
        } catch (_: Exception) {
            if (fastFolderScan) {
                return 1 to false
            }
            try {
                PDDocument.load(file).use { doc ->
                    doc.numberOfPages to doc.isEncrypted
                }
            } catch (_: InvalidPasswordException) {
                1 to true
            } catch (_: Exception) {
                1 to false
            }
        }
    }

    suspend fun importUriToWorkspace(uri: Uri): Result<PdfDocumentItem> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val rawName = resolveDisplayName(uri) ?: "Dokumen_${System.currentTimeMillis()}.pdf"
            val ext = rawName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val destFile = when (ext) {
                "pdf" -> {
                    val target = uniqueFile(documentsDir, rawName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(target).use { output -> input.copyTo(output) }
                    } ?: error("Tidak dapat membaca berkas sumber.")
                    target
                }
                "jpg", "jpeg", "png", "webp" -> {
                    val bitmap = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    } ?: error("Gagal memuat gambar.")
                    val pdfName = rawName.substringBeforeLast('.') + ".pdf"
                    createPdfFromImagesInternal(uniqueFile(documentsDir, pdfName), listOf(bitmap))
                }
                "docx" -> {
                    val tempDocx = File(context.cacheDir, "import_${System.currentTimeMillis()}.docx")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tempDocx).use { output -> input.copyTo(output) }
                    } ?: error("Gagal membaca DOCX.")
                    val paragraphs = extractDocxParagraphs(tempDocx)
                    tempDocx.delete()
                    val pdfName = rawName.substringBeforeLast('.') + ".pdf"
                    createTextPdfInternal(
                        file = uniqueFile(documentsDir, pdfName),
                        title = rawName.substringBeforeLast('.'),
                        bodyText = paragraphs.joinToString("\n")
                    )
                }
                "txt" -> {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: ""
                    val pdfName = rawName.substringBeforeLast('.') + ".pdf"
                    createTextPdfInternal(
                        file = uniqueFile(documentsDir, pdfName),
                        title = rawName.substringBeforeLast('.'),
                        bodyText = text
                    )
                }
                else -> {
                    val target = uniqueFile(documentsDir, if (rawName.endsWith(".pdf", true)) rawName else "$rawName.pdf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(target).use { output -> input.copyTo(output) }
                    } ?: error("Tidak dapat membaca berkas.")
                    target
                }
            }
            val (pages, encrypted) = inspectPdfMetadata(destFile)
            PdfDocumentItem(
                id = destFile.absolutePath,
                name = destFile.name,
                path = destFile.absolutePath,
                sizeBytes = destFile.length(),
                lastModified = destFile.lastModified(),
                pageCount = pages,
                isEncrypted = encrypted,
                fileType = DocFileType.PDF
            )
        }
    }

    suspend fun createTextPdf(fileName: String, title: String, bodyText: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                val safeName = sanitizeFileName(fileName, "pdf")
                val target = uniqueFile(documentsDir, safeName)
                createTextPdfInternal(target, title, bodyText)
            }
        }

    private fun createTextPdfInternal(file: File, title: String, bodyText: String): File {
        PDDocument().use { doc ->
            val lines = wrapText(bodyText.ifBlank { "Dokumen baru dibuat di PDroidF." }, 76)
            val linesPerPage = 34
            val chunks = if (lines.isEmpty()) listOf(emptyList()) else lines.chunked(linesPerPage)
            chunks.forEachIndexed { idx, pageLines ->
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    var y = PDRectangle.A4.height - 56f
                    if (idx == 0 && title.isNotBlank()) {
                        cs.beginText()
                        cs.setNonStrokingColor(209, 41, 32)
                        cs.setFont(PDType1Font.HELVETICA_BOLD, 18f)
                        cs.newLineAtOffset(48f, y)
                        cs.showText(sanitizePdfText(title))
                        cs.endText()
                        y -= 34f
                    }
                    cs.beginText()
                    cs.setNonStrokingColor(30, 30, 30)
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(48f, y)
                    pageLines.forEach { line ->
                        cs.showText(sanitizePdfText(line))
                        cs.newLineAtOffset(0f, -20f)
                    }
                    cs.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    suspend fun createPdfFromImages(fileName: String, bitmaps: List<Bitmap>): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                val safeName = sanitizeFileName(fileName, "pdf")
                val target = uniqueFile(documentsDir, safeName)
                createPdfFromImagesInternal(target, bitmaps)
            }
        }

    private fun createPdfFromImagesInternal(file: File, bitmaps: List<Bitmap>): File {
        require(bitmaps.isNotEmpty()) { "Minimal satu gambar diperlukan." }
        PDDocument().use { doc ->
            bitmaps.forEach { bmp ->
                val scaled = scaleBitmapDown(bmp, 1800)
                val pageRect = PDRectangle.A4
                val page = PDPage(pageRect)
                doc.addPage(page)
                val pdImage = LosslessFactory.createFromImage(doc, scaled)
                val margin = 24f
                val availW = pageRect.width - margin * 2
                val availH = pageRect.height - margin * 2
                val ratio = min(availW / scaled.width, availH / scaled.height)
                val drawW = scaled.width * ratio
                val drawH = scaled.height * ratio
                val x = (pageRect.width - drawW) / 2f
                val y = (pageRect.height - drawH) / 2f
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImage, x, y, drawW, drawH)
                }
            }
            doc.save(file)
        }
        return file
    }

    suspend fun renameDocument(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = newName.trim().ifBlank { error("Nama berkas tidak boleh kosong.") }
            val ext = file.extension
            val targetName = if (ext.isNotBlank() && !clean.endsWith(".$ext", ignoreCase = true)) {
                "$clean.$ext"
            } else {
                clean
            }
            val dest = File(file.parentFile ?: documentsDir, targetName)
            if (dest.exists() && dest.absolutePath != file.absolutePath) {
                error("Nama berkas sudah digunakan.")
            }
            if (!file.renameTo(dest)) {
                error("Gagal mengubah nama berkas.")
            }
            dest
        }
    }

    suspend fun deleteDocument(file: File): Boolean = withContext(Dispatchers.IO) {
        file.exists() && file.delete()
    }

    suspend fun closeRenderSession() {
        renderMutex.withLock {
            closeRenderSessionLocked()
        }
    }

    private fun closeRenderSessionLocked() {
        runCatching { cachedNativeRenderer?.close() }
        runCatching { cachedPfd?.close() }
        runCatching { scratchRenderBitmap?.recycle() }
        cachedNativeRenderer = null
        cachedPfd = null
        cachedRenderPath = null
        cachedRenderModified = -1L
        cachedRenderLength = -1L
        scratchRenderBitmap = null
    }

    private fun acquireNativeRendererLocked(file: File): PdfRenderer {
        val path = file.absolutePath
        val mod = file.lastModified()
        val len = file.length()
        val existing = cachedNativeRenderer
        if (existing != null && cachedRenderPath == path && cachedRenderModified == mod && cachedRenderLength == len) {
            return existing
        }
        closeRenderSessionLocked()
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            val renderer = PdfRenderer(pfd)
            cachedPfd = pfd
            cachedNativeRenderer = renderer
            cachedRenderPath = path
            cachedRenderModified = mod
            cachedRenderLength = len
            renderer
        } catch (t: Throwable) {
            runCatching { pfd.close() }
            throw t
        }
    }

    private fun acquireScratchBitmapLocked(width: Int, height: Int): Bitmap {
        val current = scratchRenderBitmap
        if (current != null && !current.isRecycled && current.isMutable &&
            current.width == width && current.height == height &&
            current.config == Bitmap.Config.ARGB_8888
        ) {
            current.eraseColor(Color.WHITE)
            return current
        }
        runCatching { current?.recycle() }
        val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        fresh.eraseColor(Color.WHITE)
        scratchRenderBitmap = fresh
        return fresh
    }

    suspend fun getPageCount(file: File, password: String?): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (password.isNullOrEmpty()) {
                try {
                    return@runCatching renderMutex.withLock {
                        acquireNativeRendererLocked(file).pageCount
                    }
                } catch (_: SecurityException) {
                    closeRenderSession()
                    throw PdfPasswordRequiredException()
                } catch (_: Exception) {
                    closeRenderSession()
                    // Fall back to PDFBox
                }
            }
            ensureInit()
            loadPdfDocument(file, password).use { it.numberOfPages }
        }
    }

    suspend fun getPageMetadataAndRatios(
        file: File,
        password: String?
    ): Result<Pair<Int, List<Float>>> = withContext(Dispatchers.IO) {
        runCatching {
            if (password.isNullOrEmpty()) {
                try {
                    return@runCatching renderMutex.withLock {
                        val renderer = acquireNativeRendererLocked(file)
                        val count = renderer.pageCount
                        val maxProbe = min(count, 60)
                        val ratios = MutableList(count) { 1f / 1.414f }
                        for (i in 0 until maxProbe) {
                            currentCoroutineContext().ensureActive()
                            renderer.openPage(i).use { p ->
                                if (p.width > 0 && p.height > 0) {
                                    ratios[i] = p.width.toFloat() / p.height.toFloat()
                                }
                            }
                        }
                        count to ratios
                    }
                } catch (_: SecurityException) {
                    closeRenderSession()
                    throw PdfPasswordRequiredException()
                } catch (c: kotlinx.coroutines.CancellationException) {
                    throw c
                } catch (_: Exception) {
                    closeRenderSession()
                }
            }
            ensureInit()
            loadPdfDocument(file, password).use { doc ->
                val count = doc.numberOfPages
                val ratios = (0 until count).map { idx ->
                    val box = doc.getPage(idx).mediaBox
                    if (box.width > 0f && box.height > 0f) box.width / box.height else 1f / 1.414f
                }
                count to ratios
            }
        }
    }

    suspend fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        password: String?,
        renderScale: Float = 1.35f,
        maxWidthPx: Int = 960,
        preferHardwareBitmap: Boolean = false
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            currentCoroutineContext().ensureActive()
            if (password.isNullOrEmpty()) {
                try {
                    return@runCatching renderMutex.withLock {
                        currentCoroutineContext().ensureActive()
                        val renderer = acquireNativeRendererLocked(file)
                        if (pageIndex < 0 || pageIndex >= renderer.pageCount) {
                            error("Halaman di luar jangkauan.")
                        }
                        renderer.openPage(pageIndex).use { page ->
                            val rawW = max(1, (page.width * renderScale).toInt())
                            val cappedW = min(rawW, maxWidthPx)
                            val effectiveScale = cappedW.toFloat() / max(1, page.width)
                            val width = max(1, (page.width * effectiveScale).toInt())
                            val height = max(1, (page.height * effectiveScale).toInt())
                            if (preferHardwareBitmap && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                val scratch = acquireScratchBitmapLocked(width, height)
                                page.render(scratch, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val gpuBmp = runCatching {
                                    scratch.copy(Bitmap.Config.HARDWARE, false)
                                }.getOrNull()
                                if (gpuBmp != null) {
                                    return@use gpuBmp
                                }
                            }
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                } catch (_: SecurityException) {
                    closeRenderSession()
                    throw PdfPasswordRequiredException()
                } catch (c: kotlinx.coroutines.CancellationException) {
                    throw c
                } catch (_: Exception) {
                    closeRenderSession()
                    // Fall through to PDFBox so encrypted or non-standard PDFs are handled accurately
                }
            }
            currentCoroutineContext().ensureActive()
            ensureInit()
            loadPdfDocument(file, password).use { doc ->
                currentCoroutineContext().ensureActive()
                val pdfRenderer = PDFRenderer(doc)
                val rendered = pdfRenderer.renderImage(pageIndex, min(renderScale, 1.4f), ImageType.RGB)
                if (preferHardwareBitmap && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val gpuBmp = runCatching {
                        rendered.copy(Bitmap.Config.HARDWARE, false)
                    }.getOrNull()
                    if (gpuBmp != null) {
                        rendered.recycle()
                        return@runCatching gpuBmp
                    }
                }
                rendered
            }
        }
    }

    suspend fun extractAllPagesText(file: File, password: String?): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                loadPdfDocument(file, password).use { doc ->
                    val stripper = PDFTextStripper()
                    (1..doc.numberOfPages).map { pageNum ->
                        stripper.startPage = pageNum
                        stripper.endPage = pageNum
                        stripper.getText(doc).trim()
                    }
                }
            }
        }

    suspend fun searchInDocument(
        file: File,
        password: String?,
        query: String
    ): Result<List<SearchMatch>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val pagesText = extractAllPagesText(file, password).getOrThrow()
            val matches = mutableListOf<SearchMatch>()
            pagesText.forEachIndexed { pageIndex, text ->
                var startIdx = 0
                var count = 0
                while (true) {
                    val foundIdx = text.indexOf(trimmed, startIdx, ignoreCase = true)
                    if (foundIdx < 0) break
                    val snippetStart = max(0, foundIdx - 28)
                    val snippetEnd = min(text.length, foundIdx + trimmed.length + 38)
                    val snippet = text.substring(snippetStart, snippetEnd)
                        .replace('\n', ' ')
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    matches.add(
                        SearchMatch(
                            pageIndex = pageIndex,
                            snippet = if (snippetStart > 0) "...$snippet..." else snippet,
                            occurrenceInPage = count
                        )
                    )
                    count++
                    startIdx = foundIdx + trimmed.length
                }
            }
            matches
        }
    }

    suspend fun applyTextEditsToPdf(
        file: File,
        password: String?,
        edits: List<TextAnnotationDraft>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            require(edits.isNotEmpty()) { "Tidak ada perubahan teks untuk disimpan." }
            loadPdfDocument(file, password).use { doc ->
                val wasEncrypted = doc.isEncrypted
                if (wasEncrypted) {
                    doc.isAllSecurityToBeRemoved = true
                }
                edits.forEach { edit ->
                    if (edit.pageIndex in 0 until doc.numberOfPages) {
                        val page = doc.getPage(edit.pageIndex)
                        val box = page.mediaBox
                        val pdfX = (edit.xNorm.coerceIn(0.05f, 0.90f)) * box.width
                        val pdfY = (1f - edit.yNorm.coerceIn(0.05f, 0.95f)) * box.height
                        val lines = edit.text.split("\n").ifEmpty { listOf(edit.text) }
                        PDPageContentStream(
                            doc,
                            page,
                            PDPageContentStream.AppendMode.APPEND,
                            true,
                            true
                        ).use { cs ->
                            if (edit.coverBackground) {
                                val maxChars = lines.maxOfOrNull { it.length } ?: 10
                                val boxW = max(90f, maxChars * edit.fontSizePt * 0.58f + 16f)
                                val boxH = lines.size * (edit.fontSizePt * 1.35f) + 10f
                                cs.setNonStrokingColor(255, 255, 255)
                                cs.addRect(pdfX - 6f, pdfY - boxH + edit.fontSizePt + 4f, boxW, boxH)
                                cs.fill()
                            }
                            val r = Color.red(edit.colorArgb)
                            val g = Color.green(edit.colorArgb)
                            val b = Color.blue(edit.colorArgb)
                            cs.beginText()
                            cs.setNonStrokingColor(r, g, b)
                            cs.setFont(PDType1Font.HELVETICA_BOLD, edit.fontSizePt)
                            cs.newLineAtOffset(pdfX, pdfY)
                            lines.forEachIndexed { idx, line ->
                                if (idx > 0) {
                                    cs.newLineAtOffset(0f, -(edit.fontSizePt * 1.3f))
                                }
                                cs.showText(sanitizePdfText(line))
                            }
                            cs.endText()
                        }
                    }
                }
                if (wasEncrypted && !password.isNullOrEmpty()) {
                    val policy = StandardProtectionPolicy(password, password, AccessPermission()).apply {
                        encryptionKeyLength = 128
                    }
                    doc.protect(policy)
                }
                saveAtomically(doc, file)
            }
            closeRenderSession()
            file
        }
    }

    suspend fun applySignatureToPdf(
        file: File,
        password: String?,
        placement: SignaturePlacement
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val sigBmp = BitmapFactory.decodeFile(placement.signatureFilePath)
                ?: error("Gambar tanda tangan tidak ditemukan.")
            val docBytes = file.readBytes()
            val digestHex = sha256Short(docBytes)
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

            loadPdfDocument(file, password).use { doc ->
                val wasEncrypted = doc.isEncrypted
                if (wasEncrypted) {
                    doc.isAllSecurityToBeRemoved = true
                }
                val pageIdx = placement.pageIndex.coerceIn(0, doc.numberOfPages - 1)
                val page = doc.getPage(pageIdx)
                val box = page.mediaBox
                val drawW = box.width * placement.widthNorm.coerceIn(0.15f, 0.7f)
                val aspect = sigBmp.height.toFloat() / max(1, sigBmp.width)
                val drawH = drawW * aspect
                val pdfX = (placement.xNorm.coerceIn(0.05f, 0.85f) * box.width)
                    .coerceAtMost(box.width - drawW - 16f)
                val pdfY = ((1f - placement.yNorm.coerceIn(0.08f, 0.92f)) * box.height)
                    .coerceIn(36f, box.height - drawH - 16f)

                val pdImage = LosslessFactory.createFromImage(doc, sigBmp)
                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { cs ->
                    if (placement.includeTimestampSeal) {
                        cs.setStrokingColor(180, 38, 30)
                        cs.setLineWidth(1.2f)
                        cs.addRect(pdfX - 6f, pdfY - 26f, drawW + 12f, drawH + 32f)
                        cs.stroke()
                    }
                    cs.drawImage(pdImage, pdfX, pdfY, drawW, drawH)
                    if (placement.includeTimestampSeal) {
                        cs.beginText()
                        cs.setNonStrokingColor(60, 60, 60)
                        cs.setFont(PDType1Font.HELVETICA, 7.5f)
                        cs.newLineAtOffset(pdfX, pdfY - 12f)
                        cs.showText(sanitizePdfText("Signed: ${placement.signerName} | $timestamp"))
                        cs.newLineAtOffset(0f, -9f)
                        cs.showText(sanitizePdfText("SHA256: $digestHex"))
                        cs.endText()
                    }
                }

                if (wasEncrypted && !password.isNullOrEmpty()) {
                    val policy = StandardProtectionPolicy(password, password, AccessPermission()).apply {
                        encryptionKeyLength = 128
                    }
                    doc.protect(policy)
                }
                saveAtomically(doc, file)
            }
            closeRenderSession()
            file
        }
    }

    suspend fun copyImageUriToCache(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: error("Gagal memuat gambar yang dipilih.")
            val scaled = scaleBitmapDown(bitmap, 1600)
            val cacheFile = File(context.cacheDir, "editor_img_${System.currentTimeMillis()}.png")
            FileOutputStream(cacheFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 96, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            cacheFile
        }
    }

    suspend fun applyImageToPdf(
        file: File,
        password: String?,
        placement: ImagePlacement
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val rawBmp = BitmapFactory.decodeFile(placement.imageFilePath)
                ?: error("Berkas gambar tidak ditemukan.")
            val bmp = scaleBitmapDown(rawBmp, 1600)

            try {
                loadPdfDocument(file, password).use { doc ->
                    val wasEncrypted = doc.isEncrypted
                    if (wasEncrypted) {
                        doc.isAllSecurityToBeRemoved = true
                    }
                    val pageIdx = placement.pageIndex.coerceIn(0, doc.numberOfPages - 1)
                    val page = doc.getPage(pageIdx)
                    val box = page.mediaBox
                    val aspect = bmp.height.toFloat() / max(1, bmp.width)
                    val desiredW = box.width * placement.widthNorm.coerceIn(0.08f, 0.98f)
                    val desiredH = desiredW * aspect
                    val maxH = box.height * 0.98f
                    val finalH = desiredH.coerceAtMost(maxH)
                    val finalW = if (desiredH > maxH) finalH / max(0.01f, aspect) else desiredW

                    val centerPdfX = placement.xNorm.coerceIn(0f, 1f) * box.width
                    val centerPdfY = (1f - placement.yNorm.coerceIn(0f, 1f)) * box.height
                    val pdfX = (centerPdfX - finalW / 2f).coerceIn(0f, max(0f, box.width - finalW))
                    val pdfY = (centerPdfY - finalH / 2f).coerceIn(0f, max(0f, box.height - finalH))

                    val pdImage = LosslessFactory.createFromImage(doc, bmp)
                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        cs.drawImage(pdImage, pdfX, pdfY, finalW, finalH)
                    }

                    if (wasEncrypted && !password.isNullOrEmpty()) {
                        val policy = StandardProtectionPolicy(password, password, AccessPermission()).apply {
                            encryptionKeyLength = 128
                        }
                        doc.protect(policy)
                    }
                    saveAtomically(doc, file)
                }
            } finally {
                if (bmp !== rawBmp) bmp.recycle()
                rawBmp.recycle()
            }
            closeRenderSession()
            file
        }
    }

    suspend fun protectPdfWithPassword(
        file: File,
        currentPassword: String?,
        newPassword: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            require(newPassword.isNotBlank()) { "Kata sandi baru tidak boleh kosong." }
            loadPdfDocument(file, currentPassword).use { doc ->
                val policy = StandardProtectionPolicy(newPassword, newPassword, AccessPermission()).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(policy)
                saveAtomically(doc, file)
            }
            closeRenderSession()
            file
        }
    }

    suspend fun removePdfPassword(file: File, currentPassword: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                loadPdfDocument(file, currentPassword).use { doc ->
                    doc.isAllSecurityToBeRemoved = true
                    saveAtomically(doc, file)
                }
                closeRenderSession()
                file
            }
        }

    fun resolveSaveDirectory(originalFile: File, destination: SaveDestination): File {
        return when (destination) {
            SaveDestination.ORIGINAL_FOLDER -> {
                val parent = originalFile.parentFile
                if (parent != null &&
                    parent.exists() &&
                    !parent.absolutePath.startsWith(context.cacheDir.absolutePath) &&
                    canWriteDirectory(parent)
                ) {
                    parent
                } else {
                    documentsDir
                }
            }
            SaveDestination.WORKSPACE -> documentsDir
            SaveDestination.EXPORTS -> exportsDir
        }
    }

    private fun canWriteDirectory(dir: File): Boolean {
        if (dir.canWrite()) return true
        return runCatching {
            val probe = File(dir, ".pdroidf_probe_${System.currentTimeMillis()}")
            if (probe.createNewFile()) {
                probe.delete()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun formatDisplayFolder(dirOrFile: File): String {
        val dir = if (dirOrFile.isFile) dirOrFile.parentFile ?: dirOrFile else dirOrFile
        val path = dir.absolutePath
        val docsPath = documentsDir.absolutePath
        val exportsPath = exportsDir.absolutePath
        return when {
            path == docsPath -> "PDroidF / Ruang Kerja"
            path.startsWith("$docsPath/") -> "PDroidF / Ruang Kerja / ${path.removePrefix("$docsPath/")}"
            path == exportsPath -> "PDroidF / Ekspor"
            path.startsWith("$exportsPath/") -> "PDroidF / Ekspor / ${path.removePrefix("$exportsPath/")}"
            path == "/storage/emulated/0" -> "Internal"
            path.startsWith("/storage/emulated/0/") -> "Internal / ${path.removePrefix("/storage/emulated/0/").replace("/", " / ")}"
            else -> path
        }
    }

    private fun notifyMediaScanner(file: File, mimeType: String?) {
        runCatching {
            if (!file.absolutePath.startsWith(context.filesDir.absolutePath) &&
                !file.absolutePath.startsWith(context.cacheDir.absolutePath)
            ) {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    if (mimeType != null) arrayOf(mimeType) else null,
                    null
                )
            }
        }
    }

    suspend fun overwriteFileFromDraft(draftFile: File, targetFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                val parent = targetFile.parentFile ?: documentsDir
                if (!parent.exists()) parent.mkdirs()
                val temp = File(parent, ".save_${System.currentTimeMillis()}_${targetFile.name}")
                draftFile.copyTo(temp, overwrite = true)
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!temp.renameTo(targetFile)) {
                    temp.copyTo(targetFile, overwrite = true)
                    temp.delete()
                }
                closeRenderSession()
                notifyMediaScanner(targetFile, "application/pdf")
                targetFile
            }
        }

    suspend fun savePdfWithVersion(
        sourceFile: File,
        password: String?,
        outputName: String,
        version: PdfVersionOption,
        destination: SaveDestination,
        originalSourceFile: File = sourceFile
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val targetDir = resolveSaveDirectory(originalSourceFile, destination)
            val safeName = sanitizeFileName(outputName, version.extension)
            val dest = uniqueFile(targetDir, safeName)
            loadPdfDocument(sourceFile, password).use { doc ->
                doc.version = version.pdfBoxVersion
                doc.save(dest)
            }
            notifyMediaScanner(dest, version.mimeType)
            dest
        }
    }

    suspend fun convertPdfToWordVersion(
        sourceFile: File,
        password: String?,
        outputName: String,
        version: WordVersionOption,
        destination: SaveDestination,
        originalSourceFile: File = sourceFile
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val pages = extractAllPagesText(sourceFile, password).getOrThrow()
            val targetDir = resolveSaveDirectory(originalSourceFile, destination)
            val safeName = sanitizeFileName(outputName, version.extension)
            val dest = uniqueFile(targetDir, safeName)
            val title = outputName.ifBlank { originalSourceFile.nameWithoutExtension }
            if (version == WordVersionOption.WORD_97_2003) {
                writeRtfDocument(dest, title, pages)
            } else {
                writeSimpleDocx(dest, title, pages, compatMode = version.compatMode)
            }
            notifyMediaScanner(dest, version.mimeType)
            dest
        }
    }

    suspend fun convertPdfToDocsVersion(
        sourceFile: File,
        password: String?,
        outputName: String,
        version: DocsVersionOption,
        destination: SaveDestination,
        originalSourceFile: File = sourceFile
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val pages = extractAllPagesText(sourceFile, password).getOrThrow()
            val targetDir = resolveSaveDirectory(originalSourceFile, destination)
            val safeName = sanitizeFileName(outputName, version.extension)
            val dest = uniqueFile(targetDir, safeName)
            val title = outputName.ifBlank { originalSourceFile.nameWithoutExtension }
            when (version) {
                DocsVersionOption.DOCS_TXT -> {
                    val combined = pages.mapIndexed { idx, txt ->
                        "--- Halaman ${idx + 1} ---\n$txt"
                    }.joinToString("\n\n")
                    dest.writeText(combined, Charsets.UTF_8)
                }
                DocsVersionOption.DOCS_HTML -> writeHtmlDocument(dest, title, pages)
                DocsVersionOption.DOCS_RTF -> writeRtfDocument(dest, title, pages)
                DocsVersionOption.DOCS_MD -> writeMarkdownDocument(dest, title, pages)
            }
            notifyMediaScanner(dest, version.mimeType)
            dest
        }
    }

    suspend fun mergePdfFiles(
        sources: List<Pair<File, String?>>,
        outputName: String,
        destination: SaveDestination,
        originalSourceFile: File? = sources.firstOrNull()?.first
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            require(sources.size >= 2) { "Pilih minimal 2 berkas PDF untuk digabungkan." }
            val firstFile = originalSourceFile ?: sources.first().first
            val targetDir = resolveSaveDirectory(firstFile, destination)
            val safeName = sanitizeFileName(outputName, "pdf")
            val dest = uniqueFile(targetDir, safeName)

            val merger = PDFMergerUtility()
            val openDocs = mutableListOf<PDDocument>()
            try {
                val resultDoc = PDDocument()
                openDocs.add(resultDoc)
                for ((srcFile, pw) in sources) {
                    val srcDoc = loadPdfDocument(srcFile, pw)
                    if (srcDoc.isEncrypted) {
                        srcDoc.isAllSecurityToBeRemoved = true
                    }
                    openDocs.add(srcDoc)
                    merger.appendDocument(resultDoc, srcDoc)
                }
                saveAtomically(resultDoc, dest)
            } finally {
                openDocs.asReversed().forEach { doc ->
                    runCatching { doc.close() }
                }
            }
            closeRenderSession()
            notifyMediaScanner(dest, "application/pdf")
            dest
        }
    }

    suspend fun insertPdfIntoDocument(
        targetFile: File,
        targetPassword: String?,
        insertFile: File,
        insertPassword: String?,
        insertAfterPageIndex: Int?
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val baseDoc = loadPdfDocument(targetFile, targetPassword)
            val insertDoc = loadPdfDocument(insertFile, insertPassword)
            var resultDoc: PDDocument? = null
            try {
                val wasEncrypted = baseDoc.isEncrypted
                if (wasEncrypted) {
                    baseDoc.isAllSecurityToBeRemoved = true
                }
                if (insertDoc.isEncrypted) {
                    insertDoc.isAllSecurityToBeRemoved = true
                }

                if (insertAfterPageIndex == null) {
                    val merger = PDFMergerUtility()
                    merger.appendDocument(baseDoc, insertDoc)
                    if (wasEncrypted && !targetPassword.isNullOrEmpty()) {
                        val policy = StandardProtectionPolicy(targetPassword, targetPassword, AccessPermission()).apply {
                            encryptionKeyLength = 128
                        }
                        baseDoc.protect(policy)
                    }
                    saveAtomically(baseDoc, targetFile)
                } else {
                    val built = PDDocument()
                    resultDoc = built
                    val totalBase = baseDoc.numberOfPages
                    val clampedAfter = insertAfterPageIndex.coerceIn(0, (totalBase - 1).coerceAtLeast(0))
                    if (totalBase == 0) {
                        for (j in 0 until insertDoc.numberOfPages) {
                            built.importPage(insertDoc.getPage(j))
                        }
                    } else {
                        for (i in 0 until totalBase) {
                            built.importPage(baseDoc.getPage(i))
                            if (i == clampedAfter) {
                                for (j in 0 until insertDoc.numberOfPages) {
                                    built.importPage(insertDoc.getPage(j))
                                }
                            }
                        }
                    }
                    if (wasEncrypted && !targetPassword.isNullOrEmpty()) {
                        val policy = StandardProtectionPolicy(targetPassword, targetPassword, AccessPermission()).apply {
                            encryptionKeyLength = 128
                        }
                        built.protect(policy)
                    }
                    saveAtomically(built, targetFile)
                }
            } finally {
                runCatching { resultDoc?.close() }
                runCatching { insertDoc.close() }
                runCatching { baseDoc.close() }
            }
            closeRenderSession()
            targetFile
        }
    }

    suspend fun exportToPdfCopy(
        sourceFile: File,
        password: String?,
        outputName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val safeName = sanitizeFileName(outputName, "pdf")
            val dest = uniqueFile(exportsDir, safeName)
            loadPdfDocument(sourceFile, password).use { doc ->
                doc.save(dest)
            }
            dest
        }
    }

    suspend fun exportImagesFromPdf(
        file: File,
        password: String?,
        format: ImageExportFormat,
        singlePageIndex: Int? = null
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val total = getPageCount(file, password).getOrThrow()
            val indices = if (singlePageIndex != null && singlePageIndex in 0 until total) {
                listOf(singlePageIndex)
            } else {
                (0 until total).toList()
            }
            val baseName = file.nameWithoutExtension
            val compressFormat = if (format == ImageExportFormat.PNG) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            indices.map { idx ->
                val bmp = renderPageBitmap(file, idx, password, 2.0f).getOrThrow()
                val outFile = uniqueFile(exportsDir, "${baseName}_hal${idx + 1}.${format.extension}")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(compressFormat, 94, fos)
                }
                bmp.recycle()
                outFile
            }
        }
    }

    suspend fun convertPdfToDocx(file: File, password: String?): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pages = extractAllPagesText(file, password).getOrThrow()
                val outFile = uniqueFile(exportsDir, "${file.nameWithoutExtension}.docx")
                writeSimpleDocx(outFile, file.nameWithoutExtension, pages)
                outFile
            }
        }

    suspend fun convertPdfToTxt(file: File, password: String?): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pages = extractAllPagesText(file, password).getOrThrow()
                val outFile = uniqueFile(exportsDir, "${file.nameWithoutExtension}.txt")
                val combined = pages.mapIndexed { idx, txt ->
                    "--- Halaman ${idx + 1} ---\n$txt"
                }.joinToString("\n\n")
                outFile.writeText(combined)
                outFile
            }
        }

    suspend fun saveSignatureBitmap(name: String, bitmap: Bitmap): Result<SavedSignature> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = UUID.randomUUID().toString()
                val file = File(signaturesDir, "sig_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                SavedSignature(
                    id = id,
                    name = name.ifBlank { "Tanda Tangan" },
                    filePath = file.absolutePath,
                    createdAt = file.lastModified()
                )
            }
        }

    suspend fun listSavedSignatures(): List<SavedSignature> = withContext(Dispatchers.IO) {
        signaturesDir.listFiles().orEmpty()
            .filter { it.isFile && it.extension.equals("png", true) }
            .sortedByDescending { it.lastModified() }
            .mapIndexed { idx, file ->
                SavedSignature(
                    id = file.absolutePath,
                    name = "Tanda Tangan #${idx + 1}",
                    filePath = file.absolutePath,
                    createdAt = file.lastModified()
                )
            }
    }

    suspend fun deleteSignature(filePath: String): Boolean = withContext(Dispatchers.IO) {
        File(filePath).delete()
    }

    private fun loadPdfDocument(file: File, password: String?): PDDocument {
        return try {
            if (password.isNullOrEmpty()) {
                PDDocument.load(file)
            } else {
                PDDocument.load(file, password)
            }
        } catch (e: InvalidPasswordException) {
            if (password.isNullOrEmpty()) {
                throw PdfPasswordRequiredException()
            } else {
                throw PdfWrongPasswordException()
            }
        }
    }

    private fun saveAtomically(doc: PDDocument, target: File) {
        val temp = File(target.parentFile ?: documentsDir, ".tmp_${System.currentTimeMillis()}_${target.name}")
        doc.save(temp)
        if (target.exists()) {
            target.delete()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    private fun writeSimpleDocx(dest: File, title: String, pages: List<String>, compatMode: Int = 16) {
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings" Target="settings.xml"/>
</Relationships>"""

        val settingsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:compat>
    <w:compatSetting w:name="compatibilityMode" w:uri="http://schemas.microsoft.com/office/word" w:val="$compatMode"/>
  </w:compat>
</w:settings>"""

        val bodyXml = buildString {
            append("""<w:p><w:r><w:rPr><w:b/><w:sz w:val="32"/></w:rPr><w:t>""")
            append(escapeXml(title))
            append("""</w:t></w:r></w:p>""")
            pages.forEachIndexed { idx, pageText ->
                append("""<w:p><w:r><w:rPr><w:b/><w:color w:val="B3261E"/></w:rPr><w:t>Halaman ${idx + 1}</w:t></w:r></w:p>""")
                val lines = pageText.ifBlank { "(Halaman tanpa teks — gunakan OCR untuk halaman pindaian)" }.split("\n")
                lines.forEach { line ->
                    append("""<w:p><w:r><w:t xml:space="preserve">""")
                    append(escapeXml(line))
                    append("""</w:t></w:r></w:p>""")
                }
            }
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodyXml
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr>
  </w:body>
</w:document>"""

        ZipOutputStream(FileOutputStream(dest)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zip.write(docRels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/settings.xml"))
            zip.write(settingsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    private fun escapeRtf(input: String): String = buildString(input.length + 16) {
        for (ch in input) {
            when {
                ch == '\\' -> append("\\\\")
                ch == '{' -> append("\\{")
                ch == '}' -> append("\\}")
                ch == '\r' -> {}
                ch == '\n' -> append("\\par\n")
                ch.code in 32..126 -> append(ch)
                else -> append("\\u${ch.code}?")
            }
        }
    }

    private fun writeRtfDocument(dest: File, title: String, pages: List<String>) {
        val sb = StringBuilder()
        sb.append("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Calibri;}{\\f1 Arial;}}\n")
        sb.append("\\f0\\fs32\\b ").append(escapeRtf(title)).append("\\b0\\fs22\\par\\par\n")
        pages.forEachIndexed { idx, pageText ->
            sb.append("\\b Halaman ${idx + 1}\\b0\\par\n")
            val body = pageText.ifBlank { "(Halaman tanpa teks — gunakan OCR untuk halaman pindaian)" }
            sb.append(escapeRtf(body)).append("\\par\\par\n")
        }
        sb.append("}")
        dest.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun writeHtmlDocument(dest: File, title: String, pages: List<String>) {
        val sb = StringBuilder()
        sb.append(
            """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>${escapeXml(title)}</title>
<style>
body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; max-width: 820px; margin: 24px auto; padding: 0 20px; color: #1b1b1f; line-height: 1.6; }
h1 { font-size: 1.6rem; border-bottom: 2px solid #b3261e; padding-bottom: 8px; }
section { margin: 24px 0; padding: 16px; border: 1px solid #e0e0e0; border-radius: 10px; }
h2 { font-size: 1rem; color: #b3261e; margin-top: 0; }
p { margin: 6px 0; white-space: pre-wrap; }
</style>
</head>
<body>
<h1>${escapeXml(title)}</h1>
"""
        )
        pages.forEachIndexed { idx, pageText ->
            sb.append("<section><h2>Halaman ${idx + 1}</h2>")
            val lines = pageText.ifBlank { "(Halaman tanpa teks — gunakan OCR untuk halaman pindaian)" }.split("\n")
            lines.forEach { line ->
                sb.append("<p>").append(escapeXml(line)).append("</p>\n")
            }
            sb.append("</section>\n")
        }
        sb.append("</body></html>")
        dest.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun writeMarkdownDocument(dest: File, title: String, pages: List<String>) {
        val sb = StringBuilder()
        sb.append("# ").append(title).append("\n\n")
        pages.forEachIndexed { idx, pageText ->
            sb.append("## Halaman ").append(idx + 1).append("\n\n")
            sb.append(pageText.ifBlank { "_(Halaman tanpa teks — gunakan OCR untuk halaman pindaian)_" })
            sb.append("\n\n---\n\n")
        }
        dest.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun extractDocxParagraphs(docxFile: File): List<String> {
        val result = mutableListOf<String>()
        ZipInputStream(docxFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val parser = Xml.newPullParser()
                    parser.setInput(zis, "UTF-8")
                    val currentPara = StringBuilder()
                    var eventType = parser.eventType
                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                if (parser.name == "p") {
                                    currentPara.clear()
                                }
                            }
                            XmlPullParser.TEXT -> {
                                currentPara.append(parser.text)
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "p") {
                                    val line = currentPara.toString().trim()
                                    if (line.isNotEmpty()) result.add(line)
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                    break
                }
                entry = zis.nextEntry
            }
        }
        return if (result.isEmpty()) listOf("(Tidak ada teks ditemukan dalam berkas Word)") else result
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = candidate.nameWithoutExtension
        val ext = candidate.extension
        var counter = 1
        while (candidate.exists()) {
            val suffix = if (ext.isNotBlank()) "_$counter.$ext" else "_$counter"
            candidate = File(dir, "$base$suffix")
            counter++
        }
        return candidate
    }

    private fun sanitizeFileName(raw: String, ext: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "PDroidF_${System.currentTimeMillis()}" }
        return if (cleaned.endsWith(".$ext", ignoreCase = true)) cleaned else "$cleaned.$ext"
    }

    private fun sanitizePdfText(text: String): String {
        // PDType1Font.HELVETICA uses WinAnsiEncoding; replace unsupported chars safely
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '\n', '\r', '\t' -> sb.append(' ')
                '—', '–' -> sb.append('-')
                '‘', '’' -> sb.append('\'')
                '“', '”' -> sb.append('"')
                '•' -> sb.append('*')
                else -> if (ch.code in 32..255) sb.append(ch) else sb.append('?')
            }
        }
        return sb.toString()
    }

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val out = mutableListOf<String>()
        text.split("\n").forEach { rawPara ->
            if (rawPara.isBlank()) {
                out.add("")
            } else {
                val words = rawPara.trim().split(Regex("\\s+"))
                val line = StringBuilder()
                words.forEach { w ->
                    if (line.isEmpty()) {
                        line.append(w)
                    } else if (line.length + 1 + w.length <= maxCharsPerLine) {
                        line.append(' ').append(w)
                    } else {
                        out.add(line.toString())
                        line.clear()
                        line.append(w)
                    }
                }
                if (line.isNotEmpty()) out.add(line.toString())
            }
        }
        return out
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide
        return Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * ratio).toInt()),
            max(1, (bitmap.height * ratio).toInt()),
            true
        )
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(8).joinToString("") { "%02X".format(it) }
    }
}
