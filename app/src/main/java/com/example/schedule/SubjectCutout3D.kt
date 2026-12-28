package com.example.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class CutoutResult(
    val path: String?,
    val engine: String,
    val message: String
)

/**
 * Extracts the main foreground subject onto a separate transparent PNG layer for real 3D depth parallax.
 * Primary engine: Google ML Kit Subject Segmentation (on-device neural network, works on people, cars, pets, objects).
 * Fallback engine: border-color saliency matting (works offline even if Play Services module is still downloading).
 */
suspend fun extractForegroundSubjectCutout(
    context: Context,
    imagePathOrUri: String
): CutoutResult = withContext(Dispatchers.IO) {
    val srcBitmap = loadScaledBitmap(context, imagePathOrUri, maxDim = 1280)
        ?: return@withContext CutoutResult(null, "none", "Не удалось прочитать фото")

    var fgBitmap: Bitmap? = null
    var engineUsed = "mlkit"
    var statusMsg = "Объект выделен на 3D-слой (AI)"

    try {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)

        // Ensure optional Play Services module install is triggered if not yet present
        try {
            val moduleInstall = ModuleInstall.getClient(context.applicationContext)
            val req = ModuleInstallRequest.newBuilder().addApi(segmenter).build()
            moduleInstall.installModules(req)
        } catch (_: Throwable) {
        }

        val inputImage = InputImage.fromBitmap(srcBitmap, 0)
        val result = suspendCancellableCoroutine { cont ->
            segmenter.process(inputImage)
                .addOnSuccessListener { res ->
                    if (cont.isActive) cont.resume(res)
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
        }
        val rawFg = result.foregroundBitmap
        if (rawFg != null && hasUsableSubjectArea(rawFg)) {
            fgBitmap = rawFg
        } else {
            rawFg?.recycle()
        }
    } catch (_: Throwable) {
        // Fallback below if ML Kit model is still downloading or Play Services unavailable
    }

    if (fgBitmap == null) {
        engineUsed = "local"
        statusMsg = "Объект выделен на 3D-слой (быстрый режим)"
        fgBitmap = extractSaliencyForegroundFallback(srcBitmap)
    }

    if (srcBitmap != fgBitmap) {
        srcBitmap.recycle()
    }

    val finalFg = fgBitmap ?: return@withContext CutoutResult(null, "none", "Не удалось выделить объект на фото")

    return@withContext try {
        val prefix = "custom_background_fg"
        val fileName = "${prefix}_${System.currentTimeMillis()}.png"
        val outFile = File(context.filesDir, fileName)
        outFile.outputStream().use { os ->
            finalFg.compress(Bitmap.CompressFormat.PNG, 95, os)
        }
        finalFg.recycle()

        if (outFile.exists() && outFile.length() > 0L) {
            context.filesDir.listFiles { f ->
                f.name.startsWith(prefix) && f.name.endsWith(".png") && f.name != fileName
            }?.forEach { old ->
                try { old.delete() } catch (_: Throwable) {}
            }
            CutoutResult(outFile.absolutePath, engineUsed, statusMsg)
        } else {
            CutoutResult(null, "none", "Ошибка сохранения 3D-слоя")
        }
    } catch (_: Throwable) {
        try { finalFg.recycle() } catch (_: Throwable) {}
        CutoutResult(null, "none", "Ошибка сохранения 3D-слоя")
    }
}

private fun loadScaledBitmap(context: Context, pathOrUri: String, maxDim: Int): Bitmap? {
    val clean = pathOrUri.substringBefore("?")
    return try {
        val file = File(clean)
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        } else {
            context.contentResolver.openInputStream(Uri.parse(clean))?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sample = 1
        while (origW / sample > maxDim * 2 || origH / sample > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        } else {
            context.contentResolver.openInputStream(Uri.parse(clean))?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } ?: return null

        val scale = min(1f, maxDim.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1))
        if (scale < 0.99f) {
            val tw = (decoded.width * scale).toInt().coerceAtLeast(1)
            val th = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, tw, th, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    } catch (_: Throwable) {
        null
    }
}

private fun hasUsableSubjectArea(bmp: Bitmap): Boolean {
    val w = bmp.width
    val h = bmp.height
    if (w < 16 || h < 16) return false
    val stepX = max(1, w / 48)
    val stepY = max(1, h / 48)
    var total = 0
    var opaque = 0
    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            total++
            val a = (bmp.getPixel(x, y) ushr 24) and 0xFF
            if (a > 40) opaque++
            x += stepX
        }
        y += stepY
    }
    if (total == 0) return false
    val ratio = opaque.toFloat() / total.toFloat()
    return ratio in 0.025f..0.95f
}

/**
 * Fast offline border-contrast saliency cutout fallback when ML Kit model is unavailable.
 * Estimates background palette from image borders and keeps foreground subject with soft feathered alpha.
 */
private fun extractSaliencyForegroundFallback(src: Bitmap): Bitmap? {
    return try {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample top & side borders for background average RGB
        var br = 0L; var bg = 0L; var bb = 0L; var cnt = 0L
        val borderMarginX = max(4, w / 14)
        val borderMarginY = max(4, h / 14)
        for (y in 0 until borderMarginY step 2) {
            for (x in 0 until w step 4) {
                val p = pixels[y * w + x]
                br += (p shr 16) and 0xFF
                bg += (p shr 8) and 0xFF
                bb += p and 0xFF
                cnt++
            }
        }
        for (y in borderMarginY until h step 4) {
            for (x in 0 until borderMarginX step 2) {
                val p1 = pixels[y * w + x]
                val p2 = pixels[y * w + (w - 1 - x)]
                br += ((p1 shr 16) and 0xFF) + ((p2 shr 16) and 0xFF)
                bg += ((p1 shr 8) and 0xFF) + ((p2 shr 8) and 0xFF)
                bb += (p1 and 0xFF) + (p2 and 0xFF)
                cnt += 2
            }
        }
        if (cnt == 0L) return null
        val avgR = (br / cnt).toFloat()
        val avgG = (bg / cnt).toFloat()
        val avgB = (bb / cnt).toFloat()

        val out = IntArray(w * h)
        val cx = w * 0.5f
        val cy = h * 0.56f
        val invRx = 1f / (w * 0.48f).coerceAtLeast(1f)
        val invRy = 1f / (h * 0.50f).coerceAtLeast(1f)

        for (y in 0 until h) {
            val dy = (y - cy) * invRy
            val rowOff = y * w
            for (x in 0 until w) {
                val p = pixels[rowOff + x]
                val r = ((p shr 16) and 0xFF).toFloat()
                val g = ((p shr 8) and 0xFF).toFloat()
                val b = (p and 0xFF).toFloat()
                val colorDist = sqrt((r - avgR) * (r - avgR) + (g - avgG) * (g - avgG) + (b - avgB) * (b - avgB)) / 255f
                val dx = (x - cx) * invRx
                val radial = sqrt(dx * dx + dy * dy)
                val centerBias = (1.12f - radial).coerceIn(0f, 1f)
                val score = colorDist * 1.45f + centerBias * 0.55f
                val alphaNorm = ((score - 0.52f) / 0.24f).coerceIn(0f, 1f)
                val alpha = (alphaNorm * 255f).toInt().coerceIn(0, 255)
                out[rowOff + x] = (alpha shl 24) or (p and 0x00FFFFFF)
            }
        }
        val res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        res.setPixels(out, 0, w, 0, 0, w, h)
        res
    } catch (_: Throwable) {
        null
    }
}
