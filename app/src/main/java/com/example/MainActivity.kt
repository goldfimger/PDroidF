package com.example

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.model.DocFileType
import com.example.model.PdfDocumentItem
import com.example.ui.MainViewModel
import com.example.ui.components.CreatePdfDialog
import com.example.ui.components.ExportResultDialog
import com.example.ui.components.OcrResultDialog
import com.example.ui.components.PasswordPromptDialog
import com.example.ui.components.SignaturePadDialog
import com.example.ui.screens.AboutTabScreen
import com.example.ui.screens.CameraScannerScreen
import com.example.ui.screens.DocumentsTabScreen
import com.example.ui.screens.PdfEditorScreen
import com.example.ui.screens.ToolsTabScreen
import com.example.ui.screens.WordDocsPreviewScreen
import com.example.ui.theme.PDroidFTheme
import kotlinx.serialization.Serializable

@Serializable
data object MainTabsRoute

@Serializable
data class PdfEditorRoute(
    val filePath: String,
    val initialTool: String = "view"
)

@Serializable
data class WordDocsPreviewRoute(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val fileTypeName: String,
    val uriString: String? = null
)

@Serializable
data object CameraScannerRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            PDroidFTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                PDroidFApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun PDroidFApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val explorerEntries by viewModel.explorerEntries.collectAsStateWithLifecycle()
    val explorerRoot by viewModel.explorerRoot.collectAsStateWithLifecycle()
    val explorerFilter by viewModel.explorerFilter.collectAsStateWithLifecycle()
    val explorerStack by viewModel.explorerStack.collectAsStateWithLifecycle()
    val storageVolumes by viewModel.storageVolumes.collectAsStateWithLifecycle()
    val needsStoragePermission by viewModel.needsStoragePermission.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val savedSignatures by viewModel.savedSignatures.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val exportResult by viewModel.exportResult.collectAsStateWithLifecycle()
    val ocrTextResult by viewModel.ocrTextResult.collectAsStateWithLifecycle()
    val aiResult by viewModel.aiResult.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showCreatePdfDialog by remember { mutableStateOf(false) }
    var docPendingUnlockForOp by remember { mutableStateOf<Pair<PdfDocumentItem, String>?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshExplorerIfStale()
    }

    val openDocLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importUri(uri)
        }
    }

    val storagePermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshExplorer()
    }

    val openDocForEditorLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importUri(uri) { imported ->
                if (imported.fileType == DocFileType.PDF) {
                    navController.navigate(PdfEditorRoute(imported.path, "edit"))
                } else {
                    viewModel.convertWordDocsAndOpenPdf(imported) { pdfPath ->
                        navController.navigate(PdfEditorRoute(pdfPath, "edit"))
                    }
                }
            }
        }
    }

    val pickImageForOcrLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) {
                viewModel.runOcrOnBitmap(bmp)
            } else {
                viewModel.postMessage("Gagal memuat gambar untuk OCR.")
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = MainTabsRoute
        ) {
            composable<MainTabsRoute> {
                val isWide = LocalConfiguration.current.screenWidthDp >= 600
                val tabItems = listOf(
                    Triple(stringResource(R.string.tab_documents), Icons.Rounded.Folder, Icons.Outlined.Folder),
                    Triple(stringResource(R.string.tab_tools), Icons.Rounded.Build, Icons.Outlined.Build),
                    Triple(stringResource(R.string.tab_about), Icons.Rounded.Info, Icons.Outlined.Info)
                )

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar {
                                tabItems.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                                    NavigationBarItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == index) selectedIcon else unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("nav_tab_$index")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWide) {
                            NavigationRail {
                                tabItems.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                                    NavigationRailItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == index) selectedIcon else unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("rail_tab_$index")
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(modifier = Modifier.widthIn(max = 840.dp)) {
                                when (selectedTab) {
                                    0 -> DocumentsTabScreen(
                                        entries = explorerEntries,
                                        explorerRoot = explorerRoot,
                                        explorerFilter = explorerFilter,
                                        explorerStack = explorerStack,
                                        storageVolumes = storageVolumes,
                                        externalTreeName = settings.externalTreeName,
                                        needsStoragePermission = needsStoragePermission,
                                        searchQuery = searchQuery,
                                        sortOption = sortOption,
                                        onSearchQueryChange = viewModel::setSearchQuery,
                                        onSortOptionChange = viewModel::setSortOption,
                                        onExplorerRootChange = viewModel::setExplorerRoot,
                                        onExplorerFilterChange = viewModel::setExplorerFilter,
                                        onRequestStoragePermission = {
                                            runCatching {
                                                storagePermissionLauncher.launch(
                                                    viewModel.pdfEngine.createAllFilesAccessIntent()
                                                )
                                            }.onFailure {
                                                viewModel.postMessage("Tidak dapat membuka pengaturan izin penyimpanan.")
                                            }
                                        },
                                        onRefreshExplorer = viewModel::refreshExplorer,
                                        onEnterFolder = viewModel::enterFolder,
                                        onNavigateUpFolder = viewModel::navigateUpFolder,
                                        onOpenDocumentPreview = { doc ->
                                            if (doc.fileType == DocFileType.PDF) {
                                                viewModel.openPdfForEditor(doc) { localPath ->
                                                    navController.navigate(PdfEditorRoute(localPath, "preview"))
                                                }
                                            } else {
                                                navController.navigate(
                                                    WordDocsPreviewRoute(
                                                        id = doc.id,
                                                        name = doc.name,
                                                        path = doc.path,
                                                        sizeBytes = doc.sizeBytes,
                                                        lastModified = doc.lastModified,
                                                        fileTypeName = doc.fileType.name,
                                                        uriString = doc.uriString
                                                    )
                                                )
                                            }
                                        },
                                        onConvertWordDocsToPdf = { doc ->
                                            viewModel.convertWordDocsAndOpenPdf(doc) { pdfPath ->
                                                navController.navigate(PdfEditorRoute(pdfPath, "preview"))
                                            }
                                        },
                                        onImportClick = {
                                            openDocLauncher.launch(
                                                arrayOf(
                                                    "application/pdf",
                                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                    "application/msword",
                                                    "text/plain",
                                                    "application/rtf",
                                                    "image/*"
                                                )
                                            )
                                        },
                                        onCreatePdfClick = { showCreatePdfDialog = true },
                                        onScanCameraClick = { navController.navigate(CameraScannerRoute) },
                                        onRenameDocument = viewModel::renameDocument,
                                        onDeleteDocument = viewModel::deleteDocument,
                                        onLockDocument = { doc, pw -> viewModel.protectPdf(doc, null, pw) },
                                        onUnlockDocument = viewModel::removePdfPassword
                                    )

                                    1 -> ToolsTabScreen(
                                        pdfEngine = viewModel.pdfEngine,
                                        storageVolumes = storageVolumes,
                                        externalTreeUri = settings.externalTreeUri,
                                        externalTreeName = settings.externalTreeName,
                                        onRequestStoragePermission = {
                                            runCatching {
                                                storagePermissionLauncher.launch(
                                                    viewModel.pdfEngine.createAllFilesAccessIntent()
                                                )
                                            }.onFailure {
                                                viewModel.postMessage("Tidak dapat membuka pengaturan izin penyimpanan.")
                                            }
                                        },
                                        onOpenSystemPickerForEdit = {
                                            openDocForEditorLauncher.launch(
                                                arrayOf(
                                                    "application/pdf",
                                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                    "application/msword",
                                                    "text/plain",
                                                    "application/rtf"
                                                )
                                            )
                                        },
                                        onOpenDocumentForEdit = { doc ->
                                            if (doc.fileType == DocFileType.PDF) {
                                                viewModel.openPdfForEditor(doc) { localPath ->
                                                    navController.navigate(PdfEditorRoute(localPath, "edit"))
                                                }
                                            } else {
                                                viewModel.convertWordDocsAndOpenPdf(doc) { pdfPath ->
                                                    navController.navigate(PdfEditorRoute(pdfPath, "edit"))
                                                }
                                            }
                                        },
                                        onOpenCameraScanner = { navController.navigate(CameraScannerRoute) },
                                        onPickImageForOcr = {
                                            pickImageForOcrLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onRunOcrOnDocument = { doc ->
                                            if (doc.isEncrypted) {
                                                docPendingUnlockForOp = doc to "ocr"
                                            } else {
                                                viewModel.runOcrOnPdfPage(doc)
                                            }
                                        },
                                        onConvertToDocx = { doc ->
                                            if (doc.isEncrypted) {
                                                docPendingUnlockForOp = doc to "docx"
                                            } else {
                                                viewModel.convertToDocx(doc)
                                            }
                                        },
                                        onConvertToTxt = { doc ->
                                            if (doc.isEncrypted) {
                                                docPendingUnlockForOp = doc to "txt"
                                            } else {
                                                viewModel.convertToTxt(doc)
                                            }
                                        },
                                        onExportImages = { doc, fmt ->
                                            if (doc.isEncrypted) {
                                                docPendingUnlockForOp = doc to "img_${fmt.name}"
                                            } else {
                                                viewModel.exportToImages(doc, fmt)
                                            }
                                        },
                                        onExportPdfCopy = { doc ->
                                            if (doc.isEncrypted) {
                                                docPendingUnlockForOp = doc to "pdf"
                                            } else {
                                                viewModel.exportToPdfCopy(doc, "${doc.name.substringBeforeLast('.')}_ekspor.pdf")
                                            }
                                        },
                                        onImportDocsToPdf = {
                                            openDocLauncher.launch(
                                                arrayOf(
                                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                    "text/plain",
                                                    "image/*"
                                                )
                                            )
                                        },
                                        onLockDocument = { doc, pw -> viewModel.protectPdf(doc, null, pw) },
                                        onMergePdfs = { items, outputName, destination, onDone ->
                                            viewModel.mergePdfDocuments(items, outputName, destination, onDone)
                                        }
                                    )

                                    else -> AboutTabScreen(
                                        settings = settings,
                                        onThemeModeChange = viewModel::setThemeMode,
                                        onDynamicColorChange = viewModel::setDynamicColor,
                                        onDefaultZoomChange = viewModel::setDefaultZoom,
                                        onOpenInReadingModeChange = viewModel::setOpenInReadingMode
                                    )
                                }
                            }
                        }
                    }
                }
            }

            composable<PdfEditorRoute> { backStackEntry ->
                val route: PdfEditorRoute = backStackEntry.toRoute()
                PdfEditorScreen(
                    filePath = route.filePath,
                    initialTool = route.initialTool,
                    defaultZoom = settings.defaultZoom,
                    initialReadingMode = settings.openInReadingMode,
                    pdfEngine = viewModel.pdfEngine,
                    savedSignatures = savedSignatures,
                    storageVolumes = storageVolumes,
                    externalTreeUri = settings.externalTreeUri,
                    externalTreeName = settings.externalTreeName,
                    onRequestStoragePermission = {
                        runCatching {
                            storagePermissionLauncher.launch(
                                viewModel.pdfEngine.createAllFilesAccessIntent()
                            )
                        }.onFailure {
                            viewModel.postMessage("Tidak dapat membuka pengaturan izin penyimpanan.")
                        }
                    },
                    onBack = { navController.popBackStack() },
                    onSaveNewSignature = viewModel::saveSignature,
                    onRunOcrOnPage = viewModel::runOcrOnPdfPage,
                    onExportPdfCopy = viewModel::exportToPdfCopy,
                    onConvertToDocx = viewModel::convertToDocx,
                    onConvertToTxt = viewModel::convertToTxt,
                    onExportImages = viewModel::exportToImages,
                    onDocumentsChanged = viewModel::refreshDocuments,
                    onShowMessage = viewModel::postMessage
                )
            }

            composable<WordDocsPreviewRoute> { backStackEntry ->
                val route: WordDocsPreviewRoute = backStackEntry.toRoute()
                val docItem = remember(route) {
                    PdfDocumentItem(
                        id = route.id,
                        name = route.name,
                        path = route.path,
                        sizeBytes = route.sizeBytes,
                        lastModified = route.lastModified,
                        pageCount = 1,
                        isEncrypted = false,
                        fileType = runCatching { DocFileType.valueOf(route.fileTypeName) }.getOrDefault(DocFileType.TXT),
                        uriString = route.uriString
                    )
                }
                WordDocsPreviewScreen(
                    document = docItem,
                    defaultZoom = settings.defaultZoom,
                    pdfEngine = viewModel.pdfEngine,
                    onBack = { navController.popBackStack() },
                    onConvertAndEditPdf = { doc ->
                        viewModel.convertWordDocsAndOpenPdf(doc) { pdfPath ->
                            navController.popBackStack()
                            navController.navigate(PdfEditorRoute(pdfPath, "preview"))
                        }
                    }
                )
            }

            composable<CameraScannerRoute> {
                CameraScannerScreen(
                    onBack = { navController.popBackStack() },
                    onExportPdf = { name, bitmaps ->
                        viewModel.createPdfFromScannedBitmaps(name, bitmaps) { savedPath ->
                            navController.popBackStack()
                            navController.navigate(PdfEditorRoute(savedPath, "view"))
                        }
                    },
                    onRunOcr = { bmp ->
                        viewModel.runOcrOnBitmap(bmp)
                    }
                )
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp)
            )
        }
    }

    if (showCreatePdfDialog) {
        CreatePdfDialog(
            onDismiss = { showCreatePdfDialog = false },
            onCreate = { fileName, title, body ->
                showCreatePdfDialog = false
                viewModel.createTextPdf(fileName, title, body) { createdPath ->
                    navController.navigate(PdfEditorRoute(createdPath, "view"))
                }
            }
        )
    }

    exportResult?.let { state ->
        ExportResultDialog(
            state = state,
            onDismiss = viewModel::clearExportResult
        )
    }

    ocrTextResult?.let { text ->
        OcrResultDialog(
            extractedText = text,
            aiResult = aiResult,
            onDismiss = viewModel::clearOcrResult,
            onSaveAsPdf = { editedText ->
                viewModel.clearOcrResult()
                viewModel.createTextPdf("OCR_${System.currentTimeMillis() / 1000}", "Hasil Pindai OCR", editedText) { path ->
                    navController.navigate(PdfEditorRoute(path, "view"))
                }
            },
            onRequestAiAnalysis = {
                viewModel.runAiAnalysis("Hasil OCR PDroidF", text, "Ringkas dan rapikan teks hasil pindaian OCR")
            }
        )
    }

    docPendingUnlockForOp?.let { (doc, op) ->
        PasswordPromptDialog(
            title = "Masukkan Password PDF",
            subtitle = "Dokumen ${doc.name} terenkripsi. Masukkan kata sandi untuk melanjutkan.",
            confirmLabel = "Lanjutkan",
            onDismiss = { docPendingUnlockForOp = null },
            onConfirm = { pw ->
                docPendingUnlockForOp = null
                when (op) {
                    "ocr" -> viewModel.runOcrOnPdfPage(doc, 0, pw)
                    "docx" -> viewModel.convertToDocx(doc, pw)
                    "txt" -> viewModel.convertToTxt(doc, pw)
                    "img_PNG" -> viewModel.exportToImages(doc, com.example.model.ImageExportFormat.PNG, pw)
                    "img_JPG" -> viewModel.exportToImages(doc, com.example.model.ImageExportFormat.JPG, pw)
                    "pdf" -> viewModel.exportToPdfCopy(doc, "${doc.name.substringBeforeLast('.')}_ekspor.pdf", pw)
                }
            }
        )
    }
}
