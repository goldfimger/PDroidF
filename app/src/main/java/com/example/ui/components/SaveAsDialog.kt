package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DocsVersionOption
import com.example.model.PdfVersionOption
import com.example.model.SaveDestination
import com.example.model.SaveFormatCategory
import com.example.model.WordVersionOption

data class SaveAsRequest(
    val fileName: String,
    val category: SaveFormatCategory,
    val pdfVersion: PdfVersionOption,
    val wordVersion: WordVersionOption,
    val docsVersion: DocsVersionOption,
    val destination: SaveDestination
) {
    val activeExtension: String
        get() = when (category) {
            SaveFormatCategory.PDF -> pdfVersion.extension
            SaveFormatCategory.WORD -> wordVersion.extension
            SaveFormatCategory.DOCS -> docsVersion.extension
        }

    val activeVersionLabel: String
        get() = when (category) {
            SaveFormatCategory.PDF -> pdfVersion.label
            SaveFormatCategory.WORD -> wordVersion.label
            SaveFormatCategory.DOCS -> docsVersion.label
        }

    val activeMimeType: String
        get() = when (category) {
            SaveFormatCategory.PDF -> pdfVersion.mimeType
            SaveFormatCategory.WORD -> wordVersion.mimeType
            SaveFormatCategory.DOCS -> docsVersion.mimeType
        }
}

@Composable
fun SaveAsDialog(
    defaultBaseName: String,
    folderPreview: (SaveDestination) -> String = { it.label },
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (SaveAsRequest) -> Unit
) {
    var baseName by remember(defaultBaseName) { mutableStateOf(defaultBaseName) }
    var category by remember { mutableStateOf(SaveFormatCategory.PDF) }
    var pdfVersion by remember { mutableStateOf(PdfVersionOption.V1_7) }
    var wordVersion by remember { mutableStateOf(WordVersionOption.WORD_365) }
    var docsVersion by remember { mutableStateOf(DocsVersionOption.DOCS_HTML) }
    var destination by remember { mutableStateOf(SaveDestination.ORIGINAL_FOLDER) }

    val activeExt = when (category) {
        SaveFormatCategory.PDF -> pdfVersion.extension
        SaveFormatCategory.WORD -> wordVersion.extension
        SaveFormatCategory.DOCS -> docsVersion.extension
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(Icons.Rounded.SaveAs, contentDescription = null) },
        title = { Text("Simpan Sebagai (Save As)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = baseName,
                    onValueChange = { baseName = it },
                    label = { Text("Nama Berkas") },
                    suffix = { Text(".$activeExt") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_as_filename_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Format Dokumen",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SaveFormatCategory.entries.forEach { fmt ->
                            val icon = when (fmt) {
                                SaveFormatCategory.PDF -> Icons.Rounded.PictureAsPdf
                                SaveFormatCategory.WORD -> Icons.Rounded.Description
                                SaveFormatCategory.DOCS -> Icons.Rounded.Article
                            }
                            FilterChip(
                                selected = category == fmt,
                                onClick = { category = fmt },
                                label = { Text(fmt.label) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_as_format_${fmt.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Pilih Versi ${category.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    when (category) {
                        SaveFormatCategory.PDF -> {
                            PdfVersionOption.entries.forEach { opt ->
                                VersionRadioRow(
                                    title = opt.label,
                                    subtitle = opt.detail,
                                    selected = pdfVersion == opt,
                                    onClick = { pdfVersion = opt }
                                )
                            }
                        }
                        SaveFormatCategory.WORD -> {
                            WordVersionOption.entries.forEach { opt ->
                                VersionRadioRow(
                                    title = opt.label,
                                    subtitle = opt.detail,
                                    selected = wordVersion == opt,
                                    onClick = { wordVersion = opt }
                                )
                            }
                        }
                        SaveFormatCategory.DOCS -> {
                            DocsVersionOption.entries.forEach { opt ->
                                VersionRadioRow(
                                    title = opt.label,
                                    subtitle = opt.detail,
                                    selected = docsVersion == opt,
                                    onClick = { docsVersion = opt }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Lokasi Penyimpanan",
                        style = MaterialTheme.typography.labelLarge,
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
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_as_dest_${dest.name.lowercase()}")
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Disimpan di: ${folderPreview(destination)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        SaveAsRequest(
                            fileName = baseName.trim().ifBlank { defaultBaseName },
                            category = category,
                            pdfVersion = pdfVersion,
                            wordVersion = wordVersion,
                            docsVersion = docsVersion,
                            destination = destination
                        )
                    )
                },
                enabled = !isSaving && baseName.isNotBlank(),
                modifier = Modifier.testTag("save_as_confirm_button")
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun VersionRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
