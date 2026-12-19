package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.PdfEngine
import com.example.model.DocFileType
import com.example.model.ExplorerEntry
import com.example.model.ExplorerFilter
import com.example.model.ExplorerRoot
import com.example.model.PdfDocumentItem
import com.example.model.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FileExplorerPickerDialog(
    title: String,
    subtitle: String,
    allowWordDocs: Boolean,
    pdfEngine: PdfEngine,
    storageVolumes: List<StorageVolumeInfo>,
    externalTreeUri: String?,
    externalTreeName: String?,
    onRequestStoragePermission: () -> Unit,
    onOpenSystemPicker: () -> Unit,
    onSelectDocument: (PdfDocumentItem) -> Unit,
    onDismiss: () -> Unit
) {
    var root by remember { mutableStateOf(ExplorerRoot.INTERNAL) }
    var stack by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var filter by remember(allowWordDocs) {
        mutableStateOf(if (allowWordDocs) ExplorerFilter.ALL else ExplorerFilter.PDF)
    }
    var searchQuery by remember { mutableStateOf("") }
    var rawEntries by remember { mutableStateOf<List<ExplorerEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var needsPermission by remember { mutableStateOf(!pdfEngine.hasAllFilesAccess()) }

    val externalLabel = externalTreeName
        ?: storageVolumes.firstOrNull { it.isRemovable }?.label
        ?: "Eksternal / SD"

    LaunchedEffect(root, stack, refreshTrigger) {
        isLoading = true
        val hasAccess = pdfEngine.hasAllFilesAccess()
        val loaded = when (root) {
            ExplorerRoot.WORKSPACE -> {
                needsPermission = false
                val dir = stack.lastOrNull()?.let { File(it.second) } ?: pdfEngine.documentsDir
                pdfEngine.listExplorerEntries(dir)
            }
            ExplorerRoot.EXPORTS -> {
                needsPermission = false
                val dir = stack.lastOrNull()?.let { File(it.second) } ?: pdfEngine.exportsDir
                pdfEngine.listExplorerEntries(dir)
            }
            ExplorerRoot.INTERNAL -> {
                needsPermission = !hasAccess
                val primaryDir = storageVolumes.firstOrNull { it.isPrimary }?.directoryPath?.let { File(it) }
                val targetDir = stack.lastOrNull()?.let { File(it.second) }
                if (targetDir != null) {
                    pdfEngine.listDirectDirectoryEntries(targetDir)
                } else {
                    pdfEngine.listInternalRootWithQuickDocs(primaryDir)
                }
            }
            ExplorerRoot.EXTERNAL -> {
                val extDir = storageVolumes.firstOrNull { it.isRemovable }?.directoryPath
                if (hasAccess && extDir != null) {
                    needsPermission = false
                    val targetDir = stack.lastOrNull()?.let { File(it.second) } ?: File(extDir)
                    pdfEngine.listDirectDirectoryEntries(targetDir)
                } else if (externalTreeUri != null) {
                    needsPermission = false
                    val parentDocId = stack.lastOrNull()?.second
                    runCatching {
                        pdfEngine.listSafTreeEntries(Uri.parse(externalTreeUri), parentDocId)
                    }.getOrElse {
                        needsPermission = !hasAccess
                        emptyList()
                    }
                } else {
                    needsPermission = !hasAccess
                    val targetDir = stack.lastOrNull()?.let { File(it.second) } ?: extDir?.let { File(it) }
                    if (targetDir != null) {
                        pdfEngine.listDirectDirectoryEntries(targetDir)
                    } else {
                        emptyList()
                    }
                }
            }
        }
        rawEntries = loaded
        isLoading = false
    }

    val visibleEntries = remember(rawEntries, searchQuery, filter, allowWordDocs) {
        val byQuery = if (searchQuery.isBlank()) {
            rawEntries
        } else {
            val q = searchQuery.trim()
            rawEntries.filter { it.name.contains(q, ignoreCase = true) }
        }
        val byType = byQuery.filter { entry ->
            if (entry.isDirectory) return@filter true
            val type = entry.documentItem?.fileType ?: return@filter false
            if (!allowWordDocs && type != DocFileType.PDF) return@filter false
            when (filter) {
                ExplorerFilter.ALL -> type == DocFileType.PDF || type == DocFileType.DOCX || type == DocFileType.TXT
                ExplorerFilter.PDF -> type == DocFileType.PDF
                ExplorerFilter.WORD -> type == DocFileType.DOCX
                ExplorerFilter.DOCS -> type == DocFileType.TXT || type == DocFileType.DOCX
            }
        }
        val dirs = byType.filter { it.isDirectory }.sortedBy { it.name.lowercase() }
        val files = byType.filter { !it.isDirectory }.sortedByDescending { it.lastModified }
        dirs + files
    }

    val breadcrumbText = remember(root, stack, externalLabel) {
        val base = when (root) {
            ExplorerRoot.INTERNAL -> "Internal"
            ExplorerRoot.EXTERNAL -> externalLabel
            ExplorerRoot.WORKSPACE -> "PDroidF"
            ExplorerRoot.EXPORTS -> "Ekspor"
        }
        if (stack.isEmpty()) base else "$base / ${stack.joinToString(" / ") { it.first }}"
    }

    val folderPainter = rememberVectorPainter(Icons.Rounded.Folder)
    val pdfPainter = rememberVectorPainter(Icons.Rounded.PictureAsPdf)
    val docxPainter = rememberVectorPainter(Icons.Rounded.Description)
    val txtPainter = rememberVectorPainter(Icons.Rounded.Article)
    val lockPainter = rememberVectorPainter(Icons.Rounded.Lock)

    Dialog(
        onDismissRequest = {
            if (stack.isNotEmpty()) {
                stack = stack.dropLast(1)
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .testTag("tools_file_explorer_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("picker_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nama file atau folder...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("picker_search_input")
                    )

                    Spacer(Modifier.height(6.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = root == ExplorerRoot.INTERNAL,
                                onClick = { root = ExplorerRoot.INTERNAL; stack = emptyList() },
                                label = { Text("Internal") },
                                leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = root == ExplorerRoot.EXTERNAL,
                                onClick = { root = ExplorerRoot.EXTERNAL; stack = emptyList() },
                                label = { Text(externalLabel) },
                                leadingIcon = { Icon(Icons.Rounded.SdCard, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = root == ExplorerRoot.WORKSPACE,
                                onClick = { root = ExplorerRoot.WORKSPACE; stack = emptyList() },
                                label = { Text("PDroidF") },
                                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = root == ExplorerRoot.EXPORTS,
                                onClick = { root = ExplorerRoot.EXPORTS; stack = emptyList() },
                                label = { Text("Ekspor") },
                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }

                    if (allowWordDocs) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ExplorerFilter.entries) { item ->
                                FilterChip(
                                    selected = filter == item,
                                    onClick = { filter = item },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }

                    // Breadcrumb + Up + Refresh
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (stack.isNotEmpty()) {
                            IconButton(onClick = { stack = stack.dropLast(1) }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Folder sebelumnya")
                            }
                        }
                        Text(
                            text = breadcrumbText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = if (stack.isEmpty()) 4.dp else 0.dp)
                        )
                        IconButton(onClick = { refreshTrigger++ }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan")
                        }
                    }

                    if (needsPermission && (root == ExplorerRoot.INTERNAL || root == ExplorerRoot.EXTERNAL)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Izinkan akses semua file agar seluruh folder terlihat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = onRequestStoragePermission,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Izinkan")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                // File list
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        visibleEntries.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Tidak ada berkas yang cocok di folder ini.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        else -> {
                            val dirIconBg = MaterialTheme.colorScheme.secondaryContainer
                            val dirIconTint = MaterialTheme.colorScheme.onSecondaryContainer
                            val pdfIconBg = MaterialTheme.colorScheme.primaryContainer
                            val pdfIconTint = MaterialTheme.colorScheme.onPrimaryContainer
                            val docIconBg = MaterialTheme.colorScheme.tertiaryContainer
                            val docIconTint = MaterialTheme.colorScheme.onTertiaryContainer
                            val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(
                                    items = visibleEntries,
                                    key = { it.id },
                                    contentType = { if (it.isDirectory) "dir" else "file" }
                                ) { entry ->
                                    val doc = entry.documentItem
                                    val iconBg = when {
                                        entry.isDirectory -> dirIconBg
                                        doc?.fileType == DocFileType.PDF -> pdfIconBg
                                        else -> docIconBg
                                    }
                                    val iconTint = when {
                                        entry.isDirectory -> dirIconTint
                                        doc?.fileType == DocFileType.PDF -> pdfIconTint
                                        else -> docIconTint
                                    }
                                    val painter = when {
                                        entry.isDirectory -> folderPainter
                                        doc?.fileType == DocFileType.PDF -> pdfPainter
                                        doc?.fileType == DocFileType.DOCX -> docxPainter
                                        else -> txtPainter
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .clickable {
                                                if (entry.isDirectory) {
                                                    stack = stack + (entry.name to entry.path)
                                                } else if (doc != null) {
                                                    onSelectDocument(doc)
                                                }
                                            }
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(iconBg, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painter,
                                                contentDescription = null,
                                                tint = iconTint,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = entry.subtitle.ifBlank { if (entry.isDirectory) "Folder" else "Dokumen" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (doc?.isEncrypted == true) {
                                            Icon(
                                                painter = lockPainter,
                                                contentDescription = "Terkunci",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .padding(start = 8.dp)
                                                    .size(18.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = dividerColor,
                                        modifier = Modifier.padding(start = 68.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                // Bottom action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onOpenSystemPicker,
                        modifier = Modifier.testTag("picker_system_fallback")
                    ) {
                        Icon(
                            Icons.Rounded.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih dari Sistem")
                    }
                    Button(onClick = onDismiss) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}
