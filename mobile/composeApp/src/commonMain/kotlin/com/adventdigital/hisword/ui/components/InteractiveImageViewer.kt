package com.adventdigital.hisword.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Pure Compose Multiplatform Image Inspection Filter Matrix Builder (`BS.4`).
 * Computes combined Brightness, Contrast, Invert (Negative), and Grayscale ColorMatrix
 * for reading faint NTVMR manuscripts, palimpsests, and biblical maps.
 */
object ImageFilterMatrices {
    fun buildColorMatrix(
        brightness: Float = 0f, // -100..+100
        contrast: Float = 1f,   // 0.5..2.5
        invert: Boolean = false,
        grayscale: Boolean = false,
    ): ColorMatrix {
        val m = ColorMatrix()
        if (grayscale) {
            m.setToSaturation(0f)
        }
        val t = (1f - contrast) * 127.5f + brightness
        val bc = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t,
                0f, contrast, 0f, 0f, t,
                0f, 0f, contrast, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        m.timesAssign(bc)
        if (invert) {
            val inv = ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            m.timesAssign(inv)
        }
        return m
    }
}

/**
 * Reusable Compose Multiplatform Interactive Manuscript & Map Viewer (`BS.4`):
 * Pinch-to-zoom, drag-to-pan, 2-finger & 90° rotate, Brightness/Contrast/Invert/Grayscale filters.
 */
@Composable
fun InteractiveImageViewport(
    title: String,
    onClose: () -> Unit,
    content: @Composable (Modifier, ColorFilter) -> Unit,
) {
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    var rotation by remember { mutableStateOf(0f) }
    var brightness by remember { mutableStateOf(0f) }
    var contrast by remember { mutableStateOf(1f) }
    var invert by remember { mutableStateOf(false) }
    var grayscale by remember { mutableStateOf(false) }

    val colorFilter = remember(brightness, contrast, invert, grayscale) {
        ColorFilter.colorMatrix(ImageFilterMatrices.buildColorMatrix(brightness, contrast, invert, grayscale))
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { rotation = (rotation + 90f) % 360f }) { Text("↻90°", color = Color.White) }
                TextButton(onClick = {
                    scale = 1f; offsetX = 0f; offsetY = 0f; rotation = 0f
                    brightness = 0f; contrast = 1f; invert = false; grayscale = false
                }) { Text("Reset", color = Color.White) }
                TextButton(onClick = onClose) { Text("Close", color = Color.White) }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, gestureRotate ->
                        scale = (scale * zoom).coerceIn(0.5f, 8f)
                        offsetX += pan.x
                        offsetY += pan.y
                        rotation = (rotation + gestureRotate) % 360f
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val transformMod = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offsetX
                translationY = offsetY
                rotationZ = rotation
            }
            content(transformMod, colorFilter)
        }

        Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF111111)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !invert && !grayscale && contrast == 1f, onClick = { brightness = 0f; contrast = 1f; invert = false; grayscale = false }, label = { Text("Original") })
                FilterChip(selected = contrast > 1.3f && !invert, onClick = { brightness = 10f; contrast = 1.6f; invert = false; grayscale = true }, label = { Text("Contrast") })
                FilterChip(selected = invert, onClick = { invert = !invert }, label = { Text("Invert") })
                FilterChip(selected = grayscale, onClick = { grayscale = !grayscale }, label = { Text("Gray") })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Contrast", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.5f..2.5f, modifier = Modifier.weight(1f))
            }
        }
    }
}
