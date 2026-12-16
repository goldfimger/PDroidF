package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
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
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.model.SavedSignature
import com.example.model.SearchMatch
import com.example.model.SignaturePlacement
import com.example.model.TextAnnotationDraft
import com.example.model.ViewerMode
import com.example.ui.components.PasswordPromptDialog
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.ZoomControlBar
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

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
    val file = remember(filePath) { File(filePath) }
    val docItem = remember(filePath) {
        PdfDocumentItem(
            id = file.absolutePath,
            name = file.name,
            path = file.absolutePath,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
            pageCount = 1,
            isEncrypted = false,
            fileType = com.example.model.DocFileType.PDF
        )
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current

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

    // Image insert state
    var pendingImageCachePath by remember { mutableStateOf<String?>(null) }
    var showImageOptionsDialog by remember { mutableStateOf(false) }
    var imageWidthNorm by remember { mutableFloatStateOf(0.40f) }

    val pickImageToInsertLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                pdfEngine.copyImageUriToCache(uri)
                    .onSuccess { cached ->
                        pendingImageCachePath = cached.absolutePath
                        imageWidthNorm = 0.40f
                        showImageOptionsDialog = true
                    }
                    .onFailure {
                        onShowMessage(it.message ?: "Gagal memuat gambar.")
                    }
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

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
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
    val pageCache = remember(filePath, currentPassword, renderVersion) { mutableStateMapOf<Int, ImageBitmap>() }
    var scrollToPageTrigger by remember { mutableIntStateOf(0) }

    DisposableEffect(filePath) {
        onDispose {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                pdfEngine.closeRenderSession()
            }
        }
    }

    // Load page count once per document / password / edit version (never on scroll!)
    LaunchedEffect(filePath, currentPassword, renderVersion) {
        val countResult = pdfEngine.getPageCount(file, currentPassword)
        countResult.onSuccess { count ->
            pageCount = count
            val safePage = currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
            if (safePage != currentPage) currentPage = safePage
            needsPasswordPrompt = false
        }.onFailure { err ->
            if (err is PdfPasswordRequiredException || err is PdfWrongPasswordException) {
                passwordPromptMessage = err.message ?: "Masukkan kata sandi."
                needsPasswordPrompt = true
            } else {
                onShowMessage(err.message ?: "Gagal membuka dokumen PDF.")
            }
        }
        if (viewerMode != ViewerMode.EDIT) {
            isLoadingPage = false
        }
    }

    // Render single-page bitmap only when in Edit Mode
    LaunchedEffect(filePath, currentPage, currentPassword, renderVersion, viewerMode) {
        if (viewerMode == ViewerMode.EDIT) {
            isLoadingPage = true
            val safePage = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            pdfEngine.renderPageBitmap(file, safePage, currentPassword, 2.0f, maxWidthPx = 1680)
                .onSuccess { bmp ->
                    pageBitmap = bmp
                    pageCache[safePage] = bmp.asImageBitmap()
                    needsPasswordPrompt = false
                }
                .onFailure { err ->
                    if (err is PdfPasswordRequiredException || err is PdfWrongPasswordException) {
                        passwordPromptMessage = err.message ?: "Masukkan kata sandi."
                        needsPasswordPrompt = true
                    } else {
                        onShowMessage(err.message ?: "Gagal merender halaman.")
                    }
                }
            isLoadingPage = false
        }
    }

    // Keep currentPage synced with scroll position in Preview & Reading modes
    LaunchedEffect(viewerMode, scrollListState) {
        if (viewerMode != ViewerMode.EDIT) {
            snapshotFlow { scrollListState.firstVisibleItemIndex }
                .collect { visibleIdx ->
                    if (visibleIdx in 0 until pageCount) {
                        currentPage = visibleIdx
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
                                    text = file.name,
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
                                                EditorToolMode.PLACE_IMAGE -> append(" • Ketuk halaman untuk Tambah Gambar")
                                                EditorToolMode.VIEW -> append(" • Mode Edit")
                                            }
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                            }
                        },
                        actions = {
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
                                                pdfEngine.searchInDocument(file, currentPassword, searchQuery)
                                                    .onSuccess { matches ->
                                                        searchMatches = matches
                                                        activeMatchIdx = 0
                                                         if (matches.isNotEmpty()) {
                                                             currentPage = matches.first().pageIndex
                                                             scrollToPageTrigger++
                                                         } else {
                                                             onShowMessage("Kata/kalimat tidak ditemukan.")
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
                                            pdfEngine.extractAllPagesText(file, currentPassword)
                                                .onSuccess { pages ->
                                                    extractedPageText = pages.getOrElse(currentPage) { "" }
                                                    showPageTextEditor = true
                                                }
                                                .onFailure {
                                                    onShowMessage(it.message ?: "Gagal membaca teks halaman.")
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
                                        if (activeTool == EditorToolMode.PLACE_IMAGE) {
                                            activeTool = EditorToolMode.VIEW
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
            // Mode Preview & Mode Baca: Smooth continuous vertical scroll across all pages
            val hScrollState = rememberScrollState()
            LaunchedEffect(zoom) {
                if (zoom <= 1.02f) {
                    hScrollState.scrollTo(0)
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    if (zoomChange != 1f) {
                                        updateZoom(zoom * zoomChange)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
                    .pointerInput(isFullscreen) {
                        detectTapGestures(
                            onDoubleTap = {
                                updateZoom(if (zoom > 1.3f) 1.0f else 2.0f)
                            },
                            onTap = {
                                if (isFullscreen) {
                                    showFullscreenHud = !showFullscreenHud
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(hScrollState, enabled = zoom > 1.02f)
                ) {
                    LazyColumn(
                        state = scrollListState,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        contentPadding = PaddingValues(
                            horizontal = basePadding,
                            vertical = if (isFullscreen) 8.dp else 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            val cachedImg = pageCache[pageIdx]
                            LaunchedEffect(filePath, pageIdx, currentPassword, renderVersion) {
                                if (pageCache[pageIdx] == null) {
                                    pdfEngine.renderPageBitmap(
                                        file = file,
                                        pageIndex = pageIdx,
                                        password = currentPassword,
                                        renderScale = 1.5f,
                                        maxWidthPx = 1200,
                                        preferHardwareBitmap = true
                                    ).onSuccess { bmp ->
                                        if (pageCache.size >= 8) {
                                            val farthestKey = pageCache.keys.maxByOrNull {
                                                kotlin.math.abs(it - pageIdx)
                                            }
                                            if (farthestKey != null && farthestKey != pageIdx) {
                                                pageCache.remove(farthestKey)
                                            }
                                        }
                                        pageCache[pageIdx] = bmp.asImageBitmap()
                                    }
                                }
                                // Gently prefetch next page into GPU bitmap cache
                                val nextIdx = pageIdx + 1
                                if (nextIdx < pageCount && pageCache[nextIdx] == null) {
                                    pdfEngine.renderPageBitmap(
                                        file = file,
                                        pageIndex = nextIdx,
                                        password = currentPassword,
                                        renderScale = 1.5f,
                                        maxWidthPx = 1200,
                                        preferHardwareBitmap = true
                                    ).onSuccess { nextBmp ->
                                        if (pageCache.size < 8) {
                                            pageCache[nextIdx] = nextBmp.asImageBitmap()
                                        }
                                    }
                                }
                            }

                            val aspectRatio = if (cachedImg != null && cachedImg.height > 0) {
                                cachedImg.width.toFloat() / cachedImg.height.toFloat()
                            } else {
                                1f / 1.414f
                            }

                            Card(
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .width(zoomedPageWidth)
                                    .aspectRatio(aspectRatio)
                                    .graphicsLayer {
                                        compositingStrategy = CompositingStrategy.Offscreen
                                    }
                            ) {
                                if (cachedImg != null) {
                                    Image(
                                        bitmap = cachedImg,
                                        contentDescription = "Halaman PDF ${pageIdx + 1}",
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                            Text(
                                                text = "Halaman ${pageIdx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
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
        } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(0.5f, 4.0f)
                        zoom = nextZoom
                        if (nextZoom > 1.0f) {
                            val maxPanX = (viewportSize.width * (nextZoom - 1f)) / 2f
                            val maxPanY = (viewportSize.height * (nextZoom - 1f)) / 2f
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                            )
                        } else {
                            panOffset = Offset.Zero
                        }
                    }
                }
                .pointerInput(activeTool, isFullscreen, viewportSize, zoom, panOffset) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (activeTool == EditorToolMode.VIEW) {
                                updateZoom(if (zoom > 1.3f) 1.0f else 2.0f)
                            }
                        },
                        onTap = { tapOffset ->
                            val cx = viewportSize.width / 2f
                            val cy = viewportSize.height / 2f
                            val unzoomedX = (tapOffset.x - cx - panOffset.x) / zoom + cx
                            val unzoomedY = (tapOffset.y - cy - panOffset.y) / zoom + cy
                            when (activeTool) {
                                EditorToolMode.PLACE_TEXT -> {
                                    if (viewportSize.width > 0 && viewportSize.height > 0) {
                                        val xNorm = (unzoomedX / viewportSize.width).coerceIn(0.05f, 0.9f)
                                        val yNorm = (unzoomedY / viewportSize.height).coerceIn(0.05f, 0.92f)
                                        pendingTextTap = xNorm to yNorm
                                    }
                                }
                                EditorToolMode.PLACE_SIGNATURE -> {
                                    val sig = selectedSignatureForPlace
                                    if (sig == null) {
                                        showSignaturePad = true
                                    } else if (viewportSize.width > 0 && viewportSize.height > 0) {
                                        val xNorm = (unzoomedX / viewportSize.width).coerceIn(0.05f, 0.8f)
                                        val yNorm = (unzoomedY / viewportSize.height).coerceIn(0.1f, 0.88f)
                                        scope.launch {
                                            pdfEngine.applySignatureToPdf(
                                                file = file,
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
                                                activeTool = EditorToolMode.VIEW
                                                renderVersion++
                                                onDocumentsChanged()
                                                onShowMessage("Tanda tangan digital berhasil dibubuhkan.")
                                            }.onFailure {
                                                onShowMessage(it.message ?: "Gagal membubuhkan tanda tangan.")
                                            }
                                        }
                                    }
                                }
                                EditorToolMode.PLACE_IMAGE -> {
                                    val imgPath = pendingImageCachePath
                                    if (imgPath == null) {
                                        pickImageToInsertLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } else if (viewportSize.width > 0 && viewportSize.height > 0) {
                                        val xNorm = (unzoomedX / viewportSize.width).coerceIn(0.05f, 0.95f)
                                        val yNorm = (unzoomedY / viewportSize.height).coerceIn(0.05f, 0.95f)
                                        scope.launch {
                                            pdfEngine.applyImageToPdf(
                                                file = file,
                                                password = currentPassword,
                                                placement = ImagePlacement(
                                                    pageIndex = currentPage,
                                                    xNorm = xNorm,
                                                    yNorm = yNorm,
                                                    widthNorm = imageWidthNorm,
                                                    imageFilePath = imgPath
                                                )
                                            ).onSuccess {
                                                File(imgPath).delete()
                                                pendingImageCachePath = null
                                                activeTool = EditorToolMode.VIEW
                                                renderVersion++
                                                onDocumentsChanged()
                                                onShowMessage("Gambar berhasil ditambahkan ke PDF.")
                                            }.onFailure {
                                                onShowMessage(it.message ?: "Gagal menambahkan gambar.")
                                            }
                                        }
                                    }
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
            if (isLoadingPage && pageBitmap == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (pageBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isFullscreen) 4.dp else 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            scaleX = zoom
                            scaleY = zoom
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                    ) {
                        Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = "Halaman PDF ${currentPage + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Active tap-tool instruction banner
            if (!isFullscreen && viewerMode == ViewerMode.EDIT && activeTool != EditorToolMode.VIEW) {
                val hint = when (activeTool) {
                    EditorToolMode.PLACE_TEXT -> "Ketuk area halaman PDF untuk menambah/menimpa teks"
                    EditorToolMode.PLACE_SIGNATURE -> "Ketuk area halaman PDF untuk menempelkan tanda tangan"
                    EditorToolMode.PLACE_IMAGE -> "Ketuk area halaman PDF untuk menempelkan gambar"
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
                    pdfEngine.applyTextEditsToPdf(
                        file = file,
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
                        activeTool = EditorToolMode.VIEW
                        renderVersion++
                        onDocumentsChanged()
                        onShowMessage("Teks berhasil disimpan ke PDF.")
                    }.onFailure {
                        onShowMessage(it.message ?: "Gagal menyimpan teks.")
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
                            pdfEngine.applyTextEditsToPdf(
                                file = file,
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
                                renderVersion++
                                onDocumentsChanged()
                                onShowMessage("Halaman diperbarui.")
                            }.onFailure {
                                onShowMessage(it.message ?: "Gagal memperbarui teks.")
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
                            onShowMessage("Ketuk area halaman PDF untuk menempelkan tanda tangan.")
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
                onShowMessage("Tanda tangan disimpan! Ketuk halaman PDF untuk menempelkannya.")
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
                        onExportPdfCopy(docItem, "${file.nameWithoutExtension}_export.pdf", currentPassword)
                    }
                )
                ListItem(
                    headlineContent = { Text("Konversi ke Word (.docx)") },
                    leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        onConvertToDocx(docItem, currentPassword)
                    }
                )
                ListItem(
                    headlineContent = { Text("Ekspor Teks Docs (.txt)") },
                    leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showToolsMenuSheet = false
                        onConvertToTxt(docItem, currentPassword)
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
            subtitle = "Lindungi ${file.name} dengan enkripsi kata sandi.",
            confirmLabel = "Terapkan",
            onDismiss = { showSetPasswordDialog = false },
            onConfirm = { newPw ->
                showSetPasswordDialog = false
                scope.launch {
                    pdfEngine.protectPdfWithPassword(file, currentPassword, newPw)
                        .onSuccess {
                            currentPassword = newPw
                            renderVersion++
                            onDocumentsChanged()
                            onShowMessage("Dokumen berhasil dikunci dengan kata sandi.")
                        }
                        .onFailure {
                            onShowMessage(it.message ?: "Gagal mengunci PDF.")
                        }
                }
            }
        )
    }

    if (showImageOptionsDialog && pendingImageCachePath != null) {
        val imgFile = pendingImageCachePath!!
        val previewBmp = remember(imgFile) { BitmapFactory.decodeFile(imgFile) }
        AlertDialog(
            onDismissRequest = { showImageOptionsDialog = false },
            title = { Text("Sisipkan Gambar ke PDF") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Pratinjau gambar sisipan",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(8.dp)
                        )
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Lebar gambar di halaman: ${(imageWidthNorm * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = imageWidthNorm,
                            onValueChange = { imageWidthNorm = it },
                            valueRange = 0.18f..0.80f
                        )
                    }
                    Text(
                        text = "Setelah memilih ukuran, ketuk posisi pada halaman PDF untuk menempelkan gambar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImageOptionsDialog = false
                        activeTool = EditorToolMode.PLACE_IMAGE
                        onShowMessage("Ketuk halaman PDF untuk menempelkan gambar.")
                    },
                    modifier = Modifier.testTag("confirm_insert_image_size")
                ) {
                    Text("Tempel di Halaman")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImageOptionsDialog = false
                        File(imgFile).delete()
                        pendingImageCachePath = null
                    }
                ) {
                    Text("Batal")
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
                    pdfEngine.removePdfPassword(file, pw)
                        .onSuccess {
                            currentPassword = null
                            renderVersion++
                            onDocumentsChanged()
                            onShowMessage("Kata sandi berhasil dihapus.")
                        }
                        .onFailure {
                            onShowMessage(it.message ?: "Kata sandi salah.")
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
