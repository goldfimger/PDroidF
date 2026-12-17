package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ImageExportFormat
import com.example.model.PdfDocumentItem
import com.example.ui.components.PasswordPromptDialog

private enum class ToolPickerAction {
    OPEN_EDITOR,
    OCR_PDF,
    CONVERT_DOCX,
    CONVERT_TXT,
    EXPORT_PNG,
    EXPORT_JPG,
    EXPORT_PDF,
    LOCK_PDF
}

@Composable
fun ToolsTabScreen(
    documents: List<PdfDocumentItem>,
    onOpenDocumentForEdit: (PdfDocumentItem) -> Unit,
    onOpenCameraScanner: () -> Unit,
    onPickImageForOcr: () -> Unit,
    onRunOcrOnDocument: (PdfDocumentItem) -> Unit,
    onConvertToDocx: (PdfDocumentItem) -> Unit,
    onConvertToTxt: (PdfDocumentItem) -> Unit,
    onExportImages: (PdfDocumentItem, ImageExportFormat) -> Unit,
    onExportPdfCopy: (PdfDocumentItem) -> Unit,
    onImportDocsToPdf: () -> Unit,
    onLockDocument: (PdfDocumentItem, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingAction by remember { mutableStateOf<ToolPickerAction?>(null) }
    var docForPasswordLock by remember { mutableStateOf<PdfDocumentItem?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        item {
            Text(
                text = "Alat PDF & Konverter",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Edit teks, tanda tangan digital, OCR, pindai kamera, dan konversi format.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SectionTitle("Editor PDF")
            ToolCard(
                title = "Editor PDF Terpadu",
                subtitle = "Satu ruang edit lengkap: edit teks, tambah gambar, tanda tangan digital, OCR, password & ekspor",
                icon = Icons.Rounded.EditNote,
                testTag = "tool_unified_editor",
                onClick = { pendingAction = ToolPickerAction.OPEN_EDITOR }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionTitle("Pindai & Pengenalan Teks (OCR)")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolCard(
                    title = "Pindai Dokumen (Kamera)",
                    subtitle = "Ambil foto dokumen multi-halaman lalu ekspor langsung ke PDF",
                    icon = Icons.Rounded.CameraAlt,
                    testTag = "tool_camera_scan",
                    onClick = onOpenCameraScanner
                )
                ToolCard(
                    title = "Pindai Teks OCR (Dari Gambar)",
                    subtitle = "Ekstrak teks dari foto atau tangkapan layar secara offline",
                    icon = Icons.Rounded.DocumentScanner,
                    testTag = "tool_ocr_image",
                    onClick = onPickImageForOcr
                )
                ToolCard(
                    title = "Pindai Teks OCR (Dari PDF)",
                    subtitle = "Kenali teks dari halaman PDF pindaian menjadi teks yang dapat disalin",
                    icon = Icons.Rounded.DocumentScanner,
                    testTag = "tool_ocr_pdf",
                    onClick = { pendingAction = ToolPickerAction.OCR_PDF }
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionTitle("Konversi & Ekspor Format")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolCard(
                    title = "Konversi PDF ke Word (.docx)",
                    subtitle = "Ubah dokumen PDF menjadi berkas Microsoft Word / Docs",
                    icon = Icons.Rounded.Description,
                    testTag = "tool_pdf_to_docx",
                    onClick = { pendingAction = ToolPickerAction.CONVERT_DOCX }
                )
                ToolCard(
                    title = "Konversi Word / Docs / Gambar ke PDF",
                    subtitle = "Pilih berkas .docx, .txt, atau gambar untuk diekspor menjadi PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    testTag = "tool_docs_to_pdf",
                    onClick = onImportDocsToPdf
                )
                ToolCard(
                    title = "Ekspor ke Dokumen Teks (.txt)",
                    subtitle = "Ekstrak seluruh teks PDF ke berkas teks polos",
                    icon = Icons.Rounded.Description,
                    testTag = "tool_pdf_to_txt",
                    onClick = { pendingAction = ToolPickerAction.CONVERT_TXT }
                )
                ToolCard(
                    title = "Ekspor PDF ke Gambar PNG",
                    subtitle = "Simpan setiap halaman PDF sebagai gambar PNG resolusi tinggi",
                    icon = Icons.Rounded.Image,
                    testTag = "tool_pdf_to_png",
                    onClick = { pendingAction = ToolPickerAction.EXPORT_PNG }
                )
                ToolCard(
                    title = "Ekspor PDF ke Gambar JPG",
                    subtitle = "Simpan setiap halaman PDF sebagai gambar JPEG ringan",
                    icon = Icons.Rounded.Image,
                    testTag = "tool_pdf_to_jpg",
                    onClick = { pendingAction = ToolPickerAction.EXPORT_JPG }
                )
                ToolCard(
                    title = "Ekspor Salinan PDF",
                    subtitle = "Ekspor & bagikan dokumen dalam format PDF standar",
                    icon = Icons.Rounded.PictureAsPdf,
                    testTag = "tool_export_pdf",
                    onClick = { pendingAction = ToolPickerAction.EXPORT_PDF }
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionTitle("Keamanan Dokumen")
            ToolCard(
                title = "Proteksi Password PDF",
                subtitle = "Enkripsi dokumen PDF dengan kata sandi AES/RC4",
                icon = Icons.Rounded.Lock,
                testTag = "tool_lock_pdf",
                onClick = { pendingAction = ToolPickerAction.LOCK_PDF }
            )
        }
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("Pilih Dokumen") },
            text = {
                if (documents.isEmpty()) {
                    Text("Belum ada dokumen di ruang kerja. Impor atau buat PDF di tab Dokumen terlebih dahulu.")
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(documents, key = { it.id }) { doc ->
                            ListItem(
                                headlineContent = { Text(doc.name) },
                                supportingContent = { Text("${doc.pageCount} halaman") },
                                leadingContent = {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                },
                                modifier = Modifier.padding(vertical = 2.dp),
                                trailingContent = {
                                    TextButton(onClick = {
                                        pendingAction = null
                                        when (action) {
                                            ToolPickerAction.OPEN_EDITOR -> onOpenDocumentForEdit(doc)
                                            ToolPickerAction.OCR_PDF -> onRunOcrOnDocument(doc)
                                            ToolPickerAction.CONVERT_DOCX -> onConvertToDocx(doc)
                                            ToolPickerAction.CONVERT_TXT -> onConvertToTxt(doc)
                                            ToolPickerAction.EXPORT_PNG -> onExportImages(doc, ImageExportFormat.PNG)
                                            ToolPickerAction.EXPORT_JPG -> onExportImages(doc, ImageExportFormat.JPG)
                                            ToolPickerAction.EXPORT_PDF -> onExportPdfCopy(doc)
                                            ToolPickerAction.LOCK_PDF -> docForPasswordLock = doc
                                        }
                                    }) {
                                        Text("Pilih")
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingAction = null }) { Text("Tutup") }
            }
        )
    }

    docForPasswordLock?.let { doc ->
        PasswordPromptDialog(
            title = "Atur Kata Sandi PDF",
            subtitle = "Masukkan kata sandi untuk melindungi ${doc.name}.",
            confirmLabel = "Kunci",
            onDismiss = { docForPasswordLock = null },
            onConfirm = { pw ->
                docForPasswordLock = null
                onLockDocument(doc, pw)
            }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
