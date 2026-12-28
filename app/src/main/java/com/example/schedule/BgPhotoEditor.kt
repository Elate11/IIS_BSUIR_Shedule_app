package com.example.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class BgColorPreset(
    val name: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float
)

val bgColorPresets = listOf(
    BgColorPreset("Обычный", 0f, 1f, 1f, 0f),
    BgColorPreset("Тёплый", 0.02f, 1.05f, 1.15f, 0.22f),
    BgColorPreset("Холодный", 0f, 1.08f, 0.95f, -0.22f),
    BgColorPreset("Ч/Б", 0f, 1.2f, 0f, 0f),
    BgColorPreset("Кино", -0.05f, 1.25f, 0.8f, 0.08f),
    BgColorPreset("Яркий", 0.04f, 1.12f, 1.45f, 0.05f)
)

fun buildBgColorMatrix(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float
): ColorMatrix {
    val result = ColorMatrix()
    result.setToSaturation(saturation.coerceIn(0f, 2f))

    val c = contrast.coerceIn(0.4f, 2f)
    val t = (-0.5f * c + 0.5f) * 255f + brightness.coerceIn(-0.5f, 0.5f) * 255f
    val warmShift = warmth.coerceIn(-0.4f, 0.4f) * 70f

    val bcMatrix = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, t + warmShift,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t - warmShift,
            0f, 0f, 0f, 1f, 0f
        )
    )
    result *= bcMatrix
    return result
}

private fun decodeSampledBitmap(context: Context, sourcePathOrUri: String, maxDim: Int = 1920): Bitmap? {
    return try {
        val clean = sourcePathOrUri.substringBefore("?")
        val openStream: () -> java.io.InputStream? = {
            val file = File(clean)
            if (file.exists()) file.inputStream()
            else context.contentResolver.openInputStream(Uri.parse(sourcePathOrUri))
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = openStream()?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

        // Handle EXIF orientation for gallery URIs/files
        val rotation = try {
            openStream()?.use { stream ->
                val exif = android.media.ExifInterface(stream)
                when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) { 0f }

        if (rotation != 0f) {
            val m = Matrix().apply { postRotate(rotation) }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (rotated != bmp) bmp.recycle()
            rotated
        } else bmp
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

private fun renderCroppedBitmap(
    source: Bitmap,
    previewSize: IntSize,
    zoom: Float,
    offset: Offset,
    rotationDeg: Int,
    colorValues: FloatArray? = null
): Bitmap {
    val targetW = 1080
    val aspect = if (previewSize.width > 0 && previewSize.height > 0) {
        previewSize.height.toFloat() / previewSize.width.toFloat()
    } else 19.5f / 9f
    val targetH = (targetW * aspect).roundToInt().coerceIn(500, 2600)

    val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawColor(android.graphics.Color.BLACK)

    val srcW = source.width.toFloat()
    val srcH = source.height.toFloat()
    val rotatedW = if (rotationDeg % 180 != 0) srcH else srcW
    val rotatedH = if (rotationDeg % 180 != 0) srcW else srcH

    // ContentScale.Fit base scale in target coordinates so the whole photo is visible at 1x
    val baseScale = min(targetW / rotatedW, targetH / rotatedH)
    val scaleFactorFromPreview = if (previewSize.width > 0) targetW.toFloat() / previewSize.width.toFloat() else 1f

    val m = Matrix()
    m.postTranslate(-srcW / 2f, -srcH / 2f)
    if (rotationDeg != 0) {
        m.postRotate(rotationDeg.toFloat())
    }
    m.postScale(baseScale * zoom, baseScale * zoom)
    m.postTranslate(
        targetW / 2f + offset.x * scaleFactorFromPreview,
        targetH / 2f + offset.y * scaleFactorFromPreview
    )

    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    if (colorValues != null) {
        paint.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(colorValues))
    }
    canvas.drawBitmap(source, m, paint)
    return out
}

@Composable
fun BgPhotoEditorDialog(
    sourceUriOrPath: String,
    initialBrightness: Float,
    initialContrast: Float,
    initialSaturation: Float,
    initialWarmth: Float,
    MinCardBg: Color,
    MinBorder: Color,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinAccent: Color,
    outputFileName: String = "custom_background.png",
    bakeColorFilter: Boolean = false,
    previewAspectRatio: Float? = null,
    dialogTitle: String = "Обрезка и цветокор",
    onDismiss: () -> Unit,
    onApply: (savedFilePath: String, brightness: Float, contrast: Float, saturation: Float, warmth: Float) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val screenAspect = previewAspectRatio
        ?: (config.screenWidthDp.toFloat() / config.screenHeightDp.coerceAtLeast(1).toFloat()).coerceIn(0.42f, 0.75f)

    var loadedBitmap by remember(sourceUriOrPath) { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    val fillZoom = remember(loadedBitmap, previewSize, rotationDeg) {
        val bmp = loadedBitmap
        if (bmp == null || previewSize.width <= 0 || previewSize.height <= 0) 1f
        else {
            val rw = if (rotationDeg % 180 != 0) bmp.height.toFloat() else bmp.width.toFloat()
            val rh = if (rotationDeg % 180 != 0) bmp.width.toFloat() else bmp.height.toFloat()
            val pw = previewSize.width.toFloat()
            val ph = previewSize.height.toFloat()
            val fitS = min(pw / rw, ph / rh)
            val cropS = max(pw / rw, ph / rh)
            (cropS / fitS).coerceIn(1f, 5f)
        }
    }

    var brightness by remember { mutableFloatStateOf(initialBrightness) }
    var contrast by remember { mutableFloatStateOf(initialContrast) }
    var saturation by remember { mutableFloatStateOf(initialSaturation) }
    var warmth by remember { mutableFloatStateOf(initialWarmth) }

    LaunchedEffect(sourceUriOrPath) {
        withContext(Dispatchers.IO) {
            val bmp = decodeSampledBitmap(context, sourceUriOrPath)
            withContext(Dispatchers.Main) {
                loadedBitmap = bmp
            }
        }
    }

    val colorFilter = remember(brightness, contrast, saturation, warmth) {
        ColorFilter.colorMatrix(buildBgColorMatrix(brightness, contrast, saturation, warmth))
    }
    val accentFg = remember(MinAccent) {
        if (MinAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
    }
    val isDarkCard = remember(MinCardBg) { MinCardBg.luminance() < 0.5f }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            val w = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (w != null) applyEdgeToEdgeWindow(w)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MinCardBg)
                    .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        dialogTitle,
                        color = MinTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                    }
                }

                // Crop preview frame (matches phone screen aspect ratio)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(290.dp)
                            .aspectRatio(screenAspect)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black)
                            .border(1.5.dp, MinAccent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                            .onSizeChanged { previewSize = it }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val newZoom = (zoom * gestureZoom).coerceIn(0.8f, 5f)
                                    zoom = newZoom
                                    val maxOffsetX = previewSize.width * max(0.5f, (newZoom - 0.5f))
                                    val maxOffsetY = previewSize.height * max(0.5f, (newZoom - 0.5f))
                                    offset = Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                        y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = loadedBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Превью фона",
                                contentScale = ContentScale.Fit,
                                colorFilter = colorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = zoom
                                        scaleY = zoom
                                        translationX = offset.x
                                        translationY = offset.y
                                        rotationZ = rotationDeg.toFloat()
                                    }
                            )
                        } else {
                            CircularProgressIndicator(color = MinAccent, modifier = Modifier.size(28.dp))
                        }

                        // Subtle rule-of-thirds crop grid
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gridColor = Color.White.copy(alpha = 0.22f)
                            val stroke = 1.dp.toPx()
                            drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke)
                            drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), stroke)
                            drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke)
                            drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), stroke)
                        }
                    }
                }

                // Crop action chips: Zoom presets, Rotate, Reset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(1f to "Вся", fillZoom to "Заполнить", (fillZoom * 1.5f).coerceAtMost(5f) to "1.5x").distinctBy { it.second }.forEach { (zVal, label) ->
                        val active = kotlin.math.abs(zoom - zVal) < 0.08f
                        AppleOptionChip(
                            label = label,
                            isSelected = active,
                            onClick = {
                                zoom = zVal
                                offset = Offset.Zero
                            },
                            isDarkTheme = isDarkCard,
                            accentColor = MinAccent,
                            unselectedBg = Color.Transparent,
                            unselectedTextColor = MinTextPrimary,
                            selectedTextColor = accentFg,
                            borderColorOverride = MinBorder
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                            .border(1.dp, MinBorder, RoundedCornerShape(AppleTokens.RadiusPill))
                            .clickable {
                                AppHapticManager.playClick()
                                rotationDeg = (rotationDeg + 90) % 360
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = null, tint = MinTextPrimary, modifier = Modifier.size(15.dp))
                        Text("90°", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                            .border(1.dp, MinBorder, RoundedCornerShape(AppleTokens.RadiusPill))
                            .clickable {
                                AppHapticManager.playClick()
                                zoom = 1f
                                offset = Offset.Zero
                                rotationDeg = 0
                                brightness = 0f
                                contrast = 1f
                                saturation = 1f
                                warmth = 0f
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = MinTextSecondary, modifier = Modifier.size(15.dp))
                        Text("Сброс", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MinTextSecondary)
                    }
                }

                // Color presets
                Text("Цветокоррекция", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    bgColorPresets.forEach { preset ->
                        val isSelected = kotlin.math.abs(brightness - preset.brightness) < 0.02f &&
                            kotlin.math.abs(contrast - preset.contrast) < 0.03f &&
                            kotlin.math.abs(saturation - preset.saturation) < 0.03f &&
                            kotlin.math.abs(warmth - preset.warmth) < 0.03f
                        AppleOptionChip(
                            label = preset.name,
                            isSelected = isSelected,
                            onClick = {
                                brightness = preset.brightness
                                contrast = preset.contrast
                                saturation = preset.saturation
                                warmth = preset.warmth
                            },
                            isDarkTheme = isDarkCard,
                            accentColor = MinAccent,
                            unselectedBg = Color.Transparent,
                            unselectedTextColor = MinTextPrimary,
                            selectedTextColor = accentFg,
                            borderColorOverride = MinBorder
                        )
                    }
                }

                // Fine-tuning sliders
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Яркость (${(brightness * 100).roundToInt()}%)", fontSize = 12.sp, color = MinTextSecondary)
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it },
                        valueRange = -0.35f..0.35f,
                        colors = SliderDefaults.colors(thumbColor = MinAccent, activeTrackColor = MinAccent)
                    )

                    Text("Контраст (${(contrast * 100).roundToInt()}%)", fontSize = 12.sp, color = MinTextSecondary)
                    Slider(
                        value = contrast,
                        onValueChange = { contrast = it },
                        valueRange = 0.5f..1.7f,
                        colors = SliderDefaults.colors(thumbColor = MinAccent, activeTrackColor = MinAccent)
                    )

                    Text("Насыщенность (${(saturation * 100).roundToInt()}%)", fontSize = 12.sp, color = MinTextSecondary)
                    Slider(
                        value = saturation,
                        onValueChange = { saturation = it },
                        valueRange = 0f..1.8f,
                        colors = SliderDefaults.colors(thumbColor = MinAccent, activeTrackColor = MinAccent)
                    )

                    Text("Теплота (${(warmth * 100).roundToInt()}%)", fontSize = 12.sp, color = MinTextSecondary)
                    Slider(
                        value = warmth,
                        onValueChange = { warmth = it },
                        valueRange = -0.35f..0.35f,
                        colors = SliderDefaults.colors(thumbColor = MinAccent, activeTrackColor = MinAccent)
                    )
                }

                // Apply / Cancel buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { if (!isSaving) onDismiss() }) {
                        Text("Отмена", color = MinTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (loadedBitmap != null && !isSaving) MinAccent else MinBorder)
                            .clickable(enabled = loadedBitmap != null && !isSaving) {
                                val src = loadedBitmap ?: return@clickable
                                isSaving = true
                                AppHapticManager.playClick()
                                scope.launch(Dispatchers.IO) {
                                    val colorMatrixVals = if (bakeColorFilter) {
                                        buildBgColorMatrix(brightness, contrast, saturation, warmth).values
                                    } else null
                                    val cropped = renderCroppedBitmap(src, previewSize, zoom, offset, rotationDeg, colorMatrixVals)
                                    val outFile = File(context.filesDir, outputFileName)
                                    outFile.outputStream().use { fos ->
                                        cropped.compress(Bitmap.CompressFormat.PNG, 95, fos)
                                    }
                                    cropped.recycle()
                                    val finalPath = outFile.absolutePath + "?ts=" + System.currentTimeMillis()
                                    withContext(Dispatchers.Main) {
                                        isSaving = false
                                        onApply(finalPath, brightness, contrast, saturation, warmth)
                                    }
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (isSaving) "Сохранение..." else "Применить",
                            color = accentFg,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
