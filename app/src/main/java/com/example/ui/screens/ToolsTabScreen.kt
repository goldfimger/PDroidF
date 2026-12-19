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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.engine.PdfEngine
import com.example.model.ImageExportFormat
import com.example.model.PdfDocumentItem
import com.example.model.SaveDestination
import com.example.model.StorageVolumeInfo
import com.example.ui.components.FileExplorerPickerDialog
import com.example.ui.components.MergePdfDialog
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
    pdfEngine: PdfEngine,
    storageVolumes: List<StorageVolumeInfo>,
    externalTreeUri: String?,
    externalTreeName: String?,
    onRequestStoragePermission: () -> Unit,
    onOpenSystemPickerForEdit: () -> Unit,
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
    onMergePdfs: (items: List<PdfDocumentItem>, outputName: String, destination: SaveDestination, onDone: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingAction by remember { mutableStateOf<ToolPickerAction?>(null) }
    var docForPasswordLock by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var isMerging by remember { mutableStateOf(false) }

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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolCard(
                    title = "Editor PDF Terpadu",
                    subtitle = "Satu ruang edit lengkap: edit teks, tambah gambar, tanda tangan digital, gabung PDF, Save As",
                    icon = Icons.Rounded.EditNote,
                    testTag = "tool_unified_editor",
                    onClick = { pendingAction = ToolPickerAction.OPEN_EDITOR }
                )
                ToolCard(
                    title = "Gabung PDF (Merge)",
                    subtitle = "Pilih beberapa file PDF dari berbagai folder, atur urutan, lalu gabungkan jadi satu",
                    icon = Icons.Rounded.MergeType,
                    testTag = "tool_merge_pdf",
                    onClick = { showMergeDialog = true }
                )
            }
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
        val pickerTitle = when (action) {
            ToolPickerAction.OPEN_EDITOR -> "Pilih Dokumen untuk Diedit"
            ToolPickerAction.OCR_PDF -> "Pilih PDF untuk OCR"
            ToolPickerAction.CONVERT_DOCX -> "Pilih PDF ke Word"
            ToolPickerAction.CONVERT_TXT -> "Pilih PDF ke Teks"
            ToolPickerAction.EXPORT_PNG -> "Pilih PDF ke PNG"
            ToolPickerAction.EXPORT_JPG -> "Pilih PDF ke JPG"
            ToolPickerAction.EXPORT_PDF -> "Pilih PDF untuk Diekspor"
            ToolPickerAction.LOCK_PDF -> "Pilih PDF untuk Dikunci"
        }
        val pickerSubtitle = if (action == ToolPickerAction.OPEN_EDITOR) {
            "Jelajahi folder untuk memilih PDF, Word, atau Docs"
        } else {
            "Jelajahi folder untuk memilih berkas PDF"
        }
        FileExplorerPickerDialog(
            title = pickerTitle,
            subtitle = pickerSubtitle,
            allowWordDocs = action == ToolPickerAction.OPEN_EDITOR,
            pdfEngine = pdfEngine,
            storageVolumes = storageVolumes,
            externalTreeUri = externalTreeUri,
            externalTreeName = externalTreeName,
            onRequestStoragePermission = onRequestStoragePermission,
            onOpenSystemPicker = {
                pendingAction = null
                onOpenSystemPickerForEdit()
            },
            onSelectDocument = { doc ->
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
            },
            onDismiss = { pendingAction = null }
        )
    }

    if (showMergeDialog) {
        MergePdfDialog(
            pdfEngine = pdfEngine,
            storageVolumes = storageVolumes,
            externalTreeUri = externalTreeUri,
            externalTreeName = externalTreeName,
            isMerging = isMerging,
            onRequestStoragePermission = onRequestStoragePermission,
            onOpenSystemPickerFallback = {
                showMergeDialog = false
                onOpenSystemPickerForEdit()
            },
            onDismiss = { if (!isMerging) showMergeDialog = false },
            onConfirmMerge = { items, outputName, destination ->
                isMerging = true
                onMergePdfs(items, outputName, destination) { success ->
                    isMerging = false
                    if (success) {
                        showMergeDialog = false
                    }
                }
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
