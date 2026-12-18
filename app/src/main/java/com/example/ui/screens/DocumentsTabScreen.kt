package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DocFileType
import com.example.model.ExplorerEntry
import com.example.model.ExplorerFilter
import com.example.model.ExplorerRoot
import com.example.model.PdfDocumentItem
import com.example.model.SortOption
import com.example.model.StorageVolumeInfo
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DocumentInfoDialog
import com.example.ui.components.PasswordPromptDialog
import com.example.ui.components.RenameDocumentDialog

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DocumentsTabScreen(
    entries: List<ExplorerEntry>,
    explorerRoot: ExplorerRoot,
    explorerFilter: ExplorerFilter,
    explorerStack: List<Pair<String, String>>,
    storageVolumes: List<StorageVolumeInfo>,
    externalTreeName: String?,
    needsStoragePermission: Boolean,
    searchQuery: String,
    sortOption: SortOption,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit,
    onExplorerRootChange: (ExplorerRoot) -> Unit,
    onExplorerFilterChange: (ExplorerFilter) -> Unit,
    onRequestStoragePermission: () -> Unit,
    onRefreshExplorer: () -> Unit,
    onEnterFolder: (ExplorerEntry) -> Unit,
    onNavigateUpFolder: () -> Unit,
    onOpenDocumentPreview: (PdfDocumentItem) -> Unit,
    onConvertWordDocsToPdf: (PdfDocumentItem) -> Unit,
    onImportClick: () -> Unit,
    onCreatePdfClick: () -> Unit,
    onScanCameraClick: () -> Unit,
    onRenameDocument: (PdfDocumentItem, String) -> Unit,
    onDeleteDocument: (PdfDocumentItem) -> Unit,
    onLockDocument: (PdfDocumentItem, String) -> Unit,
    onUnlockDocument: (PdfDocumentItem, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var contextDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var renameDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var deleteDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var infoDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var lockDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var unlockDoc by remember { mutableStateOf<PdfDocumentItem?>(null) }

    BackHandler(enabled = explorerStack.isNotEmpty()) {
        onNavigateUpFolder()
    }

    val listState = rememberLazyListState()
    LaunchedEffect(explorerRoot, explorerStack.size) {
        if (listState.firstVisibleItemIndex != 0) {
            listState.scrollToItem(0)
        }
    }

    val externalVolLabel = externalTreeName
        ?: storageVolumes.firstOrNull { it.isRemovable }?.label
        ?: "Eksternal / SD"

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))

        // Top Search + Scan Button (No banner)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Cari PDF, Word, Docs...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("explorer_search_input")
            )

            FilledTonalButton(
                onClick = onScanCameraClick,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier.testTag("quick_scan_button")
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = "Pindai dokumen", modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pindai", maxLines = 1)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Storage Volume Selector: Internal, Eksternal, PDroidF, Ekspor
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilterChip(
                    selected = explorerRoot == ExplorerRoot.INTERNAL,
                    onClick = { onExplorerRootChange(ExplorerRoot.INTERNAL) },
                    label = { Text("Internal") },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("root_internal_chip")
                )
            }
            item {
                FilterChip(
                    selected = explorerRoot == ExplorerRoot.EXTERNAL,
                    onClick = { onExplorerRootChange(ExplorerRoot.EXTERNAL) },
                    label = { Text(externalVolLabel) },
                    leadingIcon = { Icon(Icons.Rounded.SdCard, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("root_external_chip")
                )
            }
            item {
                FilterChip(
                    selected = explorerRoot == ExplorerRoot.WORKSPACE,
                    onClick = { onExplorerRootChange(ExplorerRoot.WORKSPACE) },
                    label = { Text("PDroidF") },
                    leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("root_workspace_chip")
                )
            }
            item {
                FilterChip(
                    selected = explorerRoot == ExplorerRoot.EXPORTS,
                    onClick = { onExplorerRootChange(ExplorerRoot.EXPORTS) },
                    label = { Text("Ekspor") },
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("root_exports_chip")
                )
            }
            item {
                IconButton(
                    onClick = onImportClick,
                    modifier = Modifier.testTag("import_doc_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "Impor berkas")
                }
            }
            item {
                IconButton(
                    onClick = onCreatePdfClick,
                    modifier = Modifier.testTag("create_pdf_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat PDF baru")
                }
            }
            item {
                IconButton(
                    onClick = onRefreshExplorer,
                    modifier = Modifier.testTag("refresh_explorer_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan daftar file")
                }
            }
        }

        // Document-type Filter Chips (PDF, Word, Docs) + Sort
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(ExplorerFilter.entries) { filter ->
                FilterChip(
                    selected = explorerFilter == filter,
                    onClick = { onExplorerFilterChange(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
            }
            item {
                val nextSort = when (sortOption) {
                    SortOption.DATE_DESC -> SortOption.NAME_ASC
                    SortOption.NAME_ASC -> SortOption.SIZE_DESC
                    SortOption.SIZE_DESC -> SortOption.DATE_DESC
                }
                FilterChip(
                    selected = false,
                    onClick = { onSortOptionChange(nextSort) },
                    label = { Text(sortOption.label) },
                    leadingIcon = { Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        // Direct All-Files-Access prompt (opens System toggle; never forces creating a new folder)
        if (needsStoragePermission && (explorerRoot == ExplorerRoot.INTERNAL || explorerRoot == ExplorerRoot.EXTERNAL)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Aktifkan izin akses penyimpanan agar seluruh folder & file PDF, Word, dan Docs tampil langsung",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onRequestStoragePermission,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("grant_storage_access_button")
                    ) {
                        Text("Izinkan Storage", maxLines = 1)
                    }
                }
            }
        }

        // Subfolder Back/Breadcrumb bar
        if (explorerStack.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable(onClick = onNavigateUpFolder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Naik folder", modifier = Modifier.size(18.dp))
                    Text(
                        text = ".. / " + explorerStack.joinToString(" / ") { it.first },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Tidak ada PDF, Word, atau Docs di folder ini",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Hanya berkas PDF, Word (.docx/.doc), dan Docs (.txt/.rtf) yang ditampilkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val onContextOpen = remember { { doc: PdfDocumentItem -> contextDoc = doc } }
            ExplorerFileList(
                entries = entries,
                listState = listState,
                onEnterFolder = onEnterFolder,
                onOpenDocumentPreview = onOpenDocumentPreview,
                onOpenMenu = onContextOpen,
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Long-press context menu: Hapus, Rename, Info
    contextDoc?.let { doc ->
        ModalBottomSheet(
            onDismissRequest = { contextDoc = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = doc.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                ListItem(
                    headlineContent = { Text("Preview Dokumen") },
                    leadingContent = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                    modifier = Modifier
                        .combinedClickable(onClick = {
                            contextDoc = null
                            onOpenDocumentPreview(doc)
                        })
                        .testTag("menu_open_doc")
                )
                if (doc.fileType != DocFileType.PDF) {
                    ListItem(
                        headlineContent = { Text("Konversi & Edit sebagai PDF") },
                        leadingContent = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            contextDoc = null
                            onConvertWordDocsToPdf(doc)
                        })
                    )
                }
                ListItem(
                    headlineContent = { Text("Rename") },
                    supportingContent = { Text("Ubah nama berkas") },
                    leadingContent = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                    modifier = Modifier
                        .combinedClickable(onClick = {
                            contextDoc = null
                            renameDoc = doc
                        })
                        .testTag("menu_rename_doc")
                )
                ListItem(
                    headlineContent = { Text("Info") },
                    supportingContent = { Text("Ukuran, tipe, dan detail berkas") },
                    leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    modifier = Modifier
                        .combinedClickable(onClick = {
                            contextDoc = null
                            infoDoc = doc
                        })
                        .testTag("menu_info_doc")
                )
                if (doc.fileType == DocFileType.PDF && doc.uriString == null) {
                    ListItem(
                        headlineContent = {
                            Text(if (doc.isEncrypted) "Hapus Kata Sandi" else "Kunci dengan Password")
                        },
                        leadingContent = {
                            Icon(
                                if (doc.isEncrypted) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null
                            )
                        },
                        modifier = Modifier
                            .combinedClickable(onClick = {
                                contextDoc = null
                                if (doc.isEncrypted) unlockDoc = doc else lockDoc = doc
                            })
                    )
                }
                ListItem(
                    headlineContent = {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    },
                    supportingContent = { Text("Hapus berkas dari penyimpanan") },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    modifier = Modifier
                        .combinedClickable(onClick = {
                            contextDoc = null
                            deleteDoc = doc
                        })
                        .testTag("menu_delete_doc")
                )
            }
        }
    }

    renameDoc?.let { doc ->
        RenameDocumentDialog(
            document = doc,
            onDismiss = { renameDoc = null },
            onConfirm = { newName ->
                renameDoc = null
                onRenameDocument(doc, newName)
            }
        )
    }

    deleteDoc?.let { doc ->
        DeleteConfirmDialog(
            document = doc,
            onDismiss = { deleteDoc = null },
            onConfirm = {
                deleteDoc = null
                onDeleteDocument(doc)
            }
        )
    }

    infoDoc?.let { doc ->
        DocumentInfoDialog(
            document = doc,
            onDismiss = { infoDoc = null }
        )
    }

    lockDoc?.let { doc ->
        PasswordPromptDialog(
            title = "Kunci PDF dengan Password",
            subtitle = "Masukkan kata sandi baru untuk mengenkripsi ${doc.name}.",
            confirmLabel = "Kunci",
            onDismiss = { lockDoc = null },
            onConfirm = { pw ->
                lockDoc = null
                onLockDocument(doc, pw)
            }
        )
    }

    unlockDoc?.let { doc ->
        PasswordPromptDialog(
            title = "Hapus Password PDF",
            subtitle = "Masukkan kata sandi saat ini untuk membuka kunci ${doc.name}.",
            confirmLabel = "Buka Kunci",
            onDismiss = { unlockDoc = null },
            onConfirm = { pw ->
                unlockDoc = null
                onUnlockDocument(doc, pw)
            }
        )
    }
}

@Immutable
private data class ExplorerRowStyle(
    val badgeShape: Shape,
    val titleStyle: TextStyle,
    val subtitleStyle: TextStyle,
    val titleColor: Color,
    val subtitleColor: Color,
    val dividerColor: Color,
    val folderBadge: Color,
    val folderTint: Color,
    val pdfBadge: Color,
    val pdfTint: Color,
    val wordBadge: Color,
    val wordTint: Color,
    val docsBadge: Color,
    val docsTint: Color,
    val lockBadge: Color,
    val lockTint: Color,
    val moreTint: Color
)

@Immutable
private class ExplorerRowPainters(
    val folder: Painter,
    val pdf: Painter,
    val word: Painter,
    val docs: Painter,
    val lock: Painter,
    val more: Painter
)

@Composable
private fun ExplorerFileList(
    entries: List<ExplorerEntry>,
    listState: LazyListState,
    onEnterFolder: (ExplorerEntry) -> Unit,
    onOpenDocumentPreview: (PdfDocumentItem) -> Unit,
    onOpenMenu: (PdfDocumentItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val badgeShape = remember { RoundedCornerShape(12.dp) }
    val rowStyle = remember(cs, ty) {
        ExplorerRowStyle(
            badgeShape = badgeShape,
            titleStyle = ty.titleMedium,
            subtitleStyle = ty.bodySmall,
            titleColor = cs.onSurface,
            subtitleColor = cs.onSurfaceVariant,
            dividerColor = cs.outlineVariant.copy(alpha = 0.45f),
            folderBadge = cs.primaryContainer,
            folderTint = cs.onPrimaryContainer,
            pdfBadge = cs.errorContainer,
            pdfTint = cs.onErrorContainer,
            wordBadge = cs.primaryContainer,
            wordTint = cs.onPrimaryContainer,
            docsBadge = cs.secondaryContainer,
            docsTint = cs.onSecondaryContainer,
            lockBadge = cs.tertiaryContainer,
            lockTint = cs.onTertiaryContainer,
            moreTint = cs.onSurfaceVariant
        )
    }

    val folderPainter = rememberVectorPainter(Icons.Rounded.Folder)
    val pdfPainter = rememberVectorPainter(Icons.Rounded.PictureAsPdf)
    val wordPainter = rememberVectorPainter(Icons.Rounded.Article)
    val docsPainter = rememberVectorPainter(Icons.Rounded.Description)
    val lockPainter = rememberVectorPainter(Icons.Rounded.Lock)
    val morePainter = rememberVectorPainter(Icons.Rounded.MoreVert)
    val painters = remember(folderPainter, pdfPainter, wordPainter, docsPainter, lockPainter, morePainter) {
        ExplorerRowPainters(folderPainter, pdfPainter, wordPainter, docsPainter, lockPainter, morePainter)
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(
            items = entries,
            key = { it.id },
            contentType = { if (it.isDirectory) "dir" else "doc" }
        ) { entry ->
            if (entry.isDirectory) {
                ExplorerDirectoryRow(
                    entry = entry,
                    style = rowStyle,
                    iconPainter = painters.folder,
                    onEnterFolder = onEnterFolder
                )
            } else {
                val doc = entry.documentItem ?: return@items
                ExplorerDocumentRow(
                    doc = doc,
                    subtitle = entry.subtitle,
                    style = rowStyle,
                    painters = painters,
                    onOpenDocumentPreview = onOpenDocumentPreview,
                    onOpenMenu = onOpenMenu
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = rowStyle.dividerColor,
                modifier = Modifier.padding(start = 72.dp, end = 16.dp)
            )
        }
    }
}

@Composable
private fun ExplorerDirectoryRow(
    entry: ExplorerEntry,
    style: ExplorerRowStyle,
    iconPainter: Painter,
    onEnterFolder: (ExplorerEntry) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .clickable(onClick = { onEnterFolder(entry) })
            .padding(horizontal = 16.dp)
            .testTag("folder_card_${entry.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(style.folderBadge, style.badgeShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = style.folderTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = style.titleStyle,
                color = style.titleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.subtitle.ifEmpty { "Folder" },
                style = style.subtitleStyle,
                color = style.subtitleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerDocumentRow(
    doc: PdfDocumentItem,
    subtitle: String,
    style: ExplorerRowStyle,
    painters: ExplorerRowPainters,
    onOpenDocumentPreview: (PdfDocumentItem) -> Unit,
    onOpenMenu: (PdfDocumentItem) -> Unit
) {
    val iconPainter: Painter
    val badgeColor: Color
    val iconTint: Color
    when {
        doc.isEncrypted -> {
            iconPainter = painters.lock
            badgeColor = style.lockBadge
            iconTint = style.lockTint
        }
        doc.fileType == DocFileType.PDF -> {
            iconPainter = painters.pdf
            badgeColor = style.pdfBadge
            iconTint = style.pdfTint
        }
        doc.fileType == DocFileType.DOCX -> {
            iconPainter = painters.word
            badgeColor = style.wordBadge
            iconTint = style.wordTint
        }
        else -> {
            iconPainter = painters.docs
            badgeColor = style.docsBadge
            iconTint = style.docsTint
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .combinedClickable(
                onClick = { onOpenDocumentPreview(doc) },
                onLongClick = { onOpenMenu(doc) }
            )
            .padding(start = 16.dp, end = 4.dp)
            .testTag("doc_card_${doc.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(badgeColor, style.badgeShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = doc.name,
                style = style.titleStyle,
                color = style.titleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = style.subtitleStyle,
                color = style.subtitleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(
                    interactionSource = null,
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Button,
                    onClick = { onOpenMenu(doc) }
                )
                .testTag("doc_more_${doc.name}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painters.more,
                contentDescription = "Menu berkas ${doc.name}",
                tint = style.moreTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
