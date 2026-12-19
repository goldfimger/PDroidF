package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.engine.PdfEngine
import com.example.model.DocFileType
import com.example.model.PdfDocumentItem
import com.example.ui.components.ZoomControlBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordDocsPreviewScreen(
    document: PdfDocumentItem,
    defaultZoom: Float,
    pdfEngine: PdfEngine,
    onBack: () -> Unit,
    onConvertAndEditPdf: (PdfDocumentItem) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    var contentText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var isReadingMode by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showFullscreenHud by remember { mutableStateOf(true) }

    var zoom by remember { mutableFloatStateOf(defaultZoom.coerceIn(0.5f, 3.0f)) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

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

    LaunchedEffect(document.id) {
        isLoading = true
        pdfEngine.readWordOrDocsText(document)
            .onSuccess {
                contentText = it
                errorMessage = null
            }
            .onFailure {
                errorMessage = it.message ?: "Gagal memuat pratinjau dokumen."
            }
        isLoading = false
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
                                    text = document.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isReadingMode) "Mode Baca • ${document.fileType.name}" else "Mode Preview • ${document.fileType.name}",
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
                                modifier = Modifier.testTag("doc_preview_search")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Cari teks")
                            }
                            FilledTonalButton(
                                onClick = { isReadingMode = !isReadingMode },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("preview_to_reading_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isReadingMode) "Preview" else "Mode Baca", maxLines = 1)
                            }
                            if (!isReadingMode) {
                                IconButton(
                                    onClick = { onConvertAndEditPdf(document) },
                                    modifier = Modifier.testTag("doc_preview_edit_pdf")
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Edit sebagai PDF")
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        isFullscreen = true
                                        showFullscreenHud = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Mode Fullscreen")
                                }
                            }
                        }
                    )

                    AnimatedVisibility(visible = showSearchBar) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Cari kata atau kalimat...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    showSearchBar = false
                                    searchQuery = ""
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Tutup cari")
                                }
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
                    ZoomControlBar(
                        zoom = zoom,
                        onZoomChange = { zoom = it.coerceIn(0.5f, 3.0f) },
                        minZoom = 0.5f,
                        maxZoom = 3.0f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isReadingMode) {
                        FilledTonalButton(
                            onClick = { onConvertAndEditPdf(document) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Konversi & Edit sebagai PDF")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val currentZoom by rememberUpdatedState(zoom)
        val currentIsFullscreen by rememberUpdatedState(isFullscreen)
        var livePinchFactor by remember { mutableFloatStateOf(1f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var isPinching = false
                        var accumulatedFactor = 1f
                        do {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                isPinching = true
                                val zoomChange = event.calculateZoom()
                                if (zoomChange != 1f) {
                                    val nextTotal = (currentZoom * accumulatedFactor * zoomChange).coerceIn(0.5f, 3.0f)
                                    accumulatedFactor = nextTotal / currentZoom.coerceAtLeast(0.5f)
                                    livePinchFactor = accumulatedFactor
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (isPinching) {
                            val committed = (currentZoom * accumulatedFactor).coerceIn(0.5f, 3.0f)
                            livePinchFactor = 1f
                            if (committed != currentZoom) {
                                zoom = committed
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoom = if (currentZoom > 1.25f) 1.0f else 1.6f
                        },
                        onTap = {
                            if (currentIsFullscreen) {
                                showFullscreenHud = !showFullscreenHud
                            }
                        }
                    )
                }
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            } else {
                val highlightBg = MaterialTheme.colorScheme.primaryContainer
                val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
                val paragraphs = remember(contentText) {
                    val raw = contentText.ifBlank { "(Dokumen tidak berisi teks)" }
                    raw.split(Regex("\\r?\\n")).map { it.ifEmpty { " " } }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = livePinchFactor
                            scaleY = livePinchFactor
                        }
                        .background(MaterialTheme.colorScheme.surface),
                    contentPadding = PaddingValues(
                        horizontal = if (isReadingMode) 16.dp else 20.dp,
                        vertical = if (isReadingMode) 16.dp else 20.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = paragraphs,
                        key = { idx, _ -> idx },
                        contentType = { _, _ -> "paragraph" }
                    ) { _, para ->
                        val annotated = remember(para, searchQuery, highlightBg, highlightFg) {
                            val q = searchQuery.trim()
                            if (q.isEmpty() || !para.contains(q, ignoreCase = true)) {
                                null
                            } else {
                                buildAnnotatedString {
                                    append(para)
                                    var start = 0
                                    while (true) {
                                        val idx = para.indexOf(q, start, ignoreCase = true)
                                        if (idx < 0) break
                                        addStyle(
                                            style = SpanStyle(
                                                background = highlightBg,
                                                color = highlightFg,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            start = idx,
                                            end = idx + q.length
                                        )
                                        start = idx + q.length
                                    }
                                }
                            }
                        }
                        if (annotated != null) {
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (15f * zoom).sp,
                                    lineHeight = (23f * zoom).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = para,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (15f * zoom).sp,
                                    lineHeight = (23f * zoom).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item(key = "bottom_spacer") {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            if (isFullscreen && showFullscreenHud) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    IconButton(onClick = { isFullscreen = false }) {
                        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Keluar Fullscreen")
                    }
                }

                ZoomControlBar(
                    zoom = zoom,
                    onZoomChange = { zoom = it.coerceIn(0.5f, 3.0f) },
                    minZoom = 0.5f,
                    maxZoom = 3.0f,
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
