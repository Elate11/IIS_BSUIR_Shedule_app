package com.example.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class WallpaperPalettePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val recommendedDarkTheme: Boolean,
    val accentColor: Color,
    val backgroundColor: Color,
    val buttonBgColor: Color,
    val buttonTextColor: Color,
    val inputBgColor: Color,
    val inputTextColor: Color
) {
    val previewSwatches: List<Color>
        get() = listOf(accentColor, buttonBgColor, inputBgColor, backgroundColor)
}

/**
 * Extracts 4 harmonious, WCAG-readable UI color palettes from the user's current
 * photo or video wallpaper, factoring in active color grading (brightness, contrast,
 * saturation, warmth) and dim overlay.
 */
object WallpaperPaletteExtractor {

    private const val SAMPLE_SIZE = 96
    private const val HUE_BINS = 36

    suspend fun extractPresets(
        context: Context,
        bgMode: String,
        bgImageUri: String?,
        bgVideoUri: String?,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float,
        dim: Float
    ): List<WallpaperPalettePreset> = withContext(Dispatchers.IO) {
        val rawFrames: List<Bitmap> = when (bgMode) {
            "Video" -> sampleVideoFrames(context, bgVideoUri)
            "Gallery" -> listOfNotNull(samplePhotoBitmap(context, bgImageUri))
            else -> emptyList()
        }
        if (rawFrames.isEmpty()) return@withContext emptyList()

        try {
            val gradedFrames = rawFrames.map { bmp ->
                applyGradingAndDim(bmp, brightness, contrast, saturation, warmth, dim)
            }
            try {
                val pixels = IntArray(gradedFrames.sumOf { it.width * it.height })
                var offset = 0
                for (frame in gradedFrames) {
                    val count = frame.width * frame.height
                    frame.getPixels(pixels, offset, frame.width, 0, 0, frame.width, frame.height)
                    offset += count
                }
                buildPresetsFromPixels(pixels)
            } finally {
                gradedFrames.forEach { if (!it.isRecycled) it.recycle() }
            }
        } catch (_: Throwable) {
            emptyList()
        } finally {
            rawFrames.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun samplePhotoBitmap(context: Context, uriOrPath: String?): Bitmap? {
        val clean = uriOrPath?.substringBefore("?")?.trim().orEmpty()
        if (clean.isBlank()) return null
        return try {
            val openStream: () -> java.io.InputStream? = {
                val f = File(clean)
                if (f.exists()) f.inputStream()
                else context.contentResolver.openInputStream(Uri.parse(uriOrPath))
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var inSample = 1
            while (bounds.outWidth / inSample > SAMPLE_SIZE * 2 || bounds.outHeight / inSample > SAMPLE_SIZE * 2) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = openStream()?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val scaled = Bitmap.createScaledBitmap(decoded, SAMPLE_SIZE, SAMPLE_SIZE, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } catch (_: Throwable) {
            null
        }
    }

    private fun sampleVideoFrames(context: Context, uriOrPath: String?): List<Bitmap> {
        val clean = uriOrPath?.substringBefore("?")?.trim().orEmpty()
        if (clean.isBlank()) return emptyList()
        val retriever = MediaMetadataRetriever()
        val results = mutableListOf<Bitmap>()
        try {
            val file = File(clean)
            if (file.exists()) {
                retriever.setDataSource(file.absolutePath)
            } else {
                retriever.setDataSource(context, Uri.parse(clean))
            }
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val timestampsUs = if (durationMs > 1200L) {
                listOf(
                    (durationMs * 0.15).toLong() * 1000L,
                    (durationMs * 0.50).toLong() * 1000L,
                    (durationMs * 0.85).toLong() * 1000L
                )
            } else {
                listOf(0L)
            }
            for (tsUs in timestampsUs) {
                val frame = try {
                    retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (_: Throwable) {
                    null
                }
                if (frame != null) {
                    val scaled = Bitmap.createScaledBitmap(frame, SAMPLE_SIZE, SAMPLE_SIZE, true)
                    if (scaled != frame) frame.recycle()
                    results.add(scaled)
                }
            }
            if (results.isEmpty()) {
                val fallback = retriever.getFrameAtTime(0L)
                if (fallback != null) {
                    val scaled = Bitmap.createScaledBitmap(fallback, SAMPLE_SIZE, SAMPLE_SIZE, true)
                    if (scaled != fallback) fallback.recycle()
                    results.add(scaled)
                }
            }
        } catch (_: Throwable) {
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
        return results
    }

    private fun applyGradingAndDim(
        src: Bitmap,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float,
        dim: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hasGrading = abs(brightness) > 0.01f ||
            abs(contrast - 1f) > 0.01f ||
            abs(saturation - 1f) > 0.01f ||
            abs(warmth) > 0.01f
        if (hasGrading) {
            val cm = buildBgColorMatrix(brightness, contrast, saturation, warmth)
            paint.colorFilter = ColorMatrixColorFilter(android.graphics.ColorMatrix(cm.values))
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        val dimClamped = dim.coerceIn(0f, 0.9f)
        if (dimClamped > 0.01f) {
            val dimPaint = Paint().apply {
                color = android.graphics.Color.argb((dimClamped * 255f).toInt(), 0, 0, 0)
            }
            canvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), dimPaint)
        }
        return out
    }

    // Pure JVM math core (unit-testable without Android runtime)
    internal fun buildPresetsFromPixels(pixels: IntArray): List<WallpaperPalettePreset> {
        if (pixels.isEmpty()) return emptyList()

        val hueWeights = FloatArray(HUE_BINS)
        val hueSumR = FloatArray(HUE_BINS)
        val hueSumG = FloatArray(HUE_BINS)
        val hueSumB = FloatArray(HUE_BINS)
        val hueSatSum = FloatArray(HUE_BINS)

        var totalLuma = 0.0
        var totalR = 0.0
        var totalG = 0.0
        var totalB = 0.0
        var count = 0

        val hsl = FloatArray(3)
        for (px in pixels) {
            val r = ((px shr 16) and 0xFF) / 255f
            val g = ((px shr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f
            totalR += r
            totalG += g
            totalB += b
            val luma = relativeLuminance(r, g, b)
            totalLuma += luma
            count++

            rgbToHsl(r, g, b, hsl)
            val h = hsl[0]
            val s = hsl[1]
            val l = hsl[2]
            if (s >= 0.14f && l in 0.08f..0.92f) {
                val bin = ((h / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
                // Favor mid-lightness, saturated pixels for vivid accents
                val lightnessWeight = 1f - abs(l - 0.52f) * 1.15f
                val w = (0.35f + s * 2.2f) * lightnessWeight.coerceAtLeast(0.15f)
                hueWeights[bin] += w
                hueSumR[bin] += r * w
                hueSumG[bin] += g * w
                hueSumB[bin] += b * w
                hueSatSum[bin] += s * w
            }
        }

        if (count == 0) return emptyList()
        val avgLuma = (totalLuma / count).toFloat()
        val avgR = (totalR / count).toFloat()
        val avgG = (totalG / count).toFloat()
        val avgB = (totalB / count).toFloat()

        // Prefer dark theme unless wallpaper after dim is clearly bright
        val isDark = avgLuma < 0.48f

        val avgHsl = FloatArray(3)
        rgbToHsl(avgR, avgG, avgB, avgHsl)

        // Find primary & secondary distinct hue peaks
        val rankedBins = (0 until HUE_BINS).sortedByDescending { hueWeights[it] }
        val primaryBin = rankedBins.firstOrNull { hueWeights[it] > 0.01f }

        val primaryHue: Float
        val primarySat: Float
        if (primaryBin != null) {
            val w = hueWeights[primaryBin]
            val pr = (hueSumR[primaryBin] / w).coerceIn(0f, 1f)
            val pg = (hueSumG[primaryBin] / w).coerceIn(0f, 1f)
            val pb = (hueSumB[primaryBin] / w).coerceIn(0f, 1f)
            rgbToHsl(pr, pg, pb, hsl)
            primaryHue = hsl[0]
            primarySat = hsl[1].coerceIn(0.45f, 0.90f)
        } else {
            // Monochrome/neutral wallpaper fallback: tasteful cool blue-slate
            primaryHue = if (avgHsl[1] > 0.05f) avgHsl[0] else 212f
            primarySat = 0.55f
        }

        val secondaryBin = rankedBins.firstOrNull { bin ->
            if (hueWeights[bin] <= 0.01f) return@firstOrNull false
            val binHue = (bin + 0.5f) * (360f / HUE_BINS)
            hueDistance(binHue, primaryHue) >= 42f
        }
        val secondaryHue = if (secondaryBin != null) {
            val w = hueWeights[secondaryBin]
            rgbToHsl(
                (hueSumR[secondaryBin] / w).coerceIn(0f, 1f),
                (hueSumG[secondaryBin] / w).coerceIn(0f, 1f),
                (hueSumB[secondaryBin] / w).coerceIn(0f, 1f),
                hsl
            )
            hsl[0]
        } else {
            (primaryHue + 34f) % 360f
        }

        val complementaryHue = (primaryHue + 180f) % 360f
        val surfaceHue = if (avgHsl[1] > 0.06f) avgHsl[0] else primaryHue

        // 1. Яркий (Vibrant dominant accent from wallpaper)
        val vibrantBg = buildSurfaceColor(surfaceHue, isDark, tintSat = 0.20f)
        val vibrantAccent = ensureAccentContrast(
            hslToColor(primaryHue, primarySat.coerceIn(0.65f, 0.92f), if (isDark) 0.66f else 0.44f),
            vibrantBg,
            isDark
        )
        val vibrantBtnBg = ensureButtonColor(primaryHue, primarySat.coerceIn(0.62f, 0.88f), isDark)
        val vibrantInputBg = buildInputBg(surfaceHue, isDark, tintSat = 0.22f)

        // 2. Гармоничный (Secondary / analogous hue from wallpaper)
        val harmBg = buildSurfaceColor(secondaryHue, isDark, tintSat = 0.16f)
        val harmAccent = ensureAccentContrast(
            hslToColor(secondaryHue, 0.62f, if (isDark) 0.68f else 0.42f),
            harmBg,
            isDark
        )
        val harmBtnBg = ensureButtonColor(secondaryHue, 0.58f, isDark)
        val harmInputBg = buildInputBg(secondaryHue, isDark, tintSat = 0.18f)

        // 3. Спокойный (Soft, desaturated editorial palette)
        val calmBg = buildSurfaceColor(surfaceHue, isDark, tintSat = 0.10f)
        val calmAccent = ensureAccentContrast(
            hslToColor(primaryHue, 0.34f, if (isDark) 0.72f else 0.38f),
            calmBg,
            isDark
        )
        val calmBtnBg = ensureButtonColor(primaryHue, 0.32f, isDark)
        val calmInputBg = buildInputBg(surfaceHue, isDark, tintSat = 0.10f)

        // 4. Контрастный (Complementary high-separation accent for busy wallpapers)
        val contrastBg = buildSurfaceColor(surfaceHue, isDark, tintSat = 0.14f)
        val contrastAccent = ensureAccentContrast(
            hslToColor(complementaryHue, 0.78f, if (isDark) 0.68f else 0.42f),
            contrastBg,
            isDark,
            minRatio = 4.5f
        )
        val contrastBtnBg = ensureButtonColor(complementaryHue, 0.76f, isDark)
        val contrastInputBg = buildInputBg(complementaryHue, isDark, tintSat = 0.14f)

        return listOf(
            WallpaperPalettePreset(
                id = "vibrant",
                name = "Яркий",
                subtitle = "Главный акцент обоев",
                recommendedDarkTheme = isDark,
                accentColor = vibrantAccent,
                backgroundColor = vibrantBg,
                buttonBgColor = vibrantBtnBg,
                buttonTextColor = bestTextOn(vibrantBtnBg),
                inputBgColor = vibrantInputBg,
                inputTextColor = bestTextOn(vibrantInputBg)
            ),
            WallpaperPalettePreset(
                id = "harmonious",
                name = "Гармоничный",
                subtitle = "Вторичный тон палитры",
                recommendedDarkTheme = isDark,
                accentColor = harmAccent,
                backgroundColor = harmBg,
                buttonBgColor = harmBtnBg,
                buttonTextColor = bestTextOn(harmBtnBg),
                inputBgColor = harmInputBg,
                inputTextColor = bestTextOn(harmInputBg)
            ),
            WallpaperPalettePreset(
                id = "calm",
                name = "Спокойный",
                subtitle = "Мягкий и неяркий",
                recommendedDarkTheme = isDark,
                accentColor = calmAccent,
                backgroundColor = calmBg,
                buttonBgColor = calmBtnBg,
                buttonTextColor = bestTextOn(calmBtnBg),
                inputBgColor = calmInputBg,
                inputTextColor = bestTextOn(calmInputBg)
            ),
            WallpaperPalettePreset(
                id = "contrast",
                name = "Контрастный",
                subtitle = "Максимум читаемости",
                recommendedDarkTheme = isDark,
                accentColor = contrastAccent,
                backgroundColor = contrastBg,
                buttonBgColor = contrastBtnBg,
                buttonTextColor = bestTextOn(contrastBtnBg),
                inputBgColor = contrastInputBg,
                inputTextColor = bestTextOn(contrastInputBg)
            )
        )
    }

    private fun buildSurfaceColor(hue: Float, isDark: Boolean, tintSat: Float): Color {
        return if (isDark) {
            hslToColor(hue, tintSat.coerceIn(0.06f, 0.25f), 0.08f)
        } else {
            hslToColor(hue, tintSat.coerceIn(0.06f, 0.22f), 0.96f)
        }
    }

    private fun buildInputBg(hue: Float, isDark: Boolean, tintSat: Float): Color {
        return if (isDark) {
            hslToColor(hue, tintSat.coerceIn(0.08f, 0.28f), 0.14f)
        } else {
            hslToColor(hue, tintSat.coerceIn(0.05f, 0.18f), 0.98f)
        }
    }

    private fun ensureButtonColor(hue: Float, sat: Float, isDark: Boolean): Color {
        val clampedSat = sat.coerceIn(0.25f, 0.90f)
        var l = if (isDark) 0.56f else 0.44f
        var candidate = hslToColor(hue, clampedSat, l)
        if (wcagContrastRatio(bestTextOn(candidate), candidate) >= 4.7f) return candidate

        // Try both directions (brighter for dark text, darker for white text) and pick the closest WCAG-compliant tone
        var darkerL = l
        var darkerColor = candidate
        repeat(16) {
            darkerL = (darkerL - 0.04f).coerceAtLeast(0.14f)
            darkerColor = hslToColor(hue, clampedSat, darkerL)
            if (wcagContrastRatio(bestTextOn(darkerColor), darkerColor) >= 4.7f) return@repeat
        }
        var lighterL = l
        var lighterColor = candidate
        repeat(16) {
            lighterL = (lighterL + 0.04f).coerceAtMost(0.88f)
            lighterColor = hslToColor(hue, clampedSat, lighterL)
            if (wcagContrastRatio(bestTextOn(lighterColor), lighterColor) >= 4.7f) return@repeat
        }

        val darkerOk = wcagContrastRatio(bestTextOn(darkerColor), darkerColor) >= 4.7f
        val lighterOk = wcagContrastRatio(bestTextOn(lighterColor), lighterColor) >= 4.7f
        return when {
            isDark && lighterOk -> lighterColor
            !isDark && darkerOk -> darkerColor
            darkerOk -> darkerColor
            lighterOk -> lighterColor
            else -> darkerColor
        }
    }

    private fun ensureAccentContrast(
        candidate: Color,
        surface: Color,
        isDark: Boolean,
        minRatio: Float = 3.8f
    ): Color {
        if (wcagContrastRatio(candidate, surface) >= minRatio) return candidate
        val hsl = FloatArray(3)
        rgbToHsl(candidate.red, candidate.green, candidate.blue, hsl)
        var l = hsl[2]
        repeat(16) {
            l = if (isDark) (l + 0.04f).coerceAtMost(0.92f) else (l - 0.04f).coerceAtLeast(0.18f)
            val adjusted = hslToColor(hsl[0], hsl[1], l)
            if (wcagContrastRatio(adjusted, surface) >= minRatio) return adjusted
        }
        return hslToColor(hsl[0], hsl[1], l)
    }

    internal fun bestTextOn(background: Color): Color {
        val white = Color.White
        val nearBlack = Color(0xFF1D1D1F)
        return if (wcagContrastRatio(white, background) >= wcagContrastRatio(nearBlack, background)) {
            white
        } else {
            nearBlack
        }
    }

    internal fun wcagContrastRatio(c1: Color, c2: Color): Float {
        val l1 = relativeLuminance(c1.red, c1.green, c1.blue)
        val l2 = relativeLuminance(c2.red, c2.green, c2.blue)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return ((lighter + 0.05f) / (darker + 0.05f))
    }

    private fun relativeLuminance(r: Float, g: Float, b: Float): Float {
        fun lin(v: Float): Float = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * lin(r) + 0.7152f * lin(g) + 0.0722f * lin(b)
    }

    private fun hueDistance(h1: Float, h2: Float): Float {
        val d = abs(h1 - h2) % 360f
        return if (d > 180f) 360f - d else d
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float, out: FloatArray) {
        val maxV = max(r, max(g, b))
        val minV = min(r, min(g, b))
        val delta = maxV - minV
        val l = (maxV + minV) / 2f
        val s = if (delta < 1e-5f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-5f)
        }
        val h = when {
            delta < 1e-5f -> 0f
            maxV == r -> 60f * (((g - b) / delta) % 6f)
            maxV == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        out[0] = (h + 360f) % 360f
        out[1] = s.coerceIn(0f, 1f)
        out[2] = l.coerceIn(0f, 1f)
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}
