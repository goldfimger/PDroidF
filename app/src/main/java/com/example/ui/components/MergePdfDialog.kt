package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.PdfEngine
import com.example.model.PdfDocumentItem
import com.example.model.SaveDestination
import com.example.model.StorageVolumeInfo
import com.example.util.formatFileSize
import java.io.File

@Composable
fun MergePdfDialog(
    pdfEngine: PdfEngine,
    storageVolumes: List<StorageVolumeInfo>,
    externalTreeUri: String?,
    externalTreeName: String?,
    isMerging: Boolean,
    onRequestStoragePermission: () -> Unit,
    onOpenSystemPickerFallback: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmMerge: (items: List<PdfDocumentItem>, outputName: String, destination: SaveDestination) -> Unit
) {
    val selectedDocs = remember { mutableStateListOf<PdfDocumentItem>() }
    var showFilePicker by remember { mutableStateOf(false) }
    var outputName by remember { mutableStateOf("Gabungan_PDF") }
    var destination by remember { mutableStateOf(SaveDestination.ORIGINAL_FOLDER) }

    val firstFile = selectedDocs.firstOrNull()?.let { File(it.path) }
    val previewFolder = remember(firstFile, destination) {
        if (firstFile != null) {
            pdfEngine.formatDisplayFolder(pdfEngine.resolveSaveDirectory(firstFile, destination))
        } else {
            when (destination) {
                SaveDestination.ORIGINAL_FOLDER -> "Folder asal PDF pertama"
                SaveDestination.WORKSPACE -> pdfEngine.formatDisplayFolder(pdfEngine.documentsDir)
                SaveDestination.EXPORTS -> pdfEngine.formatDisplayFolder(pdfEngine.exportsDir)
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isMerging) onDismiss() },
        icon = { Icon(Icons.Rounded.MergeType, contentDescription = null) },
        title = { Text("Gabung PDF (Merge)") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { showFilePicker = true },
                    enabled = !isMerging,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("merge_add_pdf_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah PDF dari File Explorer")
                }

                if (selectedDocs.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pilih minimal 2 file PDF untuk digabungkan menjadi satu dokumen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = selectedDocs,
                            key = { idx, item -> "${idx}_${item.id}" }
                        ) { index, doc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${doc.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatFileSize(doc.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                val moved = selectedDocs.removeAt(index)
                                                selectedDocs.add(index - 1, moved)
                                            }
                                        },
                                        enabled = index > 0 && !isMerging
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowUpward,
                                            contentDescription = "Naikkan urutan",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index < selectedDocs.lastIndex) {
                                                val moved = selectedDocs.removeAt(index)
                                                selectedDocs.add(index + 1, moved)
                                            }
                                        },
                                        enabled = index < selectedDocs.lastIndex && !isMerging
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowDownward,
                                            contentDescription = "Turunkan urutan",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { selectedDocs.removeAt(index) },
                                        enabled = !isMerging
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Hapus dari daftar",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    label = { Text("Nama Hasil Gabungan") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    enabled = !isMerging,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("merge_output_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Lokasi Penyimpanan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SaveDestination.entries.forEach { dest ->
                            FilterChip(
                                selected = destination == dest,
                                onClick = { destination = dest },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Text(
                        text = "Disimpan di: $previewFolder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmMerge(
                        selectedDocs.toList(),
                        outputName.trim().ifBlank { "Gabungan_PDF" },
                        destination
                    )
                },
                enabled = selectedDocs.size >= 2 && outputName.isNotBlank() && !isMerging,
                modifier = Modifier.testTag("merge_confirm_button")
            ) {
                Text(if (isMerging) "Menggabungkan..." else "Gabungkan (${selectedDocs.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isMerging) {
                Text("Batal")
            }
        }
    )

    if (showFilePicker) {
        FileExplorerPickerDialog(
            title = "Tambah PDF untuk Digabungkan",
            subtitle = "Pilih satu file PDF (bisa tambah lagi setelah ini)",
            allowWordDocs = false,
            pdfEngine = pdfEngine,
            storageVolumes = storageVolumes,
            externalTreeUri = externalTreeUri,
            externalTreeName = externalTreeName,
            onRequestStoragePermission = onRequestStoragePermission,
            onOpenSystemPicker = {
                showFilePicker = false
                onOpenSystemPickerFallback()
            },
            onSelectDocument = { doc ->
                val wasEmpty = selectedDocs.isEmpty()
                selectedDocs.add(doc)
                if (wasEmpty) {
                    outputName = "${doc.name.substringBeforeLast('.')}_gabung"
                }
                showFilePicker = false
            },
            onDismiss = { showFilePicker = false }
        )
    }
}
