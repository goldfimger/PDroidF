package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.engine.PdfEngine
import com.example.engine.PdfPasswordRequiredException
import com.example.engine.PdfWrongPasswordException
import com.example.model.ImageExportFormat
import com.example.model.ImagePlacement
import com.example.model.PdfDocumentItem
import com.example.model.SaveFormatCategory
import com.example.model.SavedSignature
import com.example.model.SearchMatch
import com.example.model.SignaturePlacement
import com.example.model.StorageVolumeInfo
import com.example.model.TextAnnotationDraft
import com.example.model.ViewerMode
import com.example.ui.ExportResultState
import com.example.ui.components.ExportResultDialog
import com.example.ui.components.FileExplorerPickerDialog
import com.example.ui.components.PasswordPromptDialog
import com.example.ui.components.SaveAsDialog
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.ZoomControlBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private enum class EditorToolMode {
    VIEW,
    PLACE_TEXT,
    PLACE_SIGNATURE,
    PLACE_IMAGE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorScreen(
    filePath: String,
    initialTool: String,
    defaultZoom: Float,
    initialReadingMode: Boolean,
    pdfEngine: PdfEngine,
    savedSignatures: List<SavedSignature>,
    storageVolumes: List<StorageVolumeInfo>,
    externalTreeUri: String?,
    externalTreeName: String?,
    onRequestStoragePermission: () -> Unit,
    onBack: () -> Unit,
    onSaveNewSignature: (String, Bitmap) -> Unit,
    onRunOcrOnPage: (PdfDocumentItem, Int, String?) -> Unit,
    onExportPdfCopy: (PdfDocumentItem, String, String?) -> Unit,
    onConvertToDocx: (PdfDocumentItem, String?) -> Unit,
    onConvertToTxt: (PdfDocumentItem, String?) -> Unit,
    onExportImages: (PdfDocumentItem, ImageExportFormat, String?) -> Unit,
    onDocumentsChanged: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val originalFile = remember(filePath) { File(filePath) }
    var workingFilePath by remember(filePath) { mutableStateOf<String?>(null) }
    var hasUnsavedChanges by remember(filePath) { mutableStateOf(false) }
    val activeFile = remember(filePath, workingFilePath) { File(workingFilePath ?: filePath) }
    val activeFilePath = activeFile.absolutePath
    val docItem = remember(filePath, workingFilePath) {
        PdfDocumentItem(
            id = originalFile.absolutePath,
            name = originalFile.name,
            path = activeFile.absolutePath,
            sizeBytes = activeFile.length(),
            lastModified = activeFile.lastModified(),
            pageCount = 1,
            isEncrypted = false,
            fileType = com.example.model.DocFileType.PDF
        )
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current

    fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    suspend fun ensureWorkingFile(): File {
        val existing = workingFilePath?.let { File(it) }
        if (existing != null && existing.exists()) return existing
        val draft = withContext(Dispatchers.IO) {
            val tmp = File(context.cacheDir, "pdroidf_draft_${System.currentTimeMillis()}_${originalFile.name}")
            originalFile.copyTo(tmp, overwrite = true)
            tmp
        }
        workingFilePath = draft.absolutePath
        return draft
    }

    var currentPassword by remember { mutableStateOf<String?>(null) }
    var needsPasswordPrompt by remember { mutableStateOf(false) }
    var passwordPromptMessage by remember { mutableStateOf("Masukkan kata sandi untuk membuka dokumen PDF ini.") }

    var pageCount by remember { mutableIntStateOf(1) }
    var currentPage by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingPage by remember { mutableStateOf(true) }
    var renderVersion by remember { mutableIntStateOf(0) }

    var viewerMode by remember {
        mutableStateOf(
            when {
                initialTool == "edit" || initialTool == "sign" -> ViewerMode.EDIT
                initialTool == "preview" -> ViewerMode.PREVIEW
                initialReadingMode -> ViewerMode.READING
                else -> ViewerMode.PREVIEW
            }
        )
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var showFullscreenHud by remember { mutableStateOf(true) }

    var zoom by remember { mutableFloatStateOf(defaultZoom.coerceIn(0.5f, 4.0f)) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    var activeTool by remember {
        mutableStateOf(
            when (initialTool) {
                "sign" -> EditorToolMode.PLACE_SIGNATURE
                else -> EditorToolMode.VIEW
            }
        )
    }

    // Search state
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMatches by remember { mutableStateOf<List<SearchMatch>>(emptyList()) }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    // Text editing dialogs
    var pendingTextTap by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var showPageTextEditor by remember { mutableStateOf(false) }
    var extractedPageText by remember { mutableStateOf("") }

    // Interactive Image overlay state
    var pendingImageCachePath by remember { mutableStateOf<String?>(null) }
    var pendingImageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var pendingImageAspect by remember { mutableFloatStateOf(1f) }
    var imgCenterXNorm by remember { mutableFloatStateOf(0.5f) }
    var imgCenterYNorm by remember { mutableFloatStateOf(0.5f) }
    var imgWidthNorm by remember { mutableFloatStateOf(0.42f) }
    var isApplyingImage by remember { mutableStateOf(false) }

    fun clearPendingImage() {
        val oldPath = pendingImageCachePath
        pendingImageCachePath = null
        pendingImageBitmap = null
        isApplyingImage = false
        if (oldPath != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { File(oldPath).delete() }
            }
        }
        if (activeTool == EditorToolMode.PLACE_IMAGE) {
            activeTool = EditorToolMode.VIEW
        }
    }

    val pickImageToInsertLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                pdfEngine.copyImageUriToCache(uri)
                    .onSuccess { cached ->
                        val decoded = withContext(Dispatchers.IO) {
                            decodeScaledPreviewBitmap(cached.absolutePath, maxSide = 1280)
                        }
                        if (decoded == null) {
                            withContext(Dispatchers.IO) { runCatching { cached.delete() } }
                            showToast("Gagal membaca file gambar.")
                            return@onSuccess
                        }
                        val oldPath = pendingImageCachePath
                        if (oldPath != null && oldPath != cached.absolutePath) {
                            withContext(Dispatchers.IO) { runCatching { File(oldPath).delete() } }
                        }
                        val imgRatio = decoded.width.toFloat() / decoded.height.coerceAtLeast(1).toFloat()
                        val pageRatio = pageBitmap?.let {
                            if (it.height > 0) it.width.toFloat() / it.height.toFloat() else 0.707f
                        } ?: 0.707f
                        val initialW = 0.42f
                        val maxWForHeight = (0.55f * imgRatio / pageRatio).coerceIn(0.12f, 0.75f)
                        pendingImageCachePath = cached.absolutePath
                        pendingImageBitmap = decoded.asImageBitmap()
                        pendingImageAspect = imgRatio.coerceIn(0.1f, 10f)
                        imgWidthNorm = initialW.coerceAtMost(maxWForHeight).coerceIn(0.12f, 0.75f)
                        imgCenterXNorm = 0.5f
                        imgCenterYNorm = 0.5f
                        viewerMode = ViewerMode.EDIT
                        activeTool = EditorToolMode.PLACE_IMAGE
                    }
                    .onFailure {
                        showToast(it.message ?: "Gagal memuat gambar.")
                    }
            }
        }
    }

    // Save / Save As / Unsaved Exit state
    var showSaveMenuSheet by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showUnsavedExitDialog by remember { mutableStateOf(false) }
    var isSavingFile by remember { mutableStateOf(false) }
    var localExportResult by remember { mutableStateOf<ExportResultState?>(null) }

    // Merge PDF inside Edit Mode state
    var showMergePickerDialog by remember { mutableStateOf(false) }
    var pendingMergeDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var mergeAfterCurrentPage by remember { mutableStateOf(false) }
    var isMergingInEditor by remember { mutableStateOf(false) }

    val mergeSystemPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull() ?: "dokumen.pdf"
            pendingMergeDoc = PdfDocumentItem(
                id = uri.toString(),
                name = fileName,
                path = uri.toString(),
                sizeBytes = 0L,
                lastModified = System.currentTimeMillis(),
                pageCount = 0,
                isEncrypted = false,
                fileType = com.example.model.DocFileType.PDF
            )
            mergeAfterCurrentPage = false
        }
    }

    fun saveDraftToOriginal(exitAfterSave: Boolean = false) {
        val draftPath = workingFilePath
        if (draftPath == null || !hasUnsavedChanges) {
            showToast("Tidak ada perubahan baru untuk disimpan.")
            if (exitAfterSave) onBack()
            return
        }
        if (isSavingFile) return
        isSavingFile = true
        scope.launch {
            val draftFile = File(draftPath)
            pdfEngine.overwriteFileFromDraft(draftFile, originalFile)
                .onSuccess {
                    hasUnsavedChanges = false
                    renderVersion++
                    onDocumentsChanged()
                    val folderLabel = pdfEngine.formatDisplayFolder(originalFile)
                    Toast.makeText(context, "Tersimpan di $folderLabel (${originalFile.name})", Toast.LENGTH_LONG).show()
                    isSavingFile = false
                    if (exitAfterSave) onBack()
                }
                .onFailure {
                    isSavingFile = false
                    showToast(it.message ?: "Gagal menyimpan perubahan.")
                }
        }
    }

    DisposableEffect(filePath) {
        onDispose {
            val staleImg = pendingImageCachePath
            if (staleImg != null) {
                runCatching { File(staleImg).delete() }
            }
            val staleDraft = workingFilePath
            if (staleDraft != null) {
                runCatching { File(staleDraft).delete() }
            }
        }
    }

    // Signature dialogs
    var selectedSignatureForPlace by remember { mutableStateOf<SavedSignature?>(savedSignatures.firstOrNull()) }
    var showSignaturePickerSheet by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }

    // Export / Security bottom sheet & password dialogs
    var showToolsMenuSheet by remember { mutableStateOf(false) }
    var showSetPasswordDialog by remember { mutableStateOf(false) }
    var showRemovePasswordDialog by remember { mutableStateOf(false) }

    fun requestExit() {
        when {
            isFullscreen -> isFullscreen = false
            activeTool == EditorToolMode.PLACE_IMAGE && pendingImageBitmap != null -> clearPendingImage()
            hasUnsavedChanges -> showUnsavedExitDialog = true
            else -> onBack()
        }
    }

    BackHandler {
        requestExit()
    }

    // Immersive Fullscreen System Bars Controller
    DisposableEffect(isFullscreen) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val w = (context as? Activity)?.window
            if (w != null) {
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val scrollListState = rememberLazyListState()
    val pageCache = remember(activeFilePath, currentPassword, renderVersion) {
        LruCache<Int, ImageBitmap>(12)
    }
    var pageRatios by remember(activeFilePath, currentPassword, renderVersion) {
        mutableStateOf<List<Float>>(emptyList())
    }
    var scrollToPageTrigger by remember { mutableIntStateOf(0) }

    DisposableEffect(filePath) {
        onDispose {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                pdfEngine.closeRenderSession()
            }
        }
    }

    // Load page count & lightweight aspect ratios once per document / password / edit version
    LaunchedEffect(activeFilePath, currentPassword, renderVersion) {
        val metaResult = pdfEngine.getPageMetadataAndRatios(activeFile, currentPassword)
        metaResult.onSuccess { (count, ratios) ->
            pageCount = count
            pageRatios = ratios
            val safePage = currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
            if (safePage != currentPage) currentPage = safePage
            needsPasswordPrompt = false
        }.onFailure { err ->
            if (err is PdfPasswordRequiredException || err is PdfWrongPasswordException) {
                passwordPromptMessage = err.message ?: "Masukkan kata sandi."
                needsPasswordPrompt = true
            } else {
                showToast(err.message ?: "Gagal membuka dokumen PDF.")
            }
        }
        if (viewerMode != ViewerMode.EDIT) {
            isLoadingPage = false
        }
    }

    // Render single-page bitmap only when in Edit Mode
    LaunchedEffect(activeFilePath, currentPage, currentPassword, renderVersion, viewerMode) {
        if (viewerMode == ViewerMode.EDIT) {
            isLoadingPage = true
            val safePage = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            pdfEngine.renderPageBitmap(
                file = activeFile,
                pageIndex = safePage,
                password = currentPassword,
                renderScale = 1.9f,
                maxWidthPx = 1440,
                preferHardwareBitmap = true
            ).onSuccess { bmp ->
                pageBitmap = bmp
                pageCache.put(safePage, bmp.asImageBitmap())
                needsPasswordPrompt = false
            }.onFailure { err ->
                if (err is PdfPasswordRequiredException || err is PdfWrongPasswordException) {
                    passwordPromptMessage = err.message ?: "Masukkan kata sandi."
                    needsPasswordPrompt = true
                } else {
                    showToast(err.message ?: "Gagal merender halaman.")
                }
            }
            isLoadingPage = false
        }
    }

    // Keep currentPage synced with scroll position + silently prefetch neighbors ONLY when scroll settles
    LaunchedEffect(viewerMode, scrollListState, activeFilePath, currentPassword, renderVersion, pageCount) {
        if (viewerMode != ViewerMode.EDIT) {
            snapshotFlow { scrollListState.isScrollInProgress to scrollListState.firstVisibleItemIndex }
                .collectLatest { (isScrolling, visibleIdx) ->
                    if (visibleIdx in 0 until pageCount) {
                        currentPage = visibleIdx
                    }
                    if (!isScrolling && pageCount > 1) {
                        delay(80)
                        val neighbors = listOf(visibleIdx + 1, visibleIdx + 2, visibleIdx - 1)
                        for (idx in neighbors) {
                            if (idx in 0 until pageCount && pageCache.get(idx) == null) {
                                pdfEngine.renderPageBitmap(
                                    file = activeFile,
                                    pageIndex = idx,
                                    password = currentPassword,
                                    renderScale = 1.35f,
                                    maxWidthPx = 960,
                                    preferHardwareBitmap = true
                                ).onSuccess { bmp ->
                                    pageCache.put(idx, bmp.asImageBitmap())
                                }
                            }
                        }
                    }
                }
        }
    }

    // Scroll to target page when search jumps or returning from Edit mode
    LaunchedEffect(scrollToPageTrigger, viewerMode) {
        if (viewerMode != ViewerMode.EDIT && currentPage in 0 until pageCount) {
            scrollListState.scrollToItem(currentPage)
        }
    }

    LaunchedEffect(savedSignatures) {
        if (selectedSignatureForPlace == null && savedSignatures.isNotEmpty()) {
            selectedSignatureForPlace = savedSignatures.first()
        }
    }

    fun updateZoom(newZoom: Float) {
        val clamped = newZoom.coerceIn(0.5f, 4.0f)
        zoom = clamped
        if (clamped <= 1.02f) {
            panOffset = Offset.Zero
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!isFullscreen) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = originalFile.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("Hal ${currentPage + 1}/$pageCount")
                                        when (viewerMode) {
                                            ViewerMode.PREVIEW -> append(" • Mode Preview")
                                            ViewerMode.READING -> append(" • Mode Baca")
                                            ViewerMode.EDIT -> when (activeTool) {
                                                EditorToolMode.PLACE_TEXT -> append(" • Ketuk halaman untuk Edit Teks")
                                                EditorToolMode.PLACE_SIGNATURE -> append(" • Ketuk halaman untuk Tanda Tangan")
                                                EditorToolMode.PLACE_IMAGE -> append(" • Geser gambar / tarik sudut")
                                                EditorToolMode.VIEW -> append(" • Mode Edit")
                                            }
                                        }
                                        if (hasUnsavedChanges) {
                                            append(" • Belum disimpan")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasUnsavedChanges) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { requestExit() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                            }
                        },
                        actions = {
                            if (viewerMode == ViewerMode.EDIT || hasUnsavedChanges) {
                                Box(contentAlignment = Alignment.Center) {
                                    IconButton(
                                        onClick = { showSaveMenuSheet = true },
                                        modifier = Modifier.testTag("editor_save_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Save,
                                            contentDescription = "Simpan & Save As",
                                            tint = if (hasUnsavedChanges) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    if (hasUnsavedChanges) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 10.dp, end = 10.dp)
                                                .size(9.dp)
                                                .background(MaterialTheme.colorScheme.error, CircleShape)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { showSearchBar = !showSearchBar },
                                modifier = Modifier.testTag("viewer_search_button")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Cari kata atau kalimat")
                            }

                            androidx.compose.material3.FilledTonalButton(
                                onClick = {
                                    if (viewerMode == ViewerMode.READING) {
                                        viewerMode = ViewerMode.PREVIEW
                                    } else {
                                        clearPendingImage()
                                        viewerMode = ViewerMode.READING
                                        activeTool = EditorToolMode.VIEW
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("reading_mode_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (viewerMode == ViewerMode.READING) "Preview" else "Mode Baca",
                                    maxLines = 1
                                )
                            }

                            if (viewerMode == ViewerMode.PREVIEW) {
                                IconButton(
                                    onClick = { viewerMode = ViewerMode.EDIT },
                                    modifier = Modifier.testTag("enter_edit_mode_button")
                                ) {
                                    Icon(Icons.Rounded.EditNote, contentDescription = "Masuk Mode Edit")
                                }
                            }

                            IconButton(
                                onClick = {
                                    isFullscreen = true
                                    showFullscreenHud = true
                                },
                                modifier = Modifier.testTag("fullscreen_toggle")
                            ) {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = "Mode Fullscreen")
                            }

                            if (viewerMode == ViewerMode.EDIT) {
                                IconButton(
                                    onClick = { showToolsMenuSheet = true },
                                    modifier = Modifier.testTag("viewer_more_tools")
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi ekspor dan keamanan")
                                }
                            }
                        }
                    )

                    // Search Bar Overlay
                    AnimatedVisibility(visible = showSearchBar) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Cari kata atau kalimat...") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pdf_search_input")
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                pdfEngine.searchInDocument(activeFile, currentPassword, searchQuery)
                                                    .onSuccess { matches ->
                                                        searchMatches = matches
                                                        activeMatchIdx = 0
                                                         if (matches.isNotEmpty()) {
                                                             currentPage = matches.first().pageIndex
                                                             scrollToPageTrigger++
                                                         } else {
                                                             showToast("Kata/kalimat tidak ditemukan.")
                                                         }
                                                     }
                                             }
                                         },
                                         modifier = Modifier.testTag("pdf_search_go")
                                     ) {
                                         Text("Cari")
                                     }
                                     IconButton(onClick = {
                                         showSearchBar = false
                                         searchMatches = emptyList()
                                     }) {
                                         Icon(Icons.Rounded.Close, contentDescription = "Tutup pencarian")
                                     }
                                 }
                                 if (searchMatches.isNotEmpty()) {
                                     val match = searchMatches[activeMatchIdx.coerceIn(0, searchMatches.lastIndex)]
                                     Row(
                                         modifier = Modifier.fillMaxWidth(),
                                         verticalAlignment = Alignment.CenterVertically,
                                         horizontalArrangement = Arrangement.SpaceBetween
                                     ) {
                                         Text(
                                             text = "Hasil ${activeMatchIdx + 1}/${searchMatches.size} (Hal ${match.pageIndex + 1}): ${match.snippet}",
                                             style = MaterialTheme.typography.bodySmall,
                                             color = MaterialTheme.colorScheme.primary,
                                             maxLines = 2,
                                             overflow = TextOverflow.Ellipsis,
                                             modifier = Modifier.weight(1f)
                                         )
                                         Row {
                                             IconButton(onClick = {
                                                 activeMatchIdx = if (activeMatchIdx > 0) activeMatchIdx - 1 else searchMatches.lastIndex
                                                 currentPage = searchMatches[activeMatchIdx].pageIndex
                                                 scrollToPageTrigger++
                                             }) {
                                                 Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Hasil sebelumnya")
                                             }
                                             IconButton(onClick = {
                                                 activeMatchIdx = (activeMatchIdx + 1) % searchMatches.size
                                                 currentPage = searchMatches[activeMatchIdx].pageIndex
                                                 scrollToPageTrigger++
                                             }) {
                                                 Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Hasil berikutnya")
                                             }
                                         }
                                     }
                                 }
                            }
                        }
                    }

                    // Unified Editing Bar (All editor tools in one cohesive toolbar)
                    AnimatedVisibility(visible = viewerMode == ViewerMode.EDIT) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = activeTool == EditorToolMode.PLACE_TEXT,
                                    onClick = {
                                        activeTool = if (activeTool == EditorToolMode.PLACE_TEXT) {
                                            EditorToolMode.VIEW
                                        } else {
                                            EditorToolMode.PLACE_TEXT
                                        }
                                    },
                                    label = { Text("Edit Teks") },
                                    leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_edit_text")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        scope.launch {
                                            pdfEngine.extractAllPagesText(activeFile, currentPassword)
                                                .onSuccess { pages ->
                                                    extractedPageText = pages.getOrElse(currentPage) { "" }
                                                    showPageTextEditor = true
                                                }
                                                .onFailure {
                                                    showToast(it.message ?: "Gagal membaca teks halaman.")
                                                }
                                        }
                                    },
                                    label = { Text("Sunting Halaman") },
                                    modifier = Modifier.testTag("chip_edit_page_text")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = activeTool == EditorToolMode.PLACE_IMAGE,
                                    onClick = {
                                        if (activeTool == EditorToolMode.PLACE_IMAGE && pendingImageBitmap != null) {
                                            clearPendingImage()
                                        } else {
                                            pickImageToInsertLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    },
                                    label = { Text("Tambah Gambar") },
                                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_add_image")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = activeTool == EditorToolMode.PLACE_SIGNATURE,
                                    onClick = {
                                        if (savedSignatures.isEmpty()) {
                                            showSignaturePad = true
                                        } else {
                                            showSignaturePickerSheet = true
                                        }
                                    },
                                    label = { Text("Tanda Tangan") },
                                    leadingIcon = { Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_sign_pdf")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { onRunOcrOnPage(docItem, currentPage, currentPassword) },
                                    label = { Text("OCR Halaman") },
                                    leadingIcon = { Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_ocr_page")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { showMergePickerDialog = true },
                                    label = { Text("Gabung PDF") },
                                    leadingIcon = { Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_merge_pdf")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { showSaveAsDialog = true },
                                    label = { Text("Save As") },
                                    leadingIcon = { Icon(Icons.Rounded.SaveAs, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_save_as")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { showToolsMenuSheet = true },
                                    label = { Text("Ekspor & Kunci") },
                                    leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("chip_editor_more")
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (!isFullscreen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Interactive Zoom Bar: available in Preview, Mode Baca, and Mode Edit!
                    ZoomControlBar(
                        zoom = zoom,
                        onZoomChange = ::updateZoom,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Page prev/next bar is only needed in Edit Mode; Preview & Reading Mode use continuous scroll
                    if (viewerMode == ViewerMode.EDIT) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { if (currentPage > 0) currentPage-- },
                                    enabled = currentPage > 0
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Halaman sebelumnya")
                                }
                                Text(
                                    text = "Halaman ${currentPage + 1} dari $pageCount",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                IconButton(
                                    onClick = { if (currentPage < pageCount - 1) currentPage++ },
                                    enabled = currentPage < pageCount - 1
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Halaman berikutnya")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (viewerMode != ViewerMode.EDIT) {
            PdfContinuousScrollViewer(
                file = activeFile,
                filePath = activeFilePath,
                currentPassword = currentPassword,
                renderVersion = renderVersion,
                pageCount = pageCount,
                pageRatios = pageRatios,
                pageCache = pageCache,
                pdfEngine = pdfEngine,
                scrollListState = scrollListState,
                zoom = zoom,
                isFullscreen = isFullscreen,
                showFullscreenHud = showFullscreenHud,
                onUpdateZoom = ::updateZoom,
                onToggleFullscreenHud = { showFullscreenHud = !showFullscreenHud },
                onExitFullscreen = { isFullscreen = false },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
        var pageBoxSize by remember { mutableStateOf(IntSize.Zero) }
        val currentZoomState by rememberUpdatedState(zoom)
        val currentPanState by rememberUpdatedState(panOffset)
        val currentViewportState by rememberUpdatedState(viewportSize)
        val currentActiveToolState by rememberUpdatedState(activeTool)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val gestureZoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (gestureZoom != 1f || pan != Offset.Zero) {
                                    val nextZoom = (currentZoomState * gestureZoom).coerceIn(0.5f, 4.0f)
                                    zoom = nextZoom
                                    if (nextZoom > 1.02f) {
                                        val vp = currentViewportState
                                        val maxPanX = (vp.width * (nextZoom - 1f)) / 2f
                                        val maxPanY = (vp.height * (nextZoom - 1f)) / 2f
                                        panOffset = Offset(
                                            x = (currentPanState.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                            y = (currentPanState.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                    } else {
                                        panOffset = Offset.Zero
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (pressedCount == 1 && currentZoomState > 1.02f && currentActiveToolState == EditorToolMode.VIEW) {
                                val change = event.changes.firstOrNull { it.pressed }
                                if (change != null && !change.isConsumed) {
                                    val pan = change.positionChange()
                                    if (pan != Offset.Zero) {
                                        val z = currentZoomState
                                        val vp = currentViewportState
                                        val maxPanX = (vp.width * (z - 1f)) / 2f
                                        val maxPanY = (vp.height * (z - 1f)) / 2f
                                        panOffset = Offset(
                                            x = (currentPanState.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                            y = (currentPanState.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                        change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            if (isLoadingPage && pageBitmap == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (pageBitmap != null) {
                val bmp = pageBitmap!!
                val pageAspect = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 0.707f
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isFullscreen) 4.dp else 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val containerAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
                    val (pageWidthDp, pageHeightDp) = if (containerAspect > pageAspect) {
                        (maxHeight * pageAspect) to maxHeight
                    } else {
                        maxWidth to (maxWidth / pageAspect)
                    }

                    Box(
                        modifier = Modifier
                            .size(pageWidthDp, pageHeightDp)
                            .onSizeChanged { pageBoxSize = it }
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                            .pointerInput(activeTool, isFullscreen, pageBoxSize, currentPage, selectedSignatureForPlace) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (currentActiveToolState == EditorToolMode.VIEW) {
                                            updateZoom(if (currentZoomState > 1.3f) 1.0f else 2.0f)
                                        }
                                    },
                                    onTap = { tapOffset ->
                                        val pw = pageBoxSize.width.toFloat()
                                        val ph = pageBoxSize.height.toFloat()
                                        when (activeTool) {
                                            EditorToolMode.PLACE_TEXT -> {
                                                if (pw > 0f && ph > 0f) {
                                                    val xNorm = (tapOffset.x / pw).coerceIn(0.05f, 0.90f)
                                                    val yNorm = (tapOffset.y / ph).coerceIn(0.05f, 0.92f)
                                                    pendingTextTap = xNorm to yNorm
                                                }
                                            }
                                            EditorToolMode.PLACE_SIGNATURE -> {
                                                val sig = selectedSignatureForPlace
                                                if (sig == null) {
                                                    showSignaturePad = true
                                                } else if (pw > 0f && ph > 0f) {
                                                    val xNorm = (tapOffset.x / pw).coerceIn(0.05f, 0.80f)
                                                    val yNorm = (tapOffset.y / ph).coerceIn(0.10f, 0.88f)
                                                    scope.launch {
                                                        val targetDraft = ensureWorkingFile()
                                                        pdfEngine.applySignatureToPdf(
                                                            file = targetDraft,
                                                            password = currentPassword,
                                                            placement = SignaturePlacement(
                                                                pageIndex = currentPage,
                                                                xNorm = xNorm,
                                                                yNorm = yNorm,
                                                                signatureFilePath = sig.filePath,
                                                                signerName = "Goldfimger",
                                                                includeTimestampSeal = true
                                                            )
                                                        ).onSuccess {
                                                            hasUnsavedChanges = true
                                                            activeTool = EditorToolMode.VIEW
                                                            renderVersion++
                                                            showToast("Tanda tangan diterapkan. Klik tombol Disket untuk menyimpan.")
                                                        }.onFailure {
                                                            showToast(it.message ?: "Gagal membubuhkan tanda tangan.")
                                                        }
                                                    }
                                                }
                                            }
                                            EditorToolMode.PLACE_IMAGE -> {
                                                // Image is positioned interactively via drag/corner handles
                                            }
                                            EditorToolMode.VIEW -> {
                                                if (isFullscreen) {
                                                    showFullscreenHud = !showFullscreenHud
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        Card(
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Halaman PDF ${currentPage + 1}",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        val overlayBmp = pendingImageBitmap
                        if (activeTool == EditorToolMode.PLACE_IMAGE && overlayBmp != null) {
                            InteractiveImageOverlay(
                                bitmap = overlayBmp,
                                imageAspect = pendingImageAspect,
                                centerXNorm = imgCenterXNorm,
                                centerYNorm = imgCenterYNorm,
                                widthNorm = imgWidthNorm,
                                zoom = zoom,
                                onTransformChange = { newCx, newCy, newW ->
                                    imgCenterXNorm = newCx
                                    imgCenterYNorm = newCy
                                    imgWidthNorm = newW
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Floating control bar for interactive image placement (Terapkan / Batal)
            if (viewerMode == ViewerMode.EDIT && activeTool == EditorToolMode.PLACE_IMAGE && pendingImageBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = "Lebar ${(imgWidthNorm * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        TextButton(
                            onClick = { clearPendingImage() },
                            enabled = !isApplyingImage,
                            modifier = Modifier.testTag("cancel_image_overlay")
                        ) {
                            Text("Batal")
                        }
                        Button(
                            onClick = {
                                val imgPath = pendingImageCachePath ?: return@Button
                                if (isApplyingImage) return@Button
                                isApplyingImage = true
                                scope.launch {
                                    val targetDraft = ensureWorkingFile()
                                    pdfEngine.applyImageToPdf(
                                        file = targetDraft,
                                        password = currentPassword,
                                        placement = ImagePlacement(
                                            pageIndex = currentPage,
                                            xNorm = imgCenterXNorm,
                                            yNorm = imgCenterYNorm,
                                            widthNorm = imgWidthNorm,
                                            imageFilePath = imgPath
                                        )
                                    ).onSuccess {
                                        clearPendingImage()
                                        hasUnsavedChanges = true
                                        renderVersion++
                                        showToast("Gambar berhasil diterapkan! Klik tombol Disket untuk menyimpan.")
                                    }.onFailure {
                                        isApplyingImage = false
                                        showToast(it.message ?: "Gagal menerapkan gambar.")
                                    }
                                }
                            },
                            enabled = !isApplyingImage,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("apply_image_overlay")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isApplyingImage) "Menyimpan..." else "Terapkan")
                        }
                    }
                }
            } else if (!isFullscreen && viewerMode == ViewerMode.EDIT && activeTool != EditorToolMode.VIEW) {
                val hint = when (activeTool) {
                    EditorToolMode.PLACE_TEXT -> "Ketuk area halaman PDF untuk menambah/menimpa teks"
                    EditorToolMode.PLACE_SIGNATURE -> "Ketuk area halaman PDF untuk menempelkan tanda tangan"
                    EditorToolMode.PLACE_IMAGE -> "Geser gambar atau tarik sudut untuk mengubah ukuran"
                    EditorToolMode.VIEW -> ""
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { activeTool = EditorToolMode.VIEW }) {
                            Text("Batal")
                        }
                    }
                }
            }

            // Fullscreen floating HUD (includes Exit Fullscreen + Zoom Bar!)
            if (isFullscreen && showFullscreenHud) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Hal ${currentPage + 1}/$pageCount",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        IconButton(
                            onClick = { isFullscreen = false },
                            modifier = Modifier.testTag("exit_fullscreen_button")
                        ) {
                            Icon(Icons.Rounded.FullscreenExit, contentDescription = "Keluar Fullscreen")
                        }
                    }
                }

                ZoomControlBar(
                    zoom = zoom,
                    onZoomChange = ::updateZoom,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .fillMaxWidth()
                )
            }
        }
        }
    }

    // Tap-to-place or replace text dialog
    pendingTextTap?.let { (xNorm, yNorm) ->
        TextEditInputDialog(
            initialText = "",
            onDismiss = { pendingTextTap = null },
            onConfirm = { text, fontSize, colorArgb, coverBg ->
                pendingTextTap = null
                scope.launch {
                    val targetDraft = ensureWorkingFile()
                    pdfEngine.applyTextEditsToPdf(
                        file = targetDraft,
                        password = currentPassword,
                        edits = listOf(
                            TextAnnotationDraft(
                                id = UUID.randomUUID().toString(),
                                pageIndex = currentPage,
                                xNorm = xNorm,
                                yNorm = yNorm,
                                text = text,
                                fontSizePt = fontSize,
                                colorArgb = colorArgb,
                                coverBackground = coverBg
                            )
                        )
                    ).onSuccess {
                        hasUnsavedChanges = true
                        activeTool = EditorToolMode.VIEW
                        renderVersion++
                        showToast("Teks berhasil diterapkan. Klik tombol Disket untuk menyimpan.")
                    }.onFailure {
                        showToast(it.message ?: "Gagal menerapkan teks.")
                    }
                }
            }
        )
    }

    // Full-page extracted text editor (replaces/appends text cleanly)
    if (showPageTextEditor) {
        var editedText by remember(extractedPageText) { mutableStateOf(extractedPageText) }
        AlertDialog(
            onDismissRequest = { showPageTextEditor = false },
            title = { Text("Sunting Teks Halaman ${currentPage + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Ubah teks di bawah lalu simpan untuk menempelkan teks yang diperbarui ke halaman PDF.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editedText,
                        onValueChange = { editedText = it },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPageTextEditor = false
                        scope.launch {
                            val targetDraft = ensureWorkingFile()
                            pdfEngine.applyTextEditsToPdf(
                                file = targetDraft,
                                password = currentPassword,
                                edits = listOf(
                                    TextAnnotationDraft(
                                        id = UUID.randomUUID().toString(),
                                        pageIndex = currentPage,
                                        xNorm = 0.08f,
                                        yNorm = 0.14f,
                                        text = editedText,
                                        fontSizePt = 11f,
                                        colorArgb = 0xFF1A1A1A.toInt(),
                                        coverBackground = true
                                    )
                                )
                            ).onSuccess {
                                hasUnsavedChanges = true
                                renderVersion++
                                showToast("Teks halaman diperbarui. Klik tombol Disket untuk menyimpan.")
                            }.onFailure {
                                showToast(it.message ?: "Gagal memperbarui teks.")
                            }
                        }
                    },
                    enabled = editedText.isNotBlank()
                ) {
                    Text("Terapkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPageTextEditor = false }) { Text("Batal") }
            }
        )
    }

    // Signature picker bottom sheet
    if (showSignaturePickerSheet) {
        ModalBottomSheet(onDismissRequest = { showSignaturePickerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pilih Tanda Tangan Digital", style = MaterialTheme.typography.titleLarge)
                savedSignatures.forEach { sig ->
                    val thumb = remember(sig.filePath) { BitmapFactory.decodeFile(sig.filePath) }
                    Surface(
                        onClick = {
                            selectedSignatureForPlace = sig
                            showSignaturePickerSheet = false
                            activeTool = EditorToolMode.PLACE_SIGNATURE
                            showToast("Ketuk area halaman PDF untuk menempelkan tanda tangan.")
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = sig.name,
                                    modifier = Modifier
                                        .size(72.dp, 40.dp)
                                        .background(Color.White, RoundedCornerShape(8.dp))
                                )
                            }
                            Text(sig.name, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        showSignaturePickerSheet = false
                        showSignaturePad = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Draw, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Gambar Tanda Tangan Baru")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSignaturePad) {
        SignaturePadDialog(
            onDismiss = { showSignaturePad = false },
            onConfirmSignature = { name, bmp ->
                showSignaturePad = false
                onSaveNewSignature(name, bmp)
                activeTool = EditorToolMode.PLACE_SIGNATURE
                showToast("Tanda tangan disimpan! Ketuk halaman PDF untuk menempelkannya.")
            }
        )
    }

    // Export / Convert / Password Tools Sheet inside Viewer
    if (showToolsMenuSheet) {
        ModalBottomSheet(onDismissRequest = { showToolsMenuSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    "Ekspor, Konversi & Keamanan",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Ekspor ke PDF") },
                    leadingContent = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        showSaveAsDialog = true
                    }
                )
                ListItem(
                    headlineContent = { Text("Konversi ke Word (.docx / .doc)") },
                    leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        showSaveAsDialog = true
                    }
                )
                ListItem(
                    headlineContent = { Text("Ekspor ke Docs (.txt / .html / .rtf / .md)") },
                    leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        showSaveAsDialog = true
                    }
                )
                ListItem(
                    headlineContent = { Text("Ekspor ke Gambar PNG") },
                    leadingContent = { Icon(Icons.Rounded.Image, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        onExportImages(docItem, ImageExportFormat.PNG, currentPassword)
                    }
                )
                ListItem(
                    headlineContent = { Text("Ekspor ke Gambar JPG") },
                    leadingContent = { Icon(Icons.Rounded.Image, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        onExportImages(docItem, ImageExportFormat.JPG, currentPassword)
                    }
                )
                ListItem(
                    headlineContent = { Text("Kunci dengan Kata Sandi") },
                    leadingContent = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        showSetPasswordDialog = true
                    }
                )
                if (!currentPassword.isNullOrEmpty()) {
                    ListItem(
                        headlineContent = { Text("Hapus Kata Sandi PDF") },
                        leadingContent = { Icon(Icons.Rounded.LockOpen, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showToolsMenuSheet = false
                            showRemovePasswordDialog = true
                        }
                    )
                }
            }
        }
    }

    // Save / Save As Bottom Sheet triggered by Floppy Disk button
    if (showSaveMenuSheet) {
        ModalBottomSheet(onDismissRequest = { showSaveMenuSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Simpan Dokumen",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Simpan") },
                    supportingContent = {
                        val folderLabel = remember(originalFile.absolutePath) {
                            pdfEngine.formatDisplayFolder(originalFile)
                        }
                        Text(
                            if (hasUnsavedChanges) {
                                "Simpan ke $folderLabel (${originalFile.name})"
                            } else {
                                "Belum ada perubahan baru ($folderLabel)"
                            }
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.Save,
                            contentDescription = null,
                            tint = if (hasUnsavedChanges) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier
                        .testTag("sheet_save_overwrite")
                        .clickable(enabled = hasUnsavedChanges && !isSavingFile) {
                            showSaveMenuSheet = false
                            saveDraftToOriginal(exitAfterSave = false)
                        }
                )
                ListItem(
                    headlineContent = { Text("Simpan Sebagai (Save As)...") },
                    supportingContent = {
                        Text("Pilih format & versi: PDF (1.4–1.7), Word (.docx/.doc), atau Docs")
                    },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.SaveAs,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .testTag("sheet_save_as")
                        .clickable(enabled = !isSavingFile) {
                            showSaveMenuSheet = false
                            showSaveAsDialog = true
                        }
                )
            }
        }
    }

    if (showSaveAsDialog) {
        SaveAsDialog(
            defaultBaseName = originalFile.nameWithoutExtension,
            folderPreview = { dest ->
                pdfEngine.formatDisplayFolder(pdfEngine.resolveSaveDirectory(originalFile, dest))
            },
            isSaving = isSavingFile,
            onDismiss = { showSaveAsDialog = false },
            onConfirm = { req ->
                isSavingFile = true
                scope.launch {
                    val result = when (req.category) {
                        SaveFormatCategory.PDF -> pdfEngine.savePdfWithVersion(
                            sourceFile = activeFile,
                            password = currentPassword,
                            outputName = req.fileName,
                            version = req.pdfVersion,
                            destination = req.destination,
                            originalSourceFile = originalFile
                        )
                        SaveFormatCategory.WORD -> pdfEngine.convertPdfToWordVersion(
                            sourceFile = activeFile,
                            password = currentPassword,
                            outputName = req.fileName,
                            version = req.wordVersion,
                            destination = req.destination,
                            originalSourceFile = originalFile
                        )
                        SaveFormatCategory.DOCS -> pdfEngine.convertPdfToDocsVersion(
                            sourceFile = activeFile,
                            password = currentPassword,
                            outputName = req.fileName,
                            version = req.docsVersion,
                            destination = req.destination,
                            originalSourceFile = originalFile
                        )
                    }
                    isSavingFile = false
                    result.onSuccess { outFile ->
                        showSaveAsDialog = false
                        onDocumentsChanged()
                        val folderLabel = pdfEngine.formatDisplayFolder(outFile)
                        Toast.makeText(
                            context,
                            "Tersimpan: ${outFile.name} di $folderLabel",
                            Toast.LENGTH_LONG
                        ).show()
                        localExportResult = ExportResultState(
                            title = "Tersimpan (${req.activeVersionLabel})",
                            files = listOf(outFile),
                            mimeType = req.activeMimeType
                        )
                    }.onFailure {
                        showToast(it.message ?: "Gagal menyimpan berkas.")
                    }
                }
            }
        )
    }

    localExportResult?.let { state ->
        ExportResultDialog(
            state = state,
            onDismiss = { localExportResult = null }
        )
    }

    if (showMergePickerDialog) {
        FileExplorerPickerDialog(
            title = "Pilih PDF untuk Digabungkan",
            subtitle = "Halaman dari PDF terpilih akan digabungkan ke ${originalFile.name}",
            allowWordDocs = false,
            pdfEngine = pdfEngine,
            storageVolumes = storageVolumes,
            externalTreeUri = externalTreeUri,
            externalTreeName = externalTreeName,
            onRequestStoragePermission = onRequestStoragePermission,
            onOpenSystemPicker = {
                showMergePickerDialog = false
                runCatching {
                    mergeSystemPickerLauncher.launch(arrayOf("application/pdf"))
                }
            },
            onSelectDocument = { doc ->
                showMergePickerDialog = false
                mergeAfterCurrentPage = false
                pendingMergeDoc = doc
            },
            onDismiss = { showMergePickerDialog = false }
        )
    }

    pendingMergeDoc?.let { mergeDoc ->
        AlertDialog(
            onDismissRequest = { if (!isMergingInEditor) pendingMergeDoc = null },
            title = { Text("Gabungkan PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Sisipkan halaman dari \"${mergeDoc.name}\" ke dalam \"${originalFile.name}\".",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Posisi penyisipan:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !mergeAfterCurrentPage,
                            onClick = { mergeAfterCurrentPage = false },
                            label = { Text("Di Akhir Dokumen") }
                        )
                        FilterChip(
                            selected = mergeAfterCurrentPage,
                            onClick = { mergeAfterCurrentPage = true },
                            label = { Text("Setelah Hal ${currentPage + 1}") }
                        )
                    }
                    if (isMergingInEditor) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Menggabungkan halaman...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMergingInEditor,
                    onClick = {
                        isMergingInEditor = true
                        val targetDoc = mergeDoc
                        val afterPage = if (mergeAfterCurrentPage) currentPage else null
                        scope.launch {
                            var tempCopy: File? = null
                            try {
                                val insertFile = if (targetDoc.path.startsWith("content://")) {
                                    val tmp = withContext(Dispatchers.IO) {
                                        val f = File(context.cacheDir, "pdroidf_merge_in_${System.currentTimeMillis()}.pdf")
                                        context.contentResolver.openInputStream(Uri.parse(targetDoc.path))?.use { input ->
                                            f.outputStream().use { output -> input.copyTo(output) }
                                        } ?: error("Tidak dapat membaca berkas PDF yang dipilih.")
                                        f
                                    }
                                    tempCopy = tmp
                                    tmp
                                } else {
                                    File(targetDoc.path)
                                }
                                val targetDraft = ensureWorkingFile()
                                pdfEngine.insertPdfIntoDocument(
                                    targetFile = targetDraft,
                                    targetPassword = currentPassword,
                                    insertFile = insertFile,
                                    insertPassword = null,
                                    insertAfterPageIndex = afterPage
                                ).onSuccess {
                                    hasUnsavedChanges = true
                                    renderVersion++
                                    pendingMergeDoc = null
                                    showToast("PDF berhasil digabungkan! Klik tombol Disket untuk menyimpan.")
                                }.onFailure {
                                    showToast(it.message ?: "Gagal menggabungkan PDF.")
                                }
                            } catch (e: Exception) {
                                showToast(e.message ?: "Gagal membaca PDF yang dipilih.")
                            } finally {
                                tempCopy?.let { f ->
                                    withContext(Dispatchers.IO) { runCatching { f.delete() } }
                                }
                                isMergingInEditor = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("editor_merge_confirm")
                ) {
                    Text("Gabungkan")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isMergingInEditor,
                    onClick = { pendingMergeDoc = null }
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (showUnsavedExitDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedExitDialog = false },
            title = { Text("Perubahan Belum Disimpan") },
            text = {
                Text("Anda memiliki perubahan pada ${originalFile.name} yang belum disimpan. Simpan sebelum keluar?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedExitDialog = false
                        saveDraftToOriginal(exitAfterSave = true)
                    },
                    modifier = Modifier.testTag("unsaved_save_and_exit")
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showUnsavedExitDialog = false
                            hasUnsavedChanges = false
                            onBack()
                        },
                        modifier = Modifier.testTag("unsaved_discard_exit")
                    ) {
                        Text("Buang")
                    }
                    TextButton(onClick = { showUnsavedExitDialog = false }) {
                        Text("Batal")
                    }
                }
            }
        )
    }

    if (needsPasswordPrompt) {
        PasswordPromptDialog(
            title = "PDF Terkunci",
            subtitle = passwordPromptMessage,
            confirmLabel = "Buka",
            onDismiss = {
                needsPasswordPrompt = false
                onBack()
            },
            onConfirm = { pw ->
                currentPassword = pw
                needsPasswordPrompt = false
                renderVersion++
            }
        )
    }

    if (showSetPasswordDialog) {
        PasswordPromptDialog(
            title = "Atur Password PDF",
            subtitle = "Lindungi ${originalFile.name} dengan enkripsi kata sandi.",
            confirmLabel = "Terapkan",
            onDismiss = { showSetPasswordDialog = false },
            onConfirm = { newPw ->
                showSetPasswordDialog = false
                scope.launch {
                    val targetDraft = ensureWorkingFile()
                    pdfEngine.protectPdfWithPassword(targetDraft, currentPassword, newPw)
                        .onSuccess {
                            currentPassword = newPw
                            hasUnsavedChanges = true
                            renderVersion++
                            showToast("Kata sandi diterapkan. Klik tombol Disket untuk menyimpan.")
                        }
                        .onFailure {
                            showToast(it.message ?: "Gagal mengunci PDF.")
                        }
                }
            }
        )
    }

    if (showRemovePasswordDialog) {
        PasswordPromptDialog(
            title = "Hapus Password PDF",
            subtitle = "Konfirmasi kata sandi saat ini untuk menghapus proteksi.",
            confirmLabel = "Hapus Kunci",
            onDismiss = { showRemovePasswordDialog = false },
            onConfirm = { pw ->
                showRemovePasswordDialog = false
                scope.launch {
                    val targetDraft = ensureWorkingFile()
                    pdfEngine.removePdfPassword(targetDraft, pw)
                        .onSuccess {
                            currentPassword = null
                            hasUnsavedChanges = true
                            renderVersion++
                            showToast("Kata sandi dihapus. Klik tombol Disket untuk menyimpan.")
                        }
                        .onFailure {
                            showToast(it.message ?: "Kata sandi salah.")
                        }
                }
            }
        )
    }
}

@Composable
private fun TextEditInputDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (text: String, fontSize: Float, colorArgb: Int, coverBg: Boolean) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    var fontSize by remember { mutableFloatStateOf(14f) }
    var selectedColor by remember { mutableStateOf(Color(0xFF1A1A1A)) }
    var coverBackground by remember { mutableStateOf(true) }

    val colors = listOf(
        "Hitam" to Color(0xFF1A1A1A),
        "Merah" to Color(0xFFD12920),
        "Biru" to Color(0xFF1D4ED8),
        "Hijau" to Color(0xFF15803D)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sisipkan / Edit Teks PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Teks") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_text_edit_input")
                )
                Text("Ukuran Font: ${fontSize.toInt()} pt", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 10f..28f
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(colors) { (label, color) ->
                        FilterChip(
                            selected = selectedColor == color,
                            onClick = { selectedColor = color },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { coverBackground = !coverBackground }
                ) {
                    Checkbox(
                        checked = coverBackground,
                        onCheckedChange = { coverBackground = it }
                    )
                    Text(
                        "Tutup latar belakang (timpa teks lama)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text, fontSize, selectedColor.toArgb(), coverBackground) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("pdf_text_edit_save")
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PdfContinuousScrollViewer(
    file: File,
    filePath: String,
    currentPassword: String?,
    renderVersion: Int,
    pageCount: Int,
    pageRatios: List<Float>,
    pageCache: LruCache<Int, ImageBitmap>,
    pdfEngine: PdfEngine,
    scrollListState: LazyListState,
    zoom: Float,
    isFullscreen: Boolean,
    showFullscreenHud: Boolean,
    onUpdateZoom: (Float) -> Unit,
    onToggleFullscreenHud: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hScrollState = rememberScrollState()
    val currentZoom by rememberUpdatedState(zoom)
    val currentOnUpdateZoom by rememberUpdatedState(onUpdateZoom)
    val currentIsFullscreen by rememberUpdatedState(isFullscreen)
    val currentOnToggleHud by rememberUpdatedState(onToggleFullscreenHud)
    var livePinchFactor by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(zoom) {
        if (zoom <= 1.02f && hScrollState.value != 0) {
            hScrollState.scrollTo(0)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var isPinching = false
                    var accumulatedFactor = 1f
                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            isPinching = true
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) {
                                val nextTotal = (currentZoom * accumulatedFactor * zoomChange).coerceIn(0.5f, 4.0f)
                                accumulatedFactor = nextTotal / currentZoom.coerceAtLeast(0.5f)
                                livePinchFactor = accumulatedFactor
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (isPinching) {
                        val committed = (currentZoom * accumulatedFactor).coerceIn(0.5f, 4.0f)
                        livePinchFactor = 1f
                        if (committed != currentZoom) {
                            currentOnUpdateZoom(committed)
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        currentOnUpdateZoom(if (currentZoom > 1.3f) 1.0f else 2.0f)
                    },
                    onTap = {
                        if (currentIsFullscreen) {
                            currentOnToggleHud()
                        }
                    }
                )
            }
    ) {
        val basePadding = if (isFullscreen) 4.dp else 12.dp
        val basePageWidth = (maxWidth - basePadding * 2).coerceAtLeast(180.dp)
        val zoomedPageWidth = (basePageWidth * zoom).coerceAtLeast(120.dp)
        val containerWidth = if (zoomedPageWidth + basePadding * 2 > maxWidth) {
            zoomedPageWidth + basePadding * 2
        } else {
            maxWidth
        }

        val outlineColor = MaterialTheme.colorScheme.outlineVariant
        val cacheKey = "${filePath}_${currentPassword.orEmpty()}_$renderVersion"

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = livePinchFactor
                    scaleY = livePinchFactor
                }
                .horizontalScroll(hScrollState, enabled = zoom > 1.02f)
        ) {
            LazyColumn(
                state = scrollListState,
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(
                    horizontal = basePadding,
                    vertical = if (isFullscreen) 8.dp else 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .width(containerWidth)
                    .fillMaxHeight()
                    .testTag("pdf_scroll_pages")
            ) {
                items(
                    count = pageCount,
                    key = { it },
                    contentType = { "pdf_page" }
                ) { pageIdx ->
                    val ratio = pageRatios.getOrElse(pageIdx) { 1f / 1.414f }
                    PdfScrollPageItem(
                        file = file,
                        cacheKey = cacheKey,
                        pageIndex = pageIdx,
                        currentPassword = currentPassword,
                        aspectRatio = ratio,
                        pageCache = pageCache,
                        pdfEngine = pdfEngine,
                        outlineColor = outlineColor,
                        modifier = Modifier.width(zoomedPageWidth)
                    )
                }
            }
        }

        if (isFullscreen && showFullscreenHud) {
            FullscreenPagePill(
                scrollListState = scrollListState,
                pageCount = pageCount,
                outlineColor = outlineColor,
                onExitFullscreen = onExitFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            )

            ZoomControlBar(
                zoom = zoom,
                onZoomChange = onUpdateZoom,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FullscreenPagePill(
    scrollListState: LazyListState,
    pageCount: Int,
    outlineColor: Color,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, outlineColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Hal ${scrollListState.firstVisibleItemIndex + 1}/$pageCount",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 8.dp)
            )
            IconButton(
                onClick = onExitFullscreen,
                modifier = Modifier.testTag("exit_fullscreen_button")
            ) {
                Icon(Icons.Rounded.FullscreenExit, contentDescription = "Keluar Fullscreen")
            }
        }
    }
}

@Composable
private fun PdfScrollPageItem(
    file: File,
    cacheKey: String,
    pageIndex: Int,
    currentPassword: String?,
    aspectRatio: Float,
    pageCache: LruCache<Int, ImageBitmap>,
    pdfEngine: PdfEngine,
    outlineColor: Color,
    modifier: Modifier = Modifier
) {
    val imgBitmap by produceState<ImageBitmap?>(
        initialValue = pageCache.get(pageIndex),
        key1 = cacheKey,
        key2 = pageIndex
    ) {
        val existing = pageCache.get(pageIndex)
        if (existing != null) {
            value = existing
            return@produceState
        }
        pdfEngine.renderPageBitmap(
            file = file,
            pageIndex = pageIndex,
            password = currentPassword,
            renderScale = 1.35f,
            maxWidthPx = 960,
            preferHardwareBitmap = true
        ).onSuccess { bmp ->
            val converted = bmp.asImageBitmap()
            pageCache.put(pageIndex, converted)
            value = converted
        }
    }

    val effectiveRatio = imgBitmap?.let {
        if (it.height > 0) it.width.toFloat() / it.height.toFloat() else aspectRatio
    } ?: aspectRatio

    Box(
        modifier = modifier
            .aspectRatio(effectiveRatio)
            .background(Color.White)
            .border(0.5.dp, outlineColor),
        contentAlignment = Alignment.Center
    ) {
        val ready = imgBitmap
        if (ready != null) {
            Image(
                bitmap = ready,
                contentDescription = "Halaman PDF ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "Halaman ${pageIndex + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private enum class ImageDragHandle {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

private fun decodeScaledPreviewBitmap(path: String, maxSide: Int): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, boundsOpts)
    val srcW = boundsOpts.outWidth
    val srcH = boundsOpts.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sample = 1
    while ((srcW / sample) > maxSide * 2 || (srcH / sample) > maxSide * 2) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bmp = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
    val maxDim = max(bmp.width, bmp.height)
    if (maxDim <= maxSide) return bmp
    val scale = maxSide.toFloat() / maxDim.toFloat()
    val scaled = Bitmap.createScaledBitmap(
        bmp,
        max(1, (bmp.width * scale).roundToInt()),
        max(1, (bmp.height * scale).roundToInt()),
        true
    )
    if (scaled !== bmp) bmp.recycle()
    return scaled
}

@Composable
private fun InteractiveImageOverlay(
    bitmap: ImageBitmap,
    imageAspect: Float,
    centerXNorm: Float,
    centerYNorm: Float,
    widthNorm: Float,
    zoom: Float,
    onTransformChange: (centerXNorm: Float, centerYNorm: Float, widthNorm: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val safeAspect = imageAspect.coerceIn(0.1f, 10f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val handleSizeDp = (18f / zoom.coerceIn(0.6f, 2.5f)).dp
    val borderWidthDp = (2f / zoom.coerceIn(0.6f, 2.5f)).dp

    val currentCx by rememberUpdatedState(centerXNorm)
    val currentCy by rememberUpdatedState(centerYNorm)
    val currentW by rememberUpdatedState(widthNorm)
    val currentZoom by rememberUpdatedState(zoom)
    val currentOnChange by rememberUpdatedState(onTransformChange)

    BoxWithConstraints(modifier = modifier) {
        val pageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val pageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val desiredW = pageW * widthNorm.coerceIn(0.08f, 0.98f)
        val desiredH = desiredW / safeAspect
        val maxH = pageH * 0.98f
        val boxH = desiredH.coerceAtMost(maxH)
        val boxW = if (desiredH > maxH) boxH * safeAspect else desiredW

        val centerX = (centerXNorm.coerceIn(0f, 1f) * pageW).coerceIn(boxW / 2f, max(boxW / 2f, pageW - boxW / 2f))
        val centerY = (centerYNorm.coerceIn(0f, 1f) * pageH).coerceIn(boxH / 2f, max(boxH / 2f, pageH - boxH / 2f))
        val left = centerX - boxW / 2f
        val top = centerY - boxH / 2f
        val handlePx = with(density) { handleSizeDp.toPx() }
        val baseHitRadiusPx = with(density) { 26.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("image_overlay_container")
                .pointerInput(safeAspect, pageW, pageH) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position

                        val w0Desired = pageW * currentW.coerceIn(0.08f, 0.98f)
                        val h0Desired = w0Desired / safeAspect
                        val h0Max = pageH * 0.98f
                        val h0 = h0Desired.coerceAtMost(h0Max)
                        val w0 = if (h0Desired > h0Max) h0 * safeAspect else w0Desired
                        val cx0 = (currentCx.coerceIn(0f, 1f) * pageW).coerceIn(w0 / 2f, max(w0 / 2f, pageW - w0 / 2f))
                        val cy0 = (currentCy.coerceIn(0f, 1f) * pageH).coerceIn(h0 / 2f, max(h0 / 2f, pageH - h0 / 2f))
                        val l0 = cx0 - w0 / 2f
                        val t0 = cy0 - h0 / 2f
                        val r0 = cx0 + w0 / 2f
                        val b0 = cy0 + h0 / 2f

                        val hitRadius = baseHitRadiusPx / currentZoom.coerceAtLeast(0.5f)
                        val distTL = hypot(startPos.x - l0, startPos.y - t0)
                        val distTR = hypot(startPos.x - r0, startPos.y - t0)
                        val distBL = hypot(startPos.x - l0, startPos.y - b0)
                        val distBR = hypot(startPos.x - r0, startPos.y - b0)
                        val minCornerDist = minOf(distTL, distTR, distBL, distBR)

                        val mode = when {
                            minCornerDist <= hitRadius -> when (minCornerDist) {
                                distTL -> ImageDragHandle.TOP_LEFT
                                distTR -> ImageDragHandle.TOP_RIGHT
                                distBL -> ImageDragHandle.BOTTOM_LEFT
                                else -> ImageDragHandle.BOTTOM_RIGHT
                            }
                            startPos.x in l0..r0 && startPos.y in t0..b0 -> ImageDragHandle.MOVE
                            else -> ImageDragHandle.NONE
                        }

                        if (mode == ImageDragHandle.NONE) {
                            return@awaitEachGesture
                        }

                        down.consume()

                        val anchorX = when (mode) {
                            ImageDragHandle.TOP_LEFT, ImageDragHandle.BOTTOM_LEFT -> r0
                            ImageDragHandle.TOP_RIGHT, ImageDragHandle.BOTTOM_RIGHT -> l0
                            else -> cx0
                        }
                        val anchorY = when (mode) {
                            ImageDragHandle.TOP_LEFT, ImageDragHandle.TOP_RIGHT -> b0
                            ImageDragHandle.BOTTOM_LEFT, ImageDragHandle.BOTTOM_RIGHT -> t0
                            else -> cy0
                        }
                        val startCornerX = when (mode) {
                            ImageDragHandle.TOP_LEFT, ImageDragHandle.BOTTOM_LEFT -> l0
                            else -> r0
                        }
                        val startCornerY = when (mode) {
                            ImageDragHandle.TOP_LEFT, ImageDragHandle.TOP_RIGHT -> t0
                            else -> b0
                        }
                        val dirX = if (mode == ImageDragHandle.TOP_LEFT || mode == ImageDragHandle.BOTTOM_LEFT) -1f else 1f
                        val dirY = if (mode == ImageDragHandle.TOP_LEFT || mode == ImageDragHandle.TOP_RIGHT) -1f else 1f
                        val diagLen = hypot(safeAspect, 1f)
                        val ux = dirX * safeAspect / diagLen
                        val uy = dirY / diagLen

                        var cumulativeDrag = Offset.Zero
                        val pointerId = down.id

                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } > 1) {
                                // Yield smoothly to two-finger pinch zoom
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                change.consume()
                                cumulativeDrag += delta
                                if (mode == ImageDragHandle.MOVE) {
                                    val halfW = w0 / 2f
                                    val halfH = h0 / 2f
                                    val nextCx = (cx0 + cumulativeDrag.x).coerceIn(halfW, max(halfW, pageW - halfW))
                                    val nextCy = (cy0 + cumulativeDrag.y).coerceIn(halfH, max(halfH, pageH - halfH))
                                    currentOnChange(nextCx / pageW, nextCy / pageH, w0 / pageW)
                                } else {
                                    val vx = (startCornerX + cumulativeDrag.x) - anchorX
                                    val vy = (startCornerY + cumulativeDrag.y) - anchorY
                                    val proj = vx * ux + vy * uy
                                    val tRaw = proj / diagLen

                                    val minW = pageW * 0.08f
                                    val minT = minW / safeAspect
                                    val maxWByEdge = if (dirX > 0f) pageW - anchorX else anchorX
                                    val maxHByEdge = if (dirY > 0f) pageH - anchorY else anchorY
                                    val maxWLimit = pageW * 0.98f
                                    val maxHLimit = pageH * 0.98f
                                    val maxT = minOf(
                                        maxWByEdge / safeAspect,
                                        maxHByEdge,
                                        maxWLimit / safeAspect,
                                        maxHLimit
                                    ).coerceAtLeast(minT)

                                    val t = tRaw.coerceIn(minT, maxT)
                                    val nextW = t * safeAspect
                                    val nextH = t
                                    val nextCx = anchorX + dirX * (nextW / 2f)
                                    val nextCy = anchorY + dirY * (nextH / 2f)
                                    currentOnChange(nextCx / pageW, nextCy / pageH, nextW / pageW)
                                }
                            }
                        }
                    }
                }
        ) {
            // Live image preview with exact aspect ratio & primary selection frame
            Box(
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(
                        width = with(density) { boxW.toDp() },
                        height = with(density) { boxH.toDp() }
                    )
                    .border(borderWidthDp, primaryColor)
                    .testTag("image_overlay_body")
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Gambar yang akan ditempel",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 4 circular corner resize handles (aspect ratio strictly preserved)
            val cornerSpecs = listOf(
                Triple(left, top, "image_handle_tl"),
                Triple(left + boxW, top, "image_handle_tr"),
                Triple(left, top + boxH, "image_handle_bl"),
                Triple(left + boxW, top + boxH, "image_handle_br")
            )
            cornerSpecs.forEach { (cx, cy, tag) ->
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (cx - handlePx / 2f).roundToInt(),
                                (cy - handlePx / 2f).roundToInt()
                            )
                        }
                        .size(handleSizeDp)
                        .background(primaryColor, CircleShape)
                        .border(borderWidthDp, Color.White, CircleShape)
                        .testTag(tag)
                )
            }
        }
    }
}

