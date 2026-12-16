package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max

private data class StrokeSegment(
    val points: List<Offset>,
    val color: Color,
    val widthPx: Float
)

@Composable
fun SignaturePadDialog(
    initialSignerName: String = "Goldfimger",
    onDismiss: () -> Unit,
    onConfirmSignature: (signerName: String, bitmap: Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<StrokeSegment>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }
    var selectedColor by remember { mutableStateOf(Color(0xFF111827)) }
    var strokeWidth by remember { mutableFloatStateOf(7f) }
    var signerName by remember { mutableStateOf(initialSignerName) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 300)) }
    var strokeTrigger by remember { mutableIntStateOf(0) }

    val inkColors = listOf(
        "Hitam" to Color(0xFF111827),
        "Biru" to Color(0xFF1D4ED8),
        "Merah" to Color(0xFFD12920)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Buat Tanda Tangan Digital", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = signerName,
                    onValueChange = { signerName = it },
                    label = { Text("Nama Penanda Tangan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    inkColors.forEach { (label, color) ->
                        FilterChip(
                            selected = selectedColor == color,
                            onClick = { selectedColor = color },
                            label = { Text(label) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                            }
                        )
                    }
                }

                Column {
                    Text(
                        text = "Ketebalan Pena: ${strokeWidth.toInt()} px",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = strokeWidth,
                        onValueChange = { strokeWidth = it },
                        valueRange = 3f..16f
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Box {
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(selectedColor, strokeWidth) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            currentPoints.clear()
                                            currentPoints.add(offset)
                                            strokeTrigger++
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            currentPoints.add(change.position)
                                            strokeTrigger++
                                        },
                                        onDragEnd = {
                                            if (currentPoints.isNotEmpty()) {
                                                strokes.add(
                                                    StrokeSegment(
                                                        points = currentPoints.toList(),
                                                        color = selectedColor,
                                                        widthPx = strokeWidth
                                                    )
                                                )
                                                currentPoints.clear()
                                                strokeTrigger++
                                            }
                                        },
                                        onDragCancel = { currentPoints.clear() }
                                    )
                                }
                                .testTag("signature_canvas")
                        ) {
                            // Read strokeTrigger to keep Canvas invalidation reactive
                            @Suppress("UNUSED_EXPRESSION")
                            strokeTrigger

                            val baselineY = size.height * 0.78f
                            drawLine(
                                color = Color(0xFFE5E7EB),
                                start = Offset(24f, baselineY),
                                end = Offset(size.width - 24f, baselineY),
                                strokeWidth = 2f
                            )

                            fun drawSeg(seg: StrokeSegment) {
                                if (seg.points.size == 1) {
                                    drawCircle(seg.color, radius = seg.widthPx / 2f, center = seg.points.first())
                                } else if (seg.points.size > 1) {
                                    val path = Path().apply {
                                        moveTo(seg.points.first().x, seg.points.first().y)
                                        for (i in 1 until seg.points.size) {
                                            lineTo(seg.points[i].x, seg.points[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = seg.color,
                                        style = Stroke(
                                            width = seg.widthPx,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }

                            strokes.forEach(::drawSeg)
                            if (currentPoints.isNotEmpty()) {
                                drawSeg(StrokeSegment(currentPoints.toList(), selectedColor, strokeWidth))
                            }
                        }

                        if (strokes.isEmpty() && currentPoints.isEmpty()) {
                            Text(
                                text = "Goreskan tanda tangan di sini",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9CA3AF),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        currentPoints.clear()
                        strokeTrigger++
                    }
                ) {
                    Text("Bersihkan")
                }
                Button(
                    enabled = strokes.isNotEmpty(),
                    onClick = {
                        val bmp = renderStrokesToBitmap(
                            strokes = strokes.toList(),
                            width = max(320, canvasSize.width),
                            height = max(160, canvasSize.height)
                        )
                        onConfirmSignature(signerName.ifBlank { "Goldfimger" }, bmp)
                    },
                    modifier = Modifier.testTag("save_signature_button")
                ) {
                    Text("Simpan")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun renderStrokesToBitmap(
    strokes: List<StrokeSegment>,
    width: Int,
    height: Int
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { seg ->
        paint.color = seg.color.toArgb()
        paint.strokeWidth = seg.widthPx
        if (seg.points.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(seg.points.first().x, seg.points.first().y, seg.widthPx / 2f, paint)
            paint.style = Paint.Style.STROKE
        } else if (seg.points.size > 1) {
            val path = android.graphics.Path().apply {
                moveTo(seg.points.first().x, seg.points.first().y)
                for (i in 1 until seg.points.size) {
                    lineTo(seg.points[i].x, seg.points[i].y)
                }
            }
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}
