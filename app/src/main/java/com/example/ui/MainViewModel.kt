package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.Intent
import android.provider.DocumentsContract
import com.example.data.AiAnalysisResult
import com.example.data.AiRepository
import com.example.data.AppSettings
import com.example.data.PlaceholderAiRepository
import com.example.data.SettingsRepository
import com.example.engine.OcrEngine
import com.example.engine.PdfEngine
import com.example.model.DocFileType
import com.example.model.ExplorerEntry
import com.example.model.ExplorerFilter
import com.example.model.ExplorerRoot
import com.example.model.ImageExportFormat
import com.example.model.PdfDocumentItem
import com.example.model.SaveDestination
import com.example.model.SavedSignature
import com.example.model.SortOption
import com.example.model.StorageVolumeInfo
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class ExportResultState(
    val title: String,
    val files: List<File>,
    val mimeType: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val pdfEngine = PdfEngine(application.applicationContext)
    val ocrEngine = OcrEngine()
    private val settingsRepo = SettingsRepository(application.applicationContext)
    private val aiRepository: AiRepository = PlaceholderAiRepository()

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    private val _allDocuments = MutableStateFlow<List<PdfDocumentItem>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.DATE_DESC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _explorerRoot = MutableStateFlow(ExplorerRoot.INTERNAL)
    val explorerRoot: StateFlow<ExplorerRoot> = _explorerRoot.asStateFlow()

    private val _explorerFilter = MutableStateFlow(ExplorerFilter.ALL)
    val explorerFilter: StateFlow<ExplorerFilter> = _explorerFilter.asStateFlow()

    private val _explorerStack = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val explorerStack: StateFlow<List<Pair<String, String>>> = _explorerStack.asStateFlow()

    private val _storageVolumes = MutableStateFlow<List<StorageVolumeInfo>>(emptyList())
    val storageVolumes: StateFlow<List<StorageVolumeInfo>> = _storageVolumes.asStateFlow()

    private val _needsStoragePermission = MutableStateFlow(!pdfEngine.hasAllFilesAccess())
    val needsStoragePermission: StateFlow<Boolean> = _needsStoragePermission.asStateFlow()

    private val _rawExplorerEntries = MutableStateFlow<List<ExplorerEntry>>(emptyList())

    val explorerEntries: StateFlow<List<ExplorerEntry>> = combine(
        _rawExplorerEntries,
        _searchQuery,
        _sortOption,
        _explorerFilter
    ) { entries, query, sort, filter ->
        val byQuery = if (query.isBlank()) {
            entries
        } else {
            entries.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
        val byType = byQuery.filter { entry ->
            if (entry.isDirectory) return@filter true
            val type = entry.documentItem?.fileType
            when (filter) {
                ExplorerFilter.ALL -> true
                ExplorerFilter.PDF -> type == DocFileType.PDF
                ExplorerFilter.WORD -> type == DocFileType.DOCX
                ExplorerFilter.DOCS -> type == DocFileType.TXT || type == DocFileType.DOCX
            }
        }
        val dirs = byType.filter { it.isDirectory }.sortedBy { it.name.lowercase() }
        val files = byType.filter { !it.isDirectory }
        val sortedFiles = when (sort) {
            SortOption.DATE_DESC -> files.sortedByDescending { it.lastModified }
            SortOption.NAME_ASC -> files.sortedBy { it.name.lowercase() }
            SortOption.SIZE_DESC -> files.sortedByDescending { it.sizeBytes }
        }
        dirs + sortedFiles
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val documents: StateFlow<List<PdfDocumentItem>> = combine(
        _allDocuments,
        _searchQuery,
        _sortOption
    ) { docs, query, sort ->
        val filtered = if (query.isBlank()) {
            docs
        } else {
            docs.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
        when (sort) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.lastModified }
            SortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _savedSignatures = MutableStateFlow<List<SavedSignature>>(emptyList())
    val savedSignatures: StateFlow<List<SavedSignature>> = _savedSignatures.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _exportResult = MutableStateFlow<ExportResultState?>(null)
    val exportResult: StateFlow<ExportResultState?> = _exportResult.asStateFlow()

    private val _ocrTextResult = MutableStateFlow<String?>(null)
    val ocrTextResult: StateFlow<String?> = _ocrTextResult.asStateFlow()

    private val _aiResult = MutableStateFlow<AiAnalysisResult?>(null)
    val aiResult: StateFlow<AiAnalysisResult?> = _aiResult.asStateFlow()

    private var refreshExplorerJob: Job? = null
    private var lastExplorerRefreshMs: Long = 0L

    init {
        viewModelScope.launch {
            pdfEngine.ensureStarterDocumentIfEmpty()
            val volumes = withContext(Dispatchers.IO) { pdfEngine.detectStorageVolumes() }
            _storageVolumes.value = volumes
            _allDocuments.value = pdfEngine.listDocuments()
            refreshExplorer()
            refreshSignatures()
        }
    }

    fun refreshDocuments() {
        viewModelScope.launch {
            _allDocuments.value = pdfEngine.listDocuments()
            refreshExplorer()
        }
    }

    fun refreshExplorerIfStale() {
        val currentHasAccess = pdfEngine.hasAllFilesAccess()
        val prevNeedsPermission = _needsStoragePermission.value
        val permissionChanged = (prevNeedsPermission == currentHasAccess) &&
            (_explorerRoot.value == ExplorerRoot.INTERNAL || _explorerRoot.value == ExplorerRoot.EXTERNAL)
        val stale = (System.currentTimeMillis() - lastExplorerRefreshMs) > 8_000L
        if (permissionChanged || stale || _rawExplorerEntries.value.isEmpty()) {
            refreshExplorer()
        }
    }

    fun refreshExplorer() {
        refreshExplorerJob?.cancel()
        refreshExplorerJob = viewModelScope.launch {
            val volumes = withContext(Dispatchers.IO) { pdfEngine.detectStorageVolumes() }
            if (_storageVolumes.value != volumes) {
                _storageVolumes.value = volumes
            }
            val hasFullAccess = pdfEngine.hasAllFilesAccess()
            val currentSettings = settingsRepo.settingsFlow.first()
            val root = _explorerRoot.value
            val stack = _explorerStack.value
            val newEntries: List<ExplorerEntry> = when (root) {
                ExplorerRoot.WORKSPACE -> {
                    _needsStoragePermission.value = false
                    val dir = stack.lastOrNull()?.let { File(it.second) } ?: pdfEngine.documentsDir
                    pdfEngine.listExplorerEntries(dir)
                }
                ExplorerRoot.EXPORTS -> {
                    _needsStoragePermission.value = false
                    val dir = stack.lastOrNull()?.let { File(it.second) } ?: pdfEngine.exportsDir
                    pdfEngine.listExplorerEntries(dir)
                }
                ExplorerRoot.INTERNAL -> {
                    _needsStoragePermission.value = !hasFullAccess
                    val primaryDir = volumes.firstOrNull { it.isPrimary }?.directoryPath
                        ?.let { File(it) }
                    val targetDir = stack.lastOrNull()?.let { File(it.second) }
                    if (targetDir != null) {
                        pdfEngine.listDirectDirectoryEntries(targetDir)
                    } else {
                        pdfEngine.listInternalRootWithQuickDocs(primaryDir)
                    }
                }
                ExplorerRoot.EXTERNAL -> {
                    val extDir = volumes.firstOrNull { it.isRemovable }?.directoryPath
                    if (hasFullAccess && extDir != null) {
                        _needsStoragePermission.value = false
                        val targetDir = stack.lastOrNull()?.let { File(it.second) } ?: File(extDir)
                        pdfEngine.listDirectDirectoryEntries(targetDir)
                    } else {
                        val treeStr = currentSettings.externalTreeUri
                        if (treeStr != null) {
                            _needsStoragePermission.value = false
                            val parentDocId = stack.lastOrNull()?.second
                            runCatching {
                                pdfEngine.listSafTreeEntries(Uri.parse(treeStr), parentDocId)
                            }.getOrElse {
                                _needsStoragePermission.value = !hasFullAccess
                                emptyList()
                            }
                        } else {
                            _needsStoragePermission.value = !hasFullAccess
                            val targetDir = stack.lastOrNull()?.let { File(it.second) }
                                ?: extDir?.let { File(it) }
                            if (targetDir != null) {
                                pdfEngine.listDirectDirectoryEntries(targetDir)
                            } else {
                                emptyList()
                            }
                        }
                    }
                }
            }
            if (_rawExplorerEntries.value != newEntries) {
                _rawExplorerEntries.value = newEntries
            }
            lastExplorerRefreshMs = System.currentTimeMillis()
        }
    }

    fun setExplorerRoot(root: ExplorerRoot) {
        _explorerRoot.value = root
        _explorerStack.value = emptyList()
        refreshExplorer()
    }

    fun setExplorerFilter(filter: ExplorerFilter) {
        _explorerFilter.value = filter
    }

    fun enterFolder(entry: ExplorerEntry) {
        if (!entry.isDirectory) return
        _explorerStack.value = _explorerStack.value + (entry.name to entry.path)
        refreshExplorer()
    }

    fun navigateUpFolder() {
        val current = _explorerStack.value
        if (current.isNotEmpty()) {
            _explorerStack.value = current.dropLast(1)
            refreshExplorer()
        }
    }

    fun mountStorageTree(isExternal: Boolean, treeUri: Uri) {
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                getApplication<Application>().contentResolver.takePersistableUriPermission(treeUri, flags)
            }.onFailure {
                runCatching {
                    getApplication<Application>().contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            if (isExternal) {
                val treeId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                val label = treeId?.substringAfterLast(':')?.substringAfterLast('/')?.ifBlank { "Eksternal / SD" }
                    ?: "Eksternal / SD"
                settingsRepo.setExternalTree(treeUri.toString(), label)
                _explorerRoot.value = ExplorerRoot.EXTERNAL
            } else {
                settingsRepo.setInternalTreeUri(treeUri.toString())
                _explorerRoot.value = ExplorerRoot.INTERNAL
            }
            _explorerStack.value = emptyList()
            refreshExplorer()
        }
    }

    fun openPdfForEditor(item: PdfDocumentItem, onReady: (String) -> Unit) {
        if (item.uriString == null) {
            onReady(item.path)
        } else {
            viewModelScope.launch {
                _isBusy.value = true
                pdfEngine.copySafPdfToWorkspaceForEditing(item)
                    .onSuccess { localFile ->
                        refreshDocuments()
                        onReady(localFile.absolutePath)
                    }
                    .onFailure {
                        _snackbarMessage.value = it.message ?: "Gagal membuka berkas PDF."
                    }
                _isBusy.value = false
            }
        }
    }

    fun convertWordDocsAndOpenPdf(item: PdfDocumentItem, onReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.convertWordOrDocsToPdf(item)
                .onSuccess { pdfFile ->
                    refreshDocuments()
                    _snackbarMessage.value = "Dikonversi ke ${pdfFile.name}"
                    onReady(pdfFile.absolutePath)
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengonversi ke PDF."
                }
            _isBusy.value = false
        }
    }

    fun refreshSignatures() {
        viewModelScope.launch {
            _savedSignatures.value = pdfEngine.listSavedSignatures()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearExportResult() {
        _exportResult.value = null
    }

    fun clearOcrResult() {
        _ocrTextResult.value = null
        _aiResult.value = null
    }

    fun importUri(uri: Uri, onImported: ((PdfDocumentItem) -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.importUriToWorkspace(uri)
                .onSuccess { item ->
                    refreshDocuments()
                    _snackbarMessage.value = "Berhasil mengimpor ${item.name}"
                    onImported?.invoke(item)
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Gagal mengimpor berkas."
                }
            _isBusy.value = false
        }
    }

    fun createTextPdf(fileName: String, title: String, body: String, onCreated: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.createTextPdf(fileName, title, body)
                .onSuccess { file ->
                    refreshDocuments()
                    _snackbarMessage.value = "PDF ${file.name} berhasil dibuat"
                    onCreated?.invoke(file.absolutePath)
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal membuat PDF."
                }
            _isBusy.value = false
        }
    }

    fun createPdfFromScannedBitmaps(
        fileName: String,
        bitmaps: List<Bitmap>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.createPdfFromImages(fileName, bitmaps)
                .onSuccess { file ->
                    refreshDocuments()
                    _snackbarMessage.value = "Hasil pindai disimpan ke ${file.name}"
                    onCreated(file.absolutePath)
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal menyimpan pindaian."
                }
            _isBusy.value = false
        }
    }

    fun renameDocument(item: PdfDocumentItem, newName: String) {
        viewModelScope.launch {
            pdfEngine.renameExplorerItem(item, newName)
                .onSuccess { renamed ->
                    refreshDocuments()
                    _snackbarMessage.value = "Diubah menjadi $renamed"
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengubah nama."
                }
        }
    }

    fun deleteDocument(item: PdfDocumentItem) {
        viewModelScope.launch {
            if (pdfEngine.deleteExplorerItem(item)) {
                refreshDocuments()
                _snackbarMessage.value = "${item.name} dihapus"
            } else {
                _snackbarMessage.value = "Gagal menghapus ${item.name}"
            }
        }
    }

    fun protectPdf(item: PdfDocumentItem, currentPassword: String?, newPassword: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.protectPdfWithPassword(File(item.path), currentPassword, newPassword)
                .onSuccess {
                    refreshDocuments()
                    _snackbarMessage.value = "Kata sandi diterapkan pada ${item.name}"
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengatur kata sandi."
                }
            _isBusy.value = false
        }
    }

    fun removePdfPassword(item: PdfDocumentItem, currentPassword: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.removePdfPassword(File(item.path), currentPassword)
                .onSuccess {
                    refreshDocuments()
                    _snackbarMessage.value = "Kata sandi dihapus dari ${item.name}"
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Kata sandi salah atau gagal dihapus."
                }
            _isBusy.value = false
        }
    }

    fun convertToDocx(item: PdfDocumentItem, password: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.convertPdfToDocx(File(item.path), password)
                .onSuccess { out ->
                    _exportResult.value = ExportResultState(
                        title = "Konversi Word (.docx) Selesai",
                        files = listOf(out),
                        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    )
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengonversi ke Word."
                }
            _isBusy.value = false
        }
    }

    fun convertToTxt(item: PdfDocumentItem, password: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.convertPdfToTxt(File(item.path), password)
                .onSuccess { out ->
                    _exportResult.value = ExportResultState(
                        title = "Ekspor Dokumen Teks (.txt) Selesai",
                        files = listOf(out),
                        mimeType = "text/plain"
                    )
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengekspor teks."
                }
            _isBusy.value = false
        }
    }

    fun exportToImages(item: PdfDocumentItem, format: ImageExportFormat, password: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.exportImagesFromPdf(File(item.path), password, format)
                .onSuccess { files ->
                    _exportResult.value = ExportResultState(
                        title = "Ekspor ${files.size} Gambar (${format.name}) Selesai",
                        files = files,
                        mimeType = format.mimeType
                    )
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengekspor gambar."
                }
            _isBusy.value = false
        }
    }

    fun mergePdfDocuments(
        items: List<PdfDocumentItem>,
        outputName: String,
        destination: SaveDestination,
        onDone: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val tempCopies = mutableListOf<File>()
            try {
                val resolvedSources = mutableListOf<Pair<File, String?>>()
                var firstRealFile: File? = null
                for (item in items) {
                    val direct = File(item.path)
                    val srcFile = if (direct.exists() && direct.canRead()) {
                        direct
                    } else if (item.uriString != null) {
                        val tmp = withContext(Dispatchers.IO) {
                            val f = File(getApplication<Application>().cacheDir, "merge_src_${System.currentTimeMillis()}_${item.name}")
                            getApplication<Application>().contentResolver.openInputStream(Uri.parse(item.uriString))?.use { input ->
                                java.io.FileOutputStream(f).use { output -> input.copyTo(output) }
                            }
                            f
                        }
                        tempCopies.add(tmp)
                        tmp
                    } else {
                        direct
                    }
                    if (firstRealFile == null && !srcFile.absolutePath.startsWith(getApplication<Application>().cacheDir.absolutePath)) {
                        firstRealFile = srcFile
                    }
                    resolvedSources.add(srcFile to null)
                }
                pdfEngine.mergePdfFiles(
                    sources = resolvedSources,
                    outputName = outputName,
                    destination = destination,
                    originalSourceFile = firstRealFile
                ).onSuccess { out ->
                    refreshDocuments()
                    val folderLabel = pdfEngine.formatDisplayFolder(out)
                    _exportResult.value = ExportResultState(
                        title = "Penggabungan PDF Selesai",
                        files = listOf(out),
                        mimeType = "application/pdf"
                    )
                    _snackbarMessage.value = "Tersimpan: ${out.name} di $folderLabel"
                    onDone?.invoke(true)
                }.onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Gagal menggabungkan PDF."
                    onDone?.invoke(false)
                }
            } finally {
                tempCopies.forEach { runCatching { it.delete() } }
                _isBusy.value = false
            }
        }
    }

    fun exportToPdfCopy(item: PdfDocumentItem, outputName: String, password: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            pdfEngine.exportToPdfCopy(File(item.path), password, outputName)
                .onSuccess { out ->
                    _exportResult.value = ExportResultState(
                        title = "Ekspor PDF Selesai",
                        files = listOf(out),
                        mimeType = "application/pdf"
                    )
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal mengekspor PDF."
                }
            _isBusy.value = false
        }
    }

    fun runOcrOnBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _isBusy.value = true
            _aiResult.value = null
            ocrEngine.recognizeText(bitmap)
                .onSuccess { text ->
                    _ocrTextResult.value = text.ifBlank { "(Tidak ada teks yang terbaca pada gambar)" }
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal menjalankan OCR."
                }
            _isBusy.value = false
        }
    }

    fun runOcrOnPdfPage(item: PdfDocumentItem, pageIndex: Int = 0, password: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            _aiResult.value = null
            val bmpResult = pdfEngine.renderPageBitmap(File(item.path), pageIndex, password, 2.0f)
            bmpResult.onSuccess { bmp ->
                ocrEngine.recognizeText(bmp)
                    .onSuccess { text ->
                        _ocrTextResult.value = text.ifBlank { "(Tidak ada teks OCR terdeteksi pada halaman ${pageIndex + 1})" }
                    }
                    .onFailure {
                        _snackbarMessage.value = it.message ?: "OCR gagal."
                    }
                bmp.recycle()
            }.onFailure {
                _snackbarMessage.value = it.message ?: "Gagal merender halaman untuk OCR."
            }
            _isBusy.value = false
        }
    }

    fun runAiAnalysis(title: String, text: String, prompt: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _aiResult.value = aiRepository.analyzeDocumentWithHighThinking(title, text, prompt)
            _isBusy.value = false
        }
    }

    fun saveSignature(name: String, bitmap: Bitmap) {
        viewModelScope.launch {
            pdfEngine.saveSignatureBitmap(name, bitmap)
                .onSuccess {
                    refreshSignatures()
                    _snackbarMessage.value = "Tanda tangan disimpan"
                }
                .onFailure {
                    _snackbarMessage.value = "Gagal menyimpan tanda tangan."
                }
        }
    }

    fun deleteSignature(signature: SavedSignature) {
        viewModelScope.launch {
            pdfEngine.deleteSignature(signature.filePath)
            refreshSignatures()
            _snackbarMessage.value = "Tanda tangan dihapus"
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setDynamicColor(enabled) }
    }

    fun setDefaultZoom(zoom: Float) {
        viewModelScope.launch { settingsRepo.setDefaultZoom(zoom) }
    }

    fun setOpenInReadingMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setOpenInReadingMode(enabled) }
    }
}
