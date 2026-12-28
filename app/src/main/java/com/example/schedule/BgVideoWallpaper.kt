package com.example.schedule

import android.content.Context
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Tracks when the Customization menu is open so the live wallpaper/video behind it
 * automatically blurs for crisp slider & control legibility.
 */
object CustomizationBackdropState {
    var isOpen by mutableStateOf(false)
}

/**
 * Full-bleed looping video wallpaper with real-time ColorMatrix color grading,
 * custom zoom/pan/rotation framing, blur, dim, speed, and mute.
 */
@Composable
fun VideoWallpaperBackground(
    videoUriOrPath: String,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    blur: Float,
    dim: Float,
    speed: Float = 1.0f,
    muted: Boolean = true,
    zoom: Float = 1f,
    offsetXNorm: Float = 0f,
    offsetYNorm: Float = 0f,
    rotationDeg: Int = 0,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPowerSave by rememberPowerSaveMode()
    val cleanPath = remember(videoUriOrPath) { videoUriOrPath.substringBefore("?") }

    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }

    fun applyTransform(tv: TextureView, vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0 || tv.width <= 0 || tv.height <= 0) return
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        val rotated = (rotationDeg % 180 != 0)
        val effVw = if (rotated) vh.toFloat() else vw.toFloat()
        val effVh = if (rotated) vw.toFloat() else vh.toFloat()

        // Base center-crop scale to fill view cleanly, multiplied by user zoom
        val baseScale = max(viewW / effVw, viewH / effVh) * zoom.coerceIn(0.6f, 4f)
        val sx = (vw.toFloat() * baseScale) / viewW
        val sy = (vh.toFloat() * baseScale) / viewH

        val matrix = Matrix().apply {
            postScale(sx, sy, viewW / 2f, viewH / 2f)
            if (rotationDeg != 0) {
                postRotate(rotationDeg.toFloat(), viewW / 2f, viewH / 2f)
            }
            postTranslate(offsetXNorm * viewW, offsetYNorm * viewH)
        }
        tv.setTransform(matrix)
    }

    fun applyVisualEffects(tv: TextureView) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val composeMatrix = buildBgColorMatrix(brightness, contrast, saturation, warmth)
                val androidColorMatrix = android.graphics.ColorMatrix(composeMatrix.values)
                val colorFilterEffect = RenderEffect.createColorFilterEffect(
                    ColorMatrixColorFilter(androidColorMatrix)
                )
                val finalEffect = if (blur > 0.01f) {
                    val radiusPx = (blur * 48f).coerceIn(0.5f, 95f)
                    val blurEffect = RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                    RenderEffect.createChainEffect(blurEffect, colorFilterEffect)
                } else {
                    colorFilterEffect
                }
                tv.setRenderEffect(finalEffect)
            }
        } catch (_: Throwable) {
        }
    }

    fun applyPlaybackParams(mp: MediaPlayer?, targetSpeed: Float, isMuted: Boolean) {
        if (mp == null || !isPrepared) return
        try {
            val vol = if (isMuted) 0f else 0.7f
            mp.setVolume(vol, vol)
            val clamped = targetSpeed.coerceIn(0.25f, 2.5f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && abs(clamped - 1.0f) > 0.02f) {
                val params = try {
                    mp.playbackParams ?: PlaybackParams()
                } catch (_: Throwable) {
                    PlaybackParams()
                }
                mp.playbackParams = params.setSpeed(clamped)
            }
        } catch (_: Throwable) {
        }
    }

    LaunchedEffect(brightness, contrast, saturation, warmth, blur) {
        textureViewRef?.let { applyVisualEffects(it) }
    }

    LaunchedEffect(zoom, offsetXNorm, offsetYNorm, rotationDeg, videoWidth, videoHeight) {
        textureViewRef?.let { applyTransform(it, videoWidth, videoHeight) }
    }

    LaunchedEffect(speed, muted, mediaPlayerRef, isPrepared) {
        applyPlaybackParams(mediaPlayerRef, speed, muted)
    }

    // Automatically pause video wallpaper during Android Battery Saver to save power
    LaunchedEffect(isPowerSave, mediaPlayerRef, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        try {
            if (isPowerSave && mp.isPlaying) {
                mp.pause()
            } else if (!isPowerSave && !mp.isPlaying) {
                mp.start()
            }
        } catch (_: Throwable) {
        }
    }

    DisposableEffect(lifecycleOwner, mediaPlayerRef) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = mediaPlayerRef ?: return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> if (mp.isPlaying) mp.pause()
                    Lifecycle.Event.ON_RESUME -> if (!mp.isPlaying && isPrepared) mp.start()
                    else -> Unit
                }
            } catch (_: Throwable) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(cleanPath) {
        onDispose {
            isPrepared = false
            try {
                mediaPlayerRef?.stop()
            } catch (_: Throwable) {
            }
            try {
                mediaPlayerRef?.release()
            } catch (_: Throwable) {
            }
            try {
                surfaceRef?.release()
            } catch (_: Throwable) {
            }
            surfaceRef = null
            mediaPlayerRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        key(cleanPath) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .let {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && blur > 0.01f) {
                            it.blur((blur * 28f).dp)
                        } else it
                    },
                factory = { ctx ->
                    TextureView(ctx).apply {
                        textureViewRef = this
                        isOpaque = true
                        applyVisualEffects(this)
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                try {
                                    mediaPlayerRef?.release()
                                } catch (_: Throwable) {
                                }
                                try {
                                    surfaceRef?.release()
                                } catch (_: Throwable) {
                                }
                                val mp = MediaPlayer()
                                try {
                                    val file = File(cleanPath)
                                    if (file.exists()) {
                                        mp.setDataSource(file.absolutePath)
                                    } else {
                                        mp.setDataSource(ctx, Uri.parse(cleanPath))
                                    }
                                    val s = Surface(st)
                                    surfaceRef = s
                                    mp.setSurface(s)
                                    mp.isLooping = true
                                    mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                        videoWidth = vw
                                        videoHeight = vh
                                        applyTransform(this@apply, vw, vh)
                                    }
                                    mp.setOnPreparedListener { prepared ->
                                        isPrepared = true
                                        videoWidth = prepared.videoWidth
                                        videoHeight = prepared.videoHeight
                                        applyTransform(this@apply, videoWidth, videoHeight)
                                        prepared.start()
                                        applyPlaybackParams(prepared, speed, muted)
                                    }
                                    mp.setOnErrorListener { _, _, _ -> true }
                                    mp.prepareAsync()
                                    mediaPlayerRef = mp
                                } catch (_: Throwable) {
                                    try {
                                        mp.release()
                                    } catch (_: Throwable) {
                                    }
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                applyTransform(this@apply, videoWidth, videoHeight)
                            }

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                isPrepared = false
                                try {
                                    mediaPlayerRef?.stop()
                                } catch (_: Throwable) {
                                }
                                try {
                                    mediaPlayerRef?.release()
                                } catch (_: Throwable) {
                                }
                                try {
                                    surfaceRef?.release()
                                } catch (_: Throwable) {
                                }
                                surfaceRef = null
                                mediaPlayerRef = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                    }
                },
                update = { tv ->
                    textureViewRef = tv
                    applyVisualEffects(tv)
                    if (videoWidth > 0 && videoHeight > 0) {
                        applyTransform(tv, videoWidth, videoHeight)
                    }
                }
            )
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            if (abs(warmth) > 0.01f) {
                val tintColor = if (warmth > 0f) Color(0xFFFF9A3C) else Color(0xFF4CA8FF)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(tintColor.copy(alpha = abs(warmth).coerceIn(0f, 0.35f) * 0.55f))
                )
            }
            if (brightness > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = brightness.coerceIn(0f, 0.35f) * 0.7f))
                )
            } else if (brightness < -0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (-brightness).coerceIn(0f, 0.35f) * 0.9f))
                )
            }
        }

        if (dim > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dim.coerceIn(0f, 0.9f)))
            )
        }
    }
}

/**
 * Video wallpaper framing & color-grading editor dialog (matches BgPhotoEditorDialog):
 * - Phone-aspect-ratio live preview with pinch-zoom, pan, rule-of-thirds crop grid, and 90° rotation
 * - Opaque high-contrast surface over dark blurred scrim so every slider is always legible
 * - Presets + brightness, contrast, saturation, warmth, blur, dim, speed, mute
 */
@Composable
fun BgVideoEditorDialog(
    sourcePath: String,
    initialBrightness: Float,
    initialContrast: Float,
    initialSaturation: Float,
    initialWarmth: Float,
    initialBlur: Float,
    initialDim: Float,
    initialSpeed: Float,
    initialMuted: Boolean,
    initialZoom: Float = 1f,
    initialOffsetXNorm: Float = 0f,
    initialOffsetYNorm: Float = 0f,
    initialRotationDeg: Int = 0,
    isDarkTheme: Boolean,
    MinBorder: Color,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinAccent: Color,
    onDismiss: () -> Unit,
    onApply: (
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float,
        blur: Float,
        dim: Float,
        speed: Float,
        muted: Boolean,
        zoom: Float,
        offsetXNorm: Float,
        offsetYNorm: Float,
        rotationDeg: Int
    ) -> Unit
) {
    val config = LocalConfiguration.current
    val screenAspect = (config.screenWidthDp.toFloat() / config.screenHeightDp.coerceAtLeast(1).toFloat())
        .coerceIn(0.44f, 0.72f)

    var zoom by remember { mutableFloatStateOf(initialZoom.coerceIn(0.75f, 3.5f)) }
    var offsetXNorm by remember { mutableFloatStateOf(initialOffsetXNorm.coerceIn(-0.8f, 0.8f)) }
    var offsetYNorm by remember { mutableFloatStateOf(initialOffsetYNorm.coerceIn(-0.8f, 0.8f)) }
    var rotationDeg by remember { mutableIntStateOf(initialRotationDeg) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    var brightness by remember { mutableFloatStateOf(initialBrightness) }
    var contrast by remember { mutableFloatStateOf(initialContrast) }
    var saturation by remember { mutableFloatStateOf(initialSaturation) }
    var warmth by remember { mutableFloatStateOf(initialWarmth) }
    var blur by remember { mutableFloatStateOf(initialBlur) }
    var dim by remember { mutableFloatStateOf(initialDim) }
    var speed by remember { mutableFloatStateOf(initialSpeed) }
    var muted by remember { mutableStateOf(initialMuted) }

    // Always use an opaque high-contrast card background so controls are 100% legible!
    val solidCardBg = if (isDarkTheme) Color(0xFF14151C) else Color(0xFFF6F7FA)
    val presetSelectedFg = if (MinAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(solidCardBg)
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
                        "Видео-обои: кадр и цветокор",
                        color = MinTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                AppHapticManager.playClick()
                                zoom = 1f
                                offsetXNorm = 0f
                                offsetYNorm = 0f
                                rotationDeg = 0
                                brightness = 0f
                                contrast = 1f
                                saturation = 1f
                                warmth = 0f
                                blur = 0f
                                dim = 0f
                                speed = 1f
                                muted = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Сброс", tint = MinTextSecondary)
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                        }
                    }
                }

                // Phone-shaped crop & framing preview (same UX as BgPhotoEditorDialog)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(280.dp)
                            .aspectRatio(screenAspect)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black)
                            .border(1.5.dp, MinAccent.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                            .onSizeChanged { previewSize = it }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val newZoom = (zoom * gestureZoom).coerceIn(0.75f, 3.5f)
                                    zoom = newZoom
                                    val pw = previewSize.width.toFloat().coerceAtLeast(1f)
                                    val ph = previewSize.height.toFloat().coerceAtLeast(1f)
                                    val maxNorm = max(0.35f, (newZoom - 0.7f) * 0.65f)
                                    offsetXNorm = (offsetXNorm + pan.x / pw).coerceIn(-maxNorm, maxNorm)
                                    offsetYNorm = (offsetYNorm + pan.y / ph).coerceIn(-maxNorm, maxNorm)
                                }
                            }
                    ) {
                        VideoWallpaperBackground(
                            videoUriOrPath = sourcePath,
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            warmth = warmth,
                            blur = blur,
                            dim = dim,
                            speed = speed,
                            muted = muted,
                            zoom = zoom,
                            offsetXNorm = offsetXNorm,
                            offsetYNorm = offsetYNorm,
                            rotationDeg = rotationDeg
                        )

                        // Subtle rule-of-thirds framing grid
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

                Text(
                    "Двигай и масштабируй видео двумя пальцами, чтобы выбрать нужный кадр",
                    fontSize = 12.sp,
                    color = MinTextSecondary
                )

                // Framing quick chips: Zoom presets + Rotate 90°
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(1f to "Заполнить", 1.25f to "1.25×", 1.5f to "1.5×", 2f to "2×").forEach { (zVal, label) ->
                        val active = abs(zoom - zVal) < 0.08f
                        AppleOptionChip(
                            label = label,
                            isSelected = active,
                            onClick = {
                                AppHapticManager.playClick()
                                zoom = zVal
                                offsetXNorm = 0f
                                offsetYNorm = 0f
                            },
                            isDarkTheme = isDarkTheme,
                            accentColor = MinAccent,
                            unselectedBg = Color.Transparent,
                            unselectedTextColor = MinTextPrimary,
                            selectedTextColor = presetSelectedFg,
                            borderColorOverride = MinBorder
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                AppHapticManager.playClick()
                                rotationDeg = (rotationDeg + 90) % 360
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.RotateRight,
                            contentDescription = "Повернуть",
                            tint = MinTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("${rotationDeg}°", color = MinTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }

                HorizontalDivider(color = MinBorder, thickness = 1.dp)

                // Color presets
                Text("Цветокоррекция", color = MinTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    bgColorPresets.forEach { preset ->
                        val active = abs(brightness - preset.brightness) < 0.02f &&
                            abs(contrast - preset.contrast) < 0.03f &&
                            abs(saturation - preset.saturation) < 0.03f &&
                            abs(warmth - preset.warmth) < 0.03f
                        AppleOptionChip(
                            label = preset.name,
                            isSelected = active,
                            onClick = {
                                AppHapticManager.playClick()
                                brightness = preset.brightness
                                contrast = preset.contrast
                                saturation = preset.saturation
                                warmth = preset.warmth
                            },
                            isDarkTheme = isDarkTheme,
                            accentColor = MinAccent,
                            unselectedBg = Color.Transparent,
                            unselectedTextColor = MinTextPrimary,
                            selectedTextColor = presetSelectedFg,
                            borderColorOverride = MinBorder
                        )
                    }
                }

                VideoSliderRow("Яркость", brightness, -0.35f..0.35f, MinTextPrimary, MinTextSecondary, MinAccent) { brightness = it }
                VideoSliderRow("Контраст", contrast, 0.5f..1.7f, MinTextPrimary, MinTextSecondary, MinAccent) { contrast = it }
                VideoSliderRow("Насыщенность", saturation, 0f..1.8f, MinTextPrimary, MinTextSecondary, MinAccent) { saturation = it }
                VideoSliderRow("Теплота", warmth, -0.35f..0.35f, MinTextPrimary, MinTextSecondary, MinAccent) { warmth = it }
                VideoSliderRow("Размытие", blur, 0f..1f, MinTextPrimary, MinTextSecondary, MinAccent, format = "%.0f%%", displayMul = 100f) { blur = it }
                VideoSliderRow("Затемнение", dim, 0f..0.85f, MinTextPrimary, MinTextSecondary, MinAccent, format = "%.0f%%", displayMul = 100f) { dim = it }
                VideoSliderRow("Скорость", speed, 0.25f..2.0f, MinTextPrimary, MinTextSecondary, MinAccent, format = "%.2f×") { speed = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Без звука", color = MinTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = muted,
                        onCheckedChange = { muted = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MinAccent,
                            checkedTrackColor = MinAccent.copy(alpha = 0.35f),
                            checkedBorderColor = MinAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = solidCardBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                val applyBtnColors = LocalAppButtonColors.current
                val applyBg = if (applyBtnColors.containerColor != Color.Unspecified) applyBtnColors.containerColor else MinAccent
                val applyFg = if (applyBtnColors.contentColor != Color.Unspecified) applyBtnColors.contentColor else presetSelectedFg
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(applyBg)
                        .clickable {
                            AppHapticManager.playClick()
                            onApply(
                                brightness, contrast, saturation, warmth,
                                blur, dim, speed, muted,
                                zoom, offsetXNorm, offsetYNorm, rotationDeg
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Применить видео-обои", color = applyFg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun VideoSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    format: String = "%.2f",
    displayMul: Float = 1f,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(format.format(value * displayMul), color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            valueRange = range,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = textSecondary.copy(alpha = 0.32f)
            )
        )
    }
}

/**
 * Copies picked video Uri into internal storage so it persists across restarts.
 */
fun copyVideoToInternalStorage(context: Context, uri: Uri, filename: String = "custom_background_video.mp4"): String? {
    return try {
        val outFile = File(context.filesDir, filename)
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
        if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
    } catch (_: Throwable) {
        null
    }
}

/**
 * Extracts compact animated keyframe loop (8 RGB_565 frames) from a user-selected video
 * so Android AppWidget ViewFlipper can play a smooth looping video background within RemoteViews IPC limits.
 */
fun extractWidgetVideoFrames(context: Context, uri: Uri, frameCount: Int = 8): Boolean {
    val savedPath = copyVideoToInternalStorage(context, uri, "widget_background_video.mp4") ?: return false
    val retriever = android.media.MediaMetadataRetriever()
    return try {
        retriever.setDataSource(savedPath)
        val durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?.coerceAtLeast(800L) ?: 3000L
        // Sample first ~4.5 seconds (or entire video if shorter) for a smooth animated loop
        val windowMs = durationMs.coerceAtMost(4500L)
        var savedAny = false
        for (i in 0 until frameCount) {
            val timeUs = ((windowMs * i) / frameCount.coerceAtLeast(1)) * 1000L
            val rawBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    240,
                    240
                )
            } else {
                retriever.getFrameAtTime(timeUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } ?: continue

            val scale = minOf(220f / rawBmp.width.coerceAtLeast(1), 220f / rawBmp.height.coerceAtLeast(1)).coerceAtMost(1f)
            val tw = (rawBmp.width * scale).toInt().coerceIn(64, 220)
            val th = (rawBmp.height * scale).toInt().coerceIn(64, 220)
            val scaled = if (rawBmp.width != tw || rawBmp.height != th) {
                android.graphics.Bitmap.createScaledBitmap(rawBmp, tw, th, true)
            } else rawBmp

            val outFile = File(context.filesDir, "widget_video_frame_$i.jpg")
            outFile.outputStream().use { os ->
                scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, os)
            }
            if (i == 0) {
                File(context.filesDir, "widget_video_poster.jpg").outputStream().use { os ->
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 86, os)
                }
            }
            if (scaled != rawBmp) scaled.recycle()
            rawBmp.recycle()
            savedAny = true
        }
        savedAny
    } catch (_: Throwable) {
        false
    } finally {
        try {
            retriever.release()
        } catch (_: Throwable) {
        }
    }
}

