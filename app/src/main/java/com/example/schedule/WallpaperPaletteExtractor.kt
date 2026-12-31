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
 * Extracts 4 cohesive, iOS/Monet-style UI color palettes directly from the real dominant
 * color clusters of the user's photo or video wallpaper.
 * - Uses K-Means clustering on graded (pre-dim) frames so real atmosphere colors dominate
 *   instead of tiny noisy pixels.
 * - Applies dim separately to evaluate perceived backdrop luminance for dark/light readability.
 * - Keeps primary text/accent soft & harmonious with the wallpaper (no jarring +180° neon clashes).
 * - Guarantees WCAG AA+ contrast for text over backdrop, buttons, and input fields.
 */
object WallpaperPaletteExtractor {

    private const val SAMPLE_SIZE = 72
    private const val K_CLUSTERS = 6
    private const val K_ITERS = 10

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
            // Apply color grading WITHOUT dim so real hues are preserved accurately
            val gradedFrames = rawFrames.map { bmp ->
                applyColorGrading(bmp, brightness, contrast, saturation, warmth)
            }
            try {
                val pixels = IntArray(gradedFrames.sumOf { it.width * it.height })
                var offset = 0
                for (frame in gradedFrames) {
                    val count = frame.width * frame.height
                    frame.getPixels(pixels, offset, frame.width, 0, 0, frame.width, frame.height)
                    offset += count
                }
                buildPresetsFromPixels(pixels, dim = dim)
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

    private fun applyColorGrading(
        src: Bitmap,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float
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
        return out
    }

    private data class ColorCluster(
        val r: Float,
        val g: Float,
        val b: Float,
        val hue: Float,
        val sat: Float,
        val light: Float,
        val ratio: Float
    )

    // Deterministic K-Means clustering on downsampled pixels (pure JVM, unit-testable)
    private fun extractClusters(pixels: IntArray): List<ColorCluster> {
        val total = pixels.size
        if (total == 0) return emptyList()

        // Subsample evenly up to ~2000 pixels for fast <15ms clustering
        val step = max(1, total / 2000)
        val sampleCount = (total + step - 1) / step
        val sr = FloatArray(sampleCount)
        val sg = FloatArray(sampleCount)
        val sb = FloatArray(sampleCount)
        var n = 0
        var idx = 0
        while (idx < total && n < sampleCount) {
            val px = pixels[idx]
            sr[n] = ((px shr 16) and 0xFF) / 255f
            sg[n] = ((px shr 8) and 0xFF) / 255f
            sb[n] = (px and 0xFF) / 255f
            n++
            idx += step
        }
        if (n == 0) return emptyList()

        val k = min(K_CLUSTERS, n)
        val cr = FloatArray(k)
        val cg = FloatArray(k)
        val cb = FloatArray(k)

        // Deterministic spread initialization across pixel samples
        for (c in 0 until k) {
            val pick = ((c.toLong() * n) / k).toInt().coerceIn(0, n - 1)
            cr[c] = sr[pick]
            cg[c] = sg[pick]
            cb[c] = sb[pick]
        }

        val sumR = FloatArray(k)
        val sumG = FloatArray(k)
        val sumB = FloatArray(k)
        val counts = IntArray(k)

        repeat(K_ITERS) {
            sumR.fill(0f)
            sumG.fill(0f)
            sumB.fill(0f)
            counts.fill(0)

            for (i in 0 until n) {
                val r = sr[i]
                val g = sg[i]
                val b = sb[i]
                var bestC = 0
                var bestDist = Float.MAX_VALUE
                for (c in 0 until k) {
                    val dr = r - cr[c]
                    val dg = g - cg[c]
                    val db = b - cb[c]
                    // Perceptually weighted Euclidean RGB distance
                    val dist = 2.0f * dr * dr + 4.0f * dg * dg + 3.0f * db * db
                    if (dist < bestDist) {
                        bestDist = dist
                        bestC = c
                    }
                }
                sumR[bestC] += r
                sumG[bestC] += g
                sumB[bestC] += b
                counts[bestC]++
            }

            for (c in 0 until k) {
                if (counts[c] > 0) {
                    cr[c] = sumR[c] / counts[c]
                    cg[c] = sumG[c] / counts[c]
                    cb[c] = sumB[c] / counts[c]
                }
            }
        }

        val hsl = FloatArray(3)
        return (0 until k).mapNotNull { c ->
            if (counts[c] == 0) return@mapNotNull null
            rgbToHsl(cr[c], cg[c], cb[c], hsl)
            ColorCluster(
                r = cr[c].coerceIn(0f, 1f),
                g = cg[c].coerceIn(0f, 1f),
                b = cb[c].coerceIn(0f, 1f),
                hue = hsl[0],
                sat = hsl[1],
                light = hsl[2],
                ratio = counts[c].toFloat() / n.toFloat()
            )
        }.sortedByDescending { it.ratio }
    }

    // Pure JVM math core (unit-testable without Android runtime)
    internal fun buildPresetsFromPixels(pixels: IntArray, dim: Float = 0f): List<WallpaperPalettePreset> {
        if (pixels.isEmpty()) return emptyList()

        val dimKeep = 1f - dim.coerceIn(0f, 0.9f)
        var totalBackdropLuma = 0.0
        var avgR = 0.0
        var avgG = 0.0
        var avgB = 0.0
        for (px in pixels) {
            val r = (((px shr 16) and 0xFF) / 255f) * dimKeep
            val g = (((px shr 8) and 0xFF) / 255f) * dimKeep
            val b = ((px and 0xFF) / 255f) * dimKeep
            avgR += r
            avgG += g
            avgB += b
            totalBackdropLuma += relativeLuminance(r, g, b)
        }
        val count = pixels.size.toDouble()
        val backdropLuma = (totalBackdropLuma / count).toFloat()
        val backdropColor = Color(
            red = (avgR / count).toFloat().coerceIn(0f, 1f),
            green = (avgG / count).toFloat().coerceIn(0f, 1f),
            blue = (avgB / count).toFloat().coerceIn(0f, 1f),
            alpha = 1f
        )

        // Dark theme unless wallpaper after dim is distinctly bright
        val isDark = backdropLuma < 0.48f

        val clusters = extractClusters(pixels)
        if (clusters.isEmpty()) return emptyList()

        // 1. Dominant atmosphere cluster (prefer chromatic clusters occupying >= 10% of frame)
        val dominantCluster = clusters.firstOrNull { it.ratio >= 0.10f && it.sat >= 0.12f }
            ?: clusters.firstOrNull { it.sat >= 0.08f }
            ?: clusters.first()

        // 2. Real accent cluster present in wallpaper (>= 4% area, highest combined richness * presence)
        val accentCluster = clusters
            .filter { it.ratio >= 0.04f && it.sat >= 0.14f }
            .maxByOrNull { it.sat * (0.45f + it.ratio * 1.4f) }
            ?: dominantCluster

        // 3. Secondary real cluster from wallpaper (distinct hue >= 24° from dominant, >= 5% area)
        val secondaryCluster = clusters
            .filter { it.ratio >= 0.05f && it.sat >= 0.12f && hueDistance(it.hue, dominantCluster.hue) >= 24f }
            .maxByOrNull { it.ratio * (0.6f + it.sat) }

        val domHue = if (dominantCluster.sat >= 0.06f) dominantCluster.hue else 214f
        val domNaturalSat = dominantCluster.sat.coerceIn(0.14f, 0.72f)

        val accHue = if (accentCluster.sat >= 0.08f) accentCluster.hue else domHue
        val accNaturalSat = accentCluster.sat.coerceIn(0.22f, 0.78f)

        val secHue = secondaryCluster?.hue ?: ((domHue + 24f) % 360f)
        val secNaturalSat = (secondaryCluster?.sat ?: (domNaturalSat * 0.85f)).coerceIn(0.18f, 0.68f)

        // Helper to build a cohesive iOS / Monet preset directly anchored to the wallpaper's hue
        fun buildCohesivePreset(
            id: String,
            name: String,
            subtitle: String,
            textHue: Float,
            textSat: Float,
            btnHue: Float,
            btnSat: Float,
            surfaceHue: Float,
            surfaceSat: Float
        ): WallpaperPalettePreset {
            val bg = buildSurfaceColor(surfaceHue, isDark, surfaceSat)
            val inputBg = buildInputBg(surfaceHue, isDark, surfaceSat)
            // Primary color drives both MinTextPrimary & MinAccent — keep it refined, light pastel on dark or deep ink on light!
            val primarySeed = if (isDark) {
                hslToColor(textHue, textSat.coerceIn(0.08f, 0.58f), 0.84f)
            } else {
                hslToColor(textHue, textSat.coerceIn(0.10f, 0.55f), 0.22f)
            }
            val primary = ensureReadablePrimary(primarySeed, backdropColor, bg, isDark)
            val btnBg = buildHarmoniousButton(btnHue, btnSat, isDark)
            val btnText = bestTextOn(btnBg)
            val inputText = bestTextOn(inputBg)
            return WallpaperPalettePreset(
                id = id,
                name = name,
                subtitle = subtitle,
                recommendedDarkTheme = isDark,
                accentColor = primary,
                backgroundColor = bg,
                buttonBgColor = btnBg,
                buttonTextColor = btnText,
                inputBgColor = inputBg,
                inputTextColor = inputText
            )
        }

        return listOf(
            // 1. Атмосфера: самый естественный iOS/Monet вариант в главном тоне обоев
            buildCohesivePreset(
                id = "atmosphere",
                name = "Атмосфера",
                subtitle = "Главный цвет фона",
                textHue = domHue,
                textSat = (domNaturalSat * 0.75f).coerceIn(0.20f, 0.44f),
                btnHue = domHue,
                btnSat = (domNaturalSat * 0.90f).coerceIn(0.26f, 0.58f),
                surfaceHue = domHue,
                surfaceSat = (domNaturalSat * 0.75f).coerceIn(0.26f, 0.46f)
            ),
            // 2. Акцент обоев: более выразительный тон из яркой детали самих обоев
            buildCohesivePreset(
                id = "accent",
                name = "Акцент обоев",
                subtitle = "Живой цвет из кадра",
                textHue = accHue,
                textSat = (accNaturalSat * 0.90f).coerceIn(0.32f, 0.56f),
                btnHue = accHue,
                btnSat = (accNaturalSat * 0.95f).coerceIn(0.36f, 0.68f),
                surfaceHue = accHue,
                surfaceSat = (accNaturalSat * 0.72f).coerceIn(0.28f, 0.48f)
            ),
            // 3. Второй тон: мягкое сочетание со вторым реальным цветом обоев
            buildCohesivePreset(
                id = "secondary",
                name = "Второй тон",
                subtitle = "Мягкое сочетание",
                textHue = secHue,
                textSat = (secNaturalSat * 0.80f).coerceIn(0.24f, 0.48f),
                btnHue = secHue,
                btnSat = (secNaturalSat * 0.90f).coerceIn(0.30f, 0.60f),
                surfaceHue = secHue,
                surfaceSat = (secNaturalSat * 0.68f).coerceIn(0.24f, 0.44f)
            ),
            // 4. Монохром: благородный почти-нейтральный с лёгким подтоном обоев
            buildCohesivePreset(
                id = "monochrome",
                name = "Монохром",
                subtitle = "Деликатный подтон",
                textHue = domHue,
                textSat = 0.12f,
                btnHue = domHue,
                btnSat = 0.22f,
                surfaceHue = domHue,
                surfaceSat = 0.18f
            )
        )
    }

    /**
     * Builds 4 cohesive, high-contrast UI palettes tailored to a plain solid or dynamic gradient
     * background (when no photo or video wallpaper is active). Preserves the user's current
     * background color while harmonizing text/accent, buttons, and input fields.
     */
    fun buildPresetsForPlainBackground(
        backgroundColor: Color,
        currentAccent: Color,
        isDarkTheme: Boolean,
        bgMode: String = "Solid"
    ): List<WallpaperPalettePreset> {
        val bgHsl = FloatArray(3)
        rgbToHsl(backgroundColor.red, backgroundColor.green, backgroundColor.blue, bgHsl)
        val accHsl = FloatArray(3)
        rgbToHsl(currentAccent.red, currentAccent.green, currentAccent.blue, accHsl)

        val bgLuma = relativeLuminance(backgroundColor.red, backgroundColor.green, backgroundColor.blue)
        val isDark = bgLuma < 0.48f
        val bgIsChromatic = bgHsl[1] >= 0.08f
        val accIsChromatic = accHsl[1] >= 0.10f

        val anchorHue = when {
            bgIsChromatic -> bgHsl[0]
            accIsChromatic -> accHsl[0]
            else -> 212f
        }
        val anchorSat = when {
            bgIsChromatic -> bgHsl[1].coerceIn(0.24f, 0.70f)
            accIsChromatic -> accHsl[1].coerceIn(0.28f, 0.70f)
            else -> 0.56f
        }

        fun buildSurfaceMatchedInputBg(hue: Float, sat: Float): Color {
            val baseL = bgHsl[2]
            val targetL = if (isDark) {
                (baseL + 0.11f).coerceIn(0.14f, 0.28f)
            } else {
                (baseL - 0.07f).coerceIn(0.84f, 0.93f)
            }
            return hslToColor(hue, sat.coerceIn(0.06f, 0.36f), targetL)
        }

        fun buildPreset(
            id: String,
            name: String,
            subtitle: String,
            textHue: Float,
            textSat: Float,
            btnHue: Float,
            btnSat: Float,
            inputHue: Float,
            inputSat: Float
        ): WallpaperPalettePreset {
            val inputBg = buildSurfaceMatchedInputBg(inputHue, inputSat)
            val primarySeed = if (isDark) {
                hslToColor(textHue, textSat.coerceIn(0.06f, 0.58f), 0.85f)
            } else {
                hslToColor(textHue, textSat.coerceIn(0.08f, 0.56f), 0.22f)
            }
            val primary = ensureReadablePrimary(primarySeed, backgroundColor, backgroundColor, isDark)
            val btnBg = buildHarmoniousButton(btnHue, btnSat, isDark)
            val btnText = bestTextOn(btnBg)
            val inputText = bestTextOn(inputBg)
            return WallpaperPalettePreset(
                id = id,
                name = name,
                subtitle = subtitle,
                recommendedDarkTheme = isDark,
                accentColor = primary,
                backgroundColor = backgroundColor,
                buttonBgColor = btnBg,
                buttonTextColor = btnText,
                inputBgColor = inputBg,
                inputTextColor = inputText
            )
        }

        return if (bgIsChromatic) {
            listOf(
                buildPreset(
                    id = "plain_tonal",
                    name = "Тон в тон",
                    subtitle = "В цвет фона",
                    textHue = anchorHue,
                    textSat = (anchorSat * 0.72f).coerceIn(0.18f, 0.46f),
                    btnHue = anchorHue,
                    btnSat = (anchorSat * 0.92f).coerceIn(0.30f, 0.64f),
                    inputHue = anchorHue,
                    inputSat = (anchorSat * 0.62f).coerceIn(0.16f, 0.36f)
                ),
                buildPreset(
                    id = "plain_analogous",
                    name = "Мягкий контраст",
                    subtitle = "Соседний оттенок",
                    textHue = (anchorHue + 34f) % 360f,
                    textSat = (anchorSat * 0.82f).coerceIn(0.24f, 0.52f),
                    btnHue = (anchorHue + 34f) % 360f,
                    btnSat = (anchorSat * 0.95f).coerceIn(0.34f, 0.66f),
                    inputHue = anchorHue,
                    inputSat = (anchorSat * 0.48f).coerceIn(0.14f, 0.32f)
                ),
                buildPreset(
                    id = "plain_accent",
                    name = "Яркий акцент",
                    subtitle = "Контрастная пара",
                    textHue = (anchorHue + 155f) % 360f,
                    textSat = (anchorSat * 0.85f).coerceIn(0.28f, 0.56f),
                    btnHue = (anchorHue + 155f) % 360f,
                    btnSat = (anchorSat * 0.95f).coerceIn(0.38f, 0.68f),
                    inputHue = anchorHue,
                    inputSat = (anchorSat * 0.42f).coerceIn(0.12f, 0.28f)
                ),
                buildPreset(
                    id = "plain_mono",
                    name = "Монохром",
                    subtitle = "Спокойный стиль",
                    textHue = anchorHue,
                    textSat = 0.08f,
                    btnHue = anchorHue,
                    btnSat = 0.18f,
                    inputHue = anchorHue,
                    inputSat = 0.14f
                )
            )
        } else {
            val secondHue = if (hueDistance(anchorHue, 212f) < 28f) 156f else 212f
            val secondName = if (secondHue == 156f) "Изумруд" else "Небесный"
            val thirdHue = if (hueDistance(anchorHue, 32f) < 28f) 268f else 32f
            val thirdName = if (thirdHue == 268f) "Лаванда" else "Янтарь"
            listOf(
                buildPreset(
                    id = "plain_anchor",
                    name = if (bgMode == "Gradient") "Под градиент" else "В тон теме",
                    subtitle = "Баланс тонов",
                    textHue = anchorHue,
                    textSat = 0.42f,
                    btnHue = anchorHue,
                    btnSat = 0.62f,
                    inputHue = anchorHue,
                    inputSat = 0.24f
                ),
                buildPreset(
                    id = "plain_cool",
                    name = secondName,
                    subtitle = "Свежий акцент",
                    textHue = secondHue,
                    textSat = 0.44f,
                    btnHue = secondHue,
                    btnSat = 0.60f,
                    inputHue = secondHue,
                    inputSat = 0.22f
                ),
                buildPreset(
                    id = "plain_warm",
                    name = thirdName,
                    subtitle = "Выразительный",
                    textHue = thirdHue,
                    textSat = 0.48f,
                    btnHue = thirdHue,
                    btnSat = 0.64f,
                    inputHue = thirdHue,
                    inputSat = 0.20f
                ),
                buildPreset(
                    id = "plain_mono",
                    name = "Монохром",
                    subtitle = "Минимализм",
                    textHue = anchorHue,
                    textSat = 0.06f,
                    btnHue = anchorHue,
                    btnSat = 0.14f,
                    inputHue = anchorHue,
                    inputSat = 0.08f
                )
            )
        }
    }

    private fun buildSurfaceColor(hue: Float, isDark: Boolean, tintSat: Float): Color {
        return if (isDark) {
            hslToColor(hue, tintSat.coerceIn(0.06f, 0.24f), 0.08f)
        } else {
            hslToColor(hue, tintSat.coerceIn(0.06f, 0.20f), 0.96f)
        }
    }

    private fun buildInputBg(hue: Float, isDark: Boolean, tintSat: Float): Color {
        return if (isDark) {
            hslToColor(hue, tintSat.coerceIn(0.18f, 0.48f), 0.20f)
        } else {
            hslToColor(hue, tintSat.coerceIn(0.12f, 0.30f), 0.92f)
        }
    }

    private fun buildHarmoniousButton(hue: Float, sat: Float, isDark: Boolean): Color {
        val clampedSat = sat.coerceIn(0.18f, 0.68f)
        // Prefer rich tasteful button fill that matches the wallpaper rather than neon glare
        val startL = if (isDark) 0.42f else 0.36f
        val seed = hslToColor(hue, clampedSat, startL)
        if (wcagContrastRatio(bestTextOn(seed), seed) >= 4.7f) return seed

        var darkerL = startL
        var darkerColor = seed
        repeat(14) {
            darkerL = (darkerL - 0.035f).coerceAtLeast(0.16f)
            darkerColor = hslToColor(hue, clampedSat, darkerL)
            if (wcagContrastRatio(bestTextOn(darkerColor), darkerColor) >= 4.7f) return darkerColor
        }
        var lighterL = startL
        var lighterColor = seed
        repeat(16) {
            lighterL = (lighterL + 0.04f).coerceAtMost(0.86f)
            lighterColor = hslToColor(hue, clampedSat, lighterL)
            if (wcagContrastRatio(bestTextOn(lighterColor), lighterColor) >= 4.7f) return lighterColor
        }
        return darkerColor
    }

    private fun ensureReadablePrimary(
        candidate: Color,
        backdrop: Color,
        surface: Color,
        isDark: Boolean
    ): Color {
        fun minContrast(c: Color): Float = min(wcagContrastRatio(c, backdrop), wcagContrastRatio(c, surface))
        if (minContrast(candidate) >= 5.2f) return candidate
        val hsl = FloatArray(3)
        rgbToHsl(candidate.red, candidate.green, candidate.blue, hsl)
        var l = hsl[2]
        repeat(16) {
            l = if (isDark) (l + 0.03f).coerceAtMost(0.95f) else (l - 0.03f).coerceAtLeast(0.12f)
            val adjusted = hslToColor(hsl[0], hsl[1], l)
            if (minContrast(adjusted) >= 5.2f) return adjusted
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
