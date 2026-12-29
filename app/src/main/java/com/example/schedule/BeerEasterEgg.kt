package com.example.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

private class BeerBubble(
    var x: Float,          // 0..1 across local gravity width
    var y: Float,          // 0..1 (0 = foam surface, 1 = bottom)
    var baseSpeed: Float,  // fraction of height per sec
    val radiusDp: Float,
    val wobblePhase: Float,
    val wobbleFreq: Float,
    val alpha: Float,
    val streamIndex: Int   // -1 = free bubble, 0..11 = rising carbonation column
)

private class BeerTiltHolder(
    @Volatile var gx: Float = 0f,
    @Volatile var gy: Float = 1f,
    @Volatile var linearAx: Float = 0f,
    @Volatile var linearAy: Float = 0f,
    @Volatile var shakeMag: Float = 0f
)

@Composable
private fun rememberBeerTilt(enabled: Boolean): BeerTiltHolder {
    val context = LocalContext.current
    val holder = remember { BeerTiltHolder(0f, 1f, 0f, 0f, 0f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(enabled, context, lifecycleOwner) {
        if (!enabled) {
            holder.gx = 0f
            holder.gy = 1f
            holder.linearAx = 0f
            holder.linearAy = 0f
            holder.shakeMag = 0f
            return@DisposableEffect onDispose {}
        }

        val sm = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Throwable) {
            null
        }
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || accel == null) {
            holder.gx = 0f
            holder.gy = 1f
            return@DisposableEffect onDispose {}
        }

        var smoothGx = 0f
        var smoothGy = 1f
        var smoothGz = 0f
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val v = event?.values ?: return
                if (v.size < 3) return
                val rawGx = (-v[0] / 9.81f).coerceIn(-3.0f, 3.0f)
                val rawGy = (v[1] / 9.81f).coerceIn(-3.0f, 3.0f)
                val rawGz = (v[2] / 9.81f).coerceIn(-3.0f, 3.0f)

                // High-pass linear acceleration (hand shakes & sideways glass jolts in 3D!)
                val linX = (rawGx - smoothGx).coerceIn(-2.5f, 2.5f)
                val linY = (rawGy - smoothGy).coerceIn(-2.5f, 2.5f)
                val linZ = (rawGz - smoothGz).coerceIn(-2.5f, 2.5f)
                holder.linearAx = linX
                holder.linearAy = linY
                holder.shakeMag = kotlin.math.sqrt(linX * linX + linY * linY + linZ * linZ)

                // Low-pass gravity direction
                smoothGx += (rawGx.coerceIn(-1.2f, 1.2f) - smoothGx) * 0.22f
                smoothGy += (rawGy.coerceIn(-1.2f, 1.2f) - smoothGy) * 0.22f
                smoothGz += (rawGz.coerceIn(-1.2f, 1.2f) - smoothGz) * 0.22f
                val mag = kotlin.math.hypot(smoothGx, smoothGy)
                if (mag < 0.16f) {
                    holder.gx = smoothGx
                    holder.gy = 0.45f
                } else {
                    holder.gx = smoothGx / mag
                    holder.gy = smoothGy / mag
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun reg() {
            if (!registered) {
                try {
                    sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
                    registered = true
                } catch (_: Throwable) {}
            }
        }

        fun unreg() {
            if (registered) {
                try {
                    sm.unregisterListener(listener)
                } catch (_: Throwable) {}
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> reg()
                Lifecycle.Event.ON_PAUSE -> unreg()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) reg()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unreg()
        }
    }
    return holder
}

/**
 * Crisp iBeer refractive CO2 bubble sprite:
 * delicate amber bottom refraction + luminous golden-white gas rim + sparkling specular glint.
 */
private fun bakeBeerBubbleBitmap(sizePx: Int = 32): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val r = sizePx * 0.40f
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    // Subtle amber underside refraction
    p.shader = RadialGradient(
        cx, cy + r * 0.20f, r * 1.04f,
        intArrayOf(0x00000000, 0x227D3B00, 0x4E9E4C00, 0x009E4C00),
        floatArrayOf(0f, 0.58f, 0.88f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r, p)

    // Luminous bright champagne-gold CO2 rim
    p.shader = RadialGradient(
        cx - r * 0.14f, cy - r * 0.18f, r * 1.04f,
        intArrayOf(0x22FFFDF4, 0x3CFFF0B8, 0xE2FFFBEB.toInt(), 0x00FFFBEB),
        floatArrayOf(0f, 0.60f, 0.90f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r, p)

    // Crisp pinpoint specular highlight + soft bottom light bounce
    p.shader = null
    p.color = 0xFCFFFFFF.toInt()
    c.drawCircle(cx - r * 0.30f, cy - r * 0.32f, r * 0.24f, p)
    p.color = 0x78FFF0AE
    c.drawCircle(cx + r * 0.22f, cy + r * 0.28f, r * 0.14f, p)
    return bmp
}

/**
 * Pre-bakes a high-detail 1024x200 iBeer-style silky white creamy foam head strip (seamless horizontally)
 * with 1,300+ round layered cellular micro-bubbles, crisp pure-white sunlit collar, warm beer-soaked meniscus,
 * and sparkling wet froth mist. High horizontal resolution prevents any stretching across diagonal tilts!
 */
private fun bakeRealisticFoamStripBitmap(w: Int = 1024, h: Int = 200): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val rnd = Random(20260719)

    fun topEdgeY(x: Float): Float {
        val u = x / w
        val a = 2.0 * PI * u
        return h * 0.17f +
            sin(a * 3.0 + 0.4).toFloat() * 7.0f +
            sin(a * 7.0 - 1.1).toFloat() * 4.5f +
            sin(a * 13.0 + 2.3).toFloat() * 2.4f +
            cos(a * 21.0 + 0.9).toFloat() * 1.5f
    }

    fun bottomEdgeY(x: Float): Float {
        val u = x / w
        val a = 2.0 * PI * u
        return h * 0.72f +
            sin(a * 4.0 + 1.5).toFloat() * 9.0f +
            sin(a * 10.0 - 0.6).toFloat() * 5.2f +
            cos(a * 17.0 + 0.3).toFloat() * 2.8f
    }

    // 1. Soft sunlit amber-ivory frothy haze fading smoothly downward into the lager
    val mistPath = AndroidPath().apply {
        moveTo(0f, topEdgeY(0f) + 14f)
        for (xi in 0..w step 4) {
            lineTo(xi.toFloat(), topEdgeY(xi.toFloat()) + 14f)
        }
        lineTo(w.toFloat(), h.toFloat())
        lineTo(0f, h.toFloat())
        close()
    }
    p.shader = LinearGradient(
        0f, h * 0.50f, 0f, h.toFloat(),
        intArrayOf(0xEBF9E9C6.toInt(), 0xA8F7CF6E.toInt(), 0x42F5AE18, 0x00E89204),
        floatArrayOf(0f, 0.36f, 0.72f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawPath(mistPath, p)
    p.shader = null

    // 2. Dense bright silky iBeer foam collar silhouette
    val bodyPath = AndroidPath().apply {
        moveTo(0f, topEdgeY(0f))
        for (xi in 0..w step 3) {
            lineTo(xi.toFloat(), topEdgeY(xi.toFloat()))
        }
        for (xi in w downTo 0 step 3) {
            lineTo(xi.toFloat(), bottomEdgeY(xi.toFloat()))
        }
        close()
    }
    p.shader = LinearGradient(
        0f, h * 0.12f, 0f, h * 0.80f,
        intArrayOf(
            0xFEFFFFFF.toInt(), // crisp pure-white iBeer top foam
            0xFAFFFEFA.toInt(), // silky sunlit crema
            0xF2FAF0D6.toInt(), // creamy mid-foam
            0xE6F0D6A0.toInt(), // wet beer-soaked lower foam
            0xA2ECC062.toInt()  // golden meniscus transition
        ),
        floatArrayOf(0f, 0.30f, 0.60f, 0.85f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawPath(bodyPath, p)
    p.shader = null

    fun drawBubbleWrapped(bx: Float, by: Float, br: Float, drawFn: (Float, Float, Float) -> Unit) {
        drawFn(bx, by, br)
        if (bx - br < 0f) drawFn(bx + w, by, br)
        if (bx + br > w) drawFn(bx - w, by, br)
    }

    // 3. Soft billowing top-edge white froth mounds
    for (i in 0 until 92) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val br = 7.5f + rnd.nextFloat() * 14f
        val by = ty + rnd.nextFloat() * 11f - 2f
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.shader = RadialGradient(
                x - r * 0.22f, y - r * 0.28f, r * 1.18f,
                intArrayOf(0xFCFFFFFF.toInt(), 0xF2FFFEFA.toInt(), 0xCEEFD9B4.toInt(), 0x00EFD9B4),
                floatArrayOf(0f, 0.54f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x, y, r, p)
        }
    }
    p.shader = null

    // 4. Cellular foam pockets & fine silky micro-bubbles clipped inside the head
    c.save()
    c.clipPath(bodyPath)

    // 4a. Soft 3D cellular pockets
    for (i in 0 until 260) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val byMax = bottomEdgeY(bx)
        val vFrac = rnd.nextFloat()
        val by = ty + (byMax - ty) * vFrac
        val br = 4.2f + rnd.nextFloat() * 9.0f
        val shadeAlpha = (22 + (vFrac * 44).toInt()).coerceIn(18, 68)
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.shader = RadialGradient(
                x + r * 0.22f, y + r * 0.25f, r * 1.1f,
                intArrayOf((shadeAlpha shl 24) or 0xB8863E, 0x00B8863E),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x + r * 0.16f, y + r * 0.18f, r, p)

            p.shader = RadialGradient(
                x - r * 0.25f, y - r * 0.28f, r * 0.95f,
                intArrayOf(0xE8FFFFFF.toInt(), 0x58FFFCF4, 0x00FFFFFF),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x - r * 0.12f, y - r * 0.14f, r * 0.86f, p)
        }
    }

    // 4b. Crisp medium froth cells (denser toward the wet golden base)
    p.shader = null
    for (i in 0 until 440) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val byMax = bottomEdgeY(bx)
        val vFrac = rnd.nextFloat()
        val by = ty + (byMax - ty) * vFrac
        val br = 1.6f + rnd.nextFloat() * 4.2f
        val rimA = (26 + (vFrac * 48).toInt()).coerceIn(20, 80)
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = 0.9f
            p.color = (rimA shl 24) or 0xA87A38
            c.drawCircle(x, y, r, p)
            p.style = Paint.Style.FILL
            p.color = 0xD8FFFFFF.toInt()
            c.drawCircle(x - r * 0.28f, y - r * 0.28f, (r * 0.34f).coerceAtLeast(0.75f), p)
        }
    }

    // 4c. Fine micro-froth speckles (620 pinprick micro-bubbles for silky real-life texture)
    p.style = Paint.Style.FILL
    for (i in 0 until 620) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val byMax = bottomEdgeY(bx)
        val by = ty + (byMax - ty) * rnd.nextFloat()
        val br = 0.7f + rnd.nextFloat() * 1.55f
        val isDark = rnd.nextFloat() < 0.34f
        p.color = if (isDark) {
            ((18 + rnd.nextInt(30)) shl 24) or 0x9E6F30
        } else {
            ((145 + rnd.nextInt(110)) shl 24) or 0xFFFFFF
        }
        c.drawCircle(bx, by, br, p)
    }
    c.restore()

    // 5. Delicate wet golden-white froth tendrils hanging just under the beer-foam interface
    for (i in 0 until 110) {
        val bx = rnd.nextFloat() * w
        val by = bottomEdgeY(bx) + rnd.nextFloat() * 28f - 5f
        val br = 1.5f + rnd.nextFloat() * 4.8f
        val a = (62 + rnd.nextInt(100)).coerceIn(45, 165)
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.shader = RadialGradient(
                x, y, r * 1.32f,
                intArrayOf((a shl 24) or 0xFFF7E2, 0x00F8DC94),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x, y, r * 1.32f, p)
        }
    }
    p.shader = null

    return bmp
}

/**
 * Pre-bakes crisp high-resolution (420x740) iBeer / Belgian-glass FOAM LACING:
 * organic translucent white-cream froth streaks, clinging sip rings, and crisp micro-bubble clusters
 * revealed on the exposed glass walls above the beer as you drink it down!
 */
private fun bakeFoamLacingBitmap(w: Int = 420, h: Int = 740): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val rnd = Random(77441122)

    // 1. Horizontal drinking-sip lacing bands (clinging rings left behind per gulp!)
    for (band in 0 until 10) {
        val bandY = h * (0.06f + band * 0.095f) + (rnd.nextFloat() - 0.5f) * 18f
        val segments = 18 + rnd.nextInt(12)
        for (s in 0 until segments) {
            val sx = rnd.nextFloat() * w
            val sy = bandY + (rnd.nextFloat() - 0.5f) * 26f
            val rx = 8f + rnd.nextFloat() * 26f
            val ry = 3.0f + rnd.nextFloat() * 9.5f
            val a = (48 + rnd.nextInt(72)).coerceIn(38, 125)
            p.shader = RadialGradient(
                sx, sy, rx,
                intArrayOf((a shl 24) or 0xFFFDF5, ((a * 5 / 9) shl 24) or 0xF6EAD0, 0x00F6EAD0),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.save()
            c.translate(sx, sy)
            c.scale(1f, ry / rx)
            c.drawCircle(0f, 0f, rx, p)
            c.restore()
        }
    }
    p.shader = null

    // 2. Crisp clinging micro-bubble foam streaks & foam lace islands
    for (i in 0 until 340) {
        val bx = rnd.nextFloat() * w
        val by = rnd.nextFloat() * h
        val edgeBoost = 0.72f + abs((bx / w) - 0.5f) * 0.85f
        val br = (1.1f + rnd.nextFloat() * 3.6f) * edgeBoost
        val a = ((54 + rnd.nextInt(98)) * edgeBoost.coerceAtMost(1.3f)).toInt().coerceIn(42, 168)
        p.color = (a shl 24) or 0xFFFFFAF0.toInt()
        c.drawCircle(bx, by, br, p)
        if (br > 2.2f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 0.8f
            p.color = ((a / 2) shl 24) or 0xC89E5C
            c.drawCircle(bx, by, br, p)
            p.style = Paint.Style.FILL
        }
    }

    // 3. Delicate downward translucent foam lace drip trails
    p.style = Paint.Style.STROKE
    p.strokeCap = Paint.Cap.ROUND
    for (i in 0 until 34) {
        val dx = rnd.nextFloat() * w
        val dy = rnd.nextFloat() * (h * 0.85f)
        val len = 18f + rnd.nextFloat() * 48f
        p.strokeWidth = 1.4f + rnd.nextFloat() * 2.4f
        p.shader = LinearGradient(
            dx, dy, dx, dy + len,
            intArrayOf(0x58FFFDF4, 0x1EFFF6DC, 0x00FFF6DC),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawLine(dx, dy, dx + (rnd.nextFloat() - 0.5f) * 4f, dy + len, p)
    }
    p.shader = null

    return bmp
}

/**
 * Pre-bakes high-resolution (420x740) chilled pint-glass edge reflections, crisp micro-condensation
 * droplets, and fine cold sweat trails so the screen feels like a frosty pub glass in your hand.
 */
private fun bakeColdGlassOverlayBitmap(w: Int = 420, h: Int = 740): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val rnd = Random(998877)

    // Cylindrical pint-glass side reflections (crisp left specular bar + right soft glass bounce)
    p.shader = LinearGradient(
        0f, 0f, w.toFloat(), 0f,
        intArrayOf(
            0x28451A00, // left glass wall amber rim
            0x24FFF8DC, // left curved glass specular highlight
            0x00FFFFFF,
            0x00FFFFFF,
            0x16FFF0C4, // right subtle rim bounce
            0x2C451A00  // right glass wall amber rim
        ),
        floatArrayOf(0f, 0.07f, 0.19f, 0.81f, 0.93f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = null

    // Razor-crisp tiny chilled condensation beads clinging to the outer glass
    for (i in 0 until 110) {
        val dx = rnd.nextFloat() * w
        val dy = rnd.nextFloat() * h
        val edgeBias = abs((dx / w) - 0.5f) * 2f
        val dr = 0.85f + rnd.nextFloat() * (1.85f + edgeBias * 1.45f)
        p.color = 0x20381600
        c.drawCircle(dx, dy + dr * 0.48f, dr * 0.95f, p)
        p.color = 0x26FFFBF0
        c.drawCircle(dx, dy, dr, p)
        p.color = 0x7AFFFFFF
        c.drawCircle(dx - dr * 0.28f, dy - dr * 0.28f, (dr * 0.34f).coerceAtLeast(0.55f), p)
    }

    // Fine chilled condensation tear tracks running down the outside of the glass
    p.style = Paint.Style.STROKE
    p.strokeCap = Paint.Cap.ROUND
    for (i in 0 until 8) {
        val tx = (0.07f + rnd.nextFloat() * 0.86f) * w
        val ty = (0.10f + rnd.nextFloat() * 0.58f) * h
        val tLen = 48f + rnd.nextFloat() * 88f
        p.strokeWidth = 1.15f
        p.shader = LinearGradient(
            tx, ty, tx, ty + tLen,
            intArrayOf(0x00FFFFFF, 0x20FFFDF2, 0x44FFFFFF),
            floatArrayOf(0f, 0.74f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawLine(tx, ty, tx, ty + tLen, p)
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = 0x62FFFFFF
        c.drawCircle(tx, ty + tLen, 2.0f, p)
        p.style = Paint.Style.STROKE
    }

    return bmp
}

/**
 * Analytical exact 2D area conservation inside the phone screen rectangle [w x h] at any 360° tilt angle.
 * Returns the Y offset of the liquid surface in gravity-aligned coordinates centered at the phone's midpoint
 * such that the submerged area of the screen rectangle equals exactly fillFrac * (w * h).
 */
private fun solveExactGlassSurfaceY(w: Float, h: Float, angleRad: Float, fillFrac: Float): Float {
    val s = abs(sin(angleRad))
    val c = abs(cos(angleRad))
    val pW = w * s
    val pH = h * c
    val a = minOf(pW, pH)
    val b = maxOf(pW, pH).coerceAtLeast(1f)
    val yMax = 0.5f * (a + b)
    val f = fillFrac.coerceIn(0f, 1f)

    val z = if (a < 1e-3f) {
        f * b
    } else {
        val triFrac = 0.5f * a / b
        when {
            f < triFrac -> kotlin.math.sqrt(2f * f * a * b)
            f <= 1f - triFrac -> f * b + 0.5f * a
            else -> (a + b) - kotlin.math.sqrt(2f * (1f - f) * a * b)
        }
    }
    return yMax - z
}

/**
 * Iconic iBeer-inspired fullscreen pint glass simulator overlay:
 * - Real draft pouring stream from top on enable / refill / shake-when-empty
 * - Drink-by-tilting physics (tilt > 42° like lifting a glass to your lips to smoothly drain!)
 * - Persistent Belgian foam lacing clinging to the glass above the receding beer level
 * - Shake-to-foam & frantic CO2 fizz boost when shaking the phone
 * - Exact 360° glass volume conservation + 1D 25-column shallow-water slosh waves
 * - Pre-baked GPU sprites + zero per-frame shader allocations for locked 60 FPS & 0 touch blocking
 */
@Composable
fun BeerScreenOverlay(
    fillLevel: Float = 0.78f,
    bubbleCount: Int = 65,
    accelerometerEnabled: Boolean = true,
    drinkEnabled: Boolean = true,
    refillNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    val targetFill by rememberUpdatedState(fillLevel.coerceIn(0.20f, 0.98f))
    val activeBubbles by rememberUpdatedState(bubbleCount.coerceIn(15, 140))
    val currentAccel by rememberUpdatedState(accelerometerEnabled)
    val currentDrinkEnabled by rememberUpdatedState(drinkEnabled)
    val tiltHolder = rememberBeerTilt(enabled = accelerometerEnabled)

    // 12 nucleation points along the bottom producing crisp rising iBeer champagne streams
    val streamOrigins = remember {
        floatArrayOf(0.09f, 0.17f, 0.25f, 0.33f, 0.41f, 0.48f, 0.55f, 0.63f, 0.71f, 0.79f, 0.86f, 0.93f)
    }
    val bubbles = remember {
        val rnd = Random(13370505)
        List(160) { idx ->
            val inStream = idx < 108
            val sIdx = if (inStream) idx % streamOrigins.size else -1
            val startX = if (inStream) {
                (streamOrigins[sIdx] + (rnd.nextFloat() - 0.5f) * 0.024f).coerceIn(0.03f, 0.97f)
            } else {
                rnd.nextFloat()
            }
            BeerBubble(
                x = startX,
                y = rnd.nextFloat(),
                baseSpeed = if (inStream) 0.16f + rnd.nextFloat() * 0.16f else 0.08f + rnd.nextFloat() * 0.12f,
                radiusDp = if (inStream) 0.72f + rnd.nextFloat() * 1.35f else 1.25f + rnd.nextFloat() * 2.0f,
                wobblePhase = rnd.nextFloat() * 6.283f,
                wobbleFreq = 2.4f + rnd.nextFloat() * 3.0f,
                alpha = if (inStream) 0.56f + rnd.nextFloat() * 0.42f else 0.40f + rnd.nextFloat() * 0.48f,
                streamIndex = sIdx
            )
        }
    }

    // 1D Coupled Shallow-Water Wave Columns across the glass surface (reflective glass walls!)
    val waveCols = 25
    val waveH = remember { FloatArray(waveCols) }
    val waveV = remember { FloatArray(waveCols) }
    val waveNextH = remember { FloatArray(waveCols) }

    // iBeer live simulation state
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var liquidAngleRad by remember { mutableFloatStateOf(0f) }
    var currentFill by remember { mutableFloatStateOf(0f) }
    var peakFill by remember { mutableFloatStateOf(0f) }
    var isPouring by remember { mutableStateOf(true) }
    var foamBoost by remember { mutableFloatStateOf(0.55f) }
    var fizzBoost by remember { mutableFloatStateOf(0.85f) }
    var sloshEnergy by remember { mutableFloatStateOf(0f) }
    var lacingSlide by remember { mutableFloatStateOf(0f) }
    var lacingFade by remember { mutableFloatStateOf(1f) }
    var pourFade by remember { mutableFloatStateOf(1f) }

    // Trigger fresh draft pour whenever user taps "Налить заново"
    LaunchedEffect(refillNonce) {
        if (refillNonce > 0) {
            isPouring = true
            lacingSlide = 0f
            lacingFade = 1f
            foamBoost = (foamBoost + 0.45f).coerceAtMost(1.35f)
            fizzBoost = 1f
        }
    }

    // Smoothly respond when the user drags the fill-level slider
    LaunchedEffect(targetFill) {
        if (!isPouring && abs(targetFill - currentFill) > 0.02f) {
            if (targetFill > currentFill) {
                isPouring = true
            } else {
                currentFill = targetFill
                peakFill = maxOf(peakFill, currentFill)
            }
        }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var angleVel = 0f
        var shakeCooldown = 0f
        var gulpDrainAccum = 0f
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                } else {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                    lastNanos = nanos
                    elapsedSec += dt
                    if (shakeCooldown > 0f) shakeCooldown = (shakeCooldown - dt).coerceAtLeast(0f)

                    // 1. Full 360-degree gravity angle: 0 = upright, +/-PI/2 = sideways, PI = upside down
                    val targetAngle = if (currentAccel) {
                        kotlin.math.atan2(-tiltHolder.gx.toDouble(), tiltHolder.gy.toDouble()).toFloat()
                    } else 0f

                    var delta = targetAngle - liquidAngleRad
                    while (delta > PI.toFloat()) delta -= (2.0 * PI).toFloat()
                    while (delta < -PI.toFloat()) delta += (2.0 * PI).toFloat()

                    // Damped pendulum inertia: liquid lags behind sudden phone tilts then sloshes back!
                    val angularAccel = delta * 30f - angleVel * 5.2f
                    angleVel += angularAccel * dt
                    liquidAngleRad += angleVel * dt
                    while (liquidAngleRad > PI.toFloat()) liquidAngleRad -= (2.0 * PI).toFloat()
                    while (liquidAngleRad < -PI.toFloat()) liquidAngleRad += (2.0 * PI).toFloat()

                    val cosA = cos(liquidAngleRad)
                    val sinA = sin(liquidAngleRad)
                    val tangentialJolt = if (currentAccel) {
                        (tiltHolder.linearAx * cosA + tiltHolder.linearAy * sinA).coerceIn(-2.2f, 2.2f)
                    } else 0f
                    val verticalJolt = if (currentAccel) {
                        (-tiltHolder.linearAx * sinA + tiltHolder.linearAy * cosA).coerceIn(-2.2f, 2.2f)
                    } else 0f
                    val shake = if (currentAccel) tiltHolder.shakeMag else 0f

                    // 2. iBeer Shake Mechanics:
                    //    - Shake when empty (< 16%) -> pour a fresh cold glass!
                    //    - Shake while beer is inside -> whip up extra creamy foam + champagne fizz!
                    if (shake > 1.15f && shakeCooldown <= 0f) {
                        if (!isPouring && currentFill < 0.16f) {
                            isPouring = true
                            lacingSlide = 0f
                            lacingFade = 1f
                            foamBoost = 0.70f
                            fizzBoost = 1f
                            shakeCooldown = 0.9f
                            AppHapticManager.playTick()
                        } else if (currentFill >= 0.16f) {
                            foamBoost = (foamBoost + (shake - 0.9f) * 0.42f).coerceAtMost(1.45f)
                            fizzBoost = (fizzBoost + 0.55f).coerceAtMost(1.25f)
                            shakeCooldown = 0.18f
                        }
                    }

                    // 3. iBeer Pouring vs Drinking state machine
                    val absTiltDeg = abs(liquidAngleRad) * (180f / PI.toFloat())
                    if (isPouring) {
                        val pourRate = 0.56f
                        currentFill = (currentFill + pourRate * dt).coerceAtMost(targetFill)
                        peakFill = currentFill
                        lacingSlide = 0f
                        lacingFade = 1f
                        pourFade = (pourFade + dt * 5f).coerceAtMost(1f)
                        foamBoost = (foamBoost + dt * 0.24f).coerceAtMost(0.90f)
                        fizzBoost = (fizzBoost + dt * 0.6f).coerceAtMost(1.0f)
                        if (currentFill >= targetFill - 0.002f) {
                            currentFill = targetFill
                            isPouring = false
                        }
                    } else {
                        pourFade = (pourFade - dt * 4.5f).coerceAtLeast(0f)

                        // Drink-by-tilting: tilt past 42° like bringing the phone lip to your mouth!
                        if (currentDrinkEnabled && currentAccel && currentFill > 0.003f && absTiltDeg > 42f) {
                            val drinkPower = ((absTiltDeg - 42f) / 68f).coerceIn(0.08f, 1.38f)
                            val drained = drinkPower * 0.24f * dt
                            currentFill = (currentFill - drained).coerceAtLeast(0f)
                            gulpDrainAccum += drained
                            if (gulpDrainAccum >= 0.16f) {
                                gulpDrainAccum = 0f
                                AppHapticManager.playTick()
                            }
                        } else {
                            gulpDrainAccum = 0f
                        }

                        // Foam settles gracefully back to normal collar height over ~7s
                        foamBoost = (foamBoost - dt * 0.14f).coerceAtLeast(0f)
                        fizzBoost = (fizzBoost - dt * 0.25f).coerceAtLeast(0f)

                        // Clinging foam lacing slowly slides & softly fades over time when exposed
                        if (peakFill > currentFill + 0.02f) {
                            lacingSlide = (lacingSlide + dt * 0.0045f).coerceAtMost(0.14f)
                            lacingFade = (lacingFade - dt * 0.012f).coerceAtLeast(0.28f)
                        }
                    }

                    val agitation = (
                        abs(angleVel) * 0.55f +
                            abs(tangentialJolt) * 1.45f +
                            abs(verticalJolt) * 0.85f +
                            (if (isPouring) 0.9f else 0f)
                        ).coerceIn(0f, 3.8f)
                    sloshEnergy = (sloshEnergy * (1f - dt * 2.2f) + agitation * dt * 2.2f).coerceIn(0f, 2.6f)

                    // 4. Solve 1D shallow-water spring-coupled wave equation with reflective glass boundaries
                    val subSteps = 2
                    val subDt = dt / subSteps
                    val kTension = 16.5f
                    val kDamping = 2.4f
                    val kSpread = 28.0f
                    val sloshDrive = (tangentialJolt * 260f - angleVel * 48f).coerceIn(-380f, 380f)
                    val centerCol = waveCols / 2

                    repeat(subSteps) {
                        for (i in 0 until waveCols) {
                            val u = i.toFloat() / (waveCols - 1) - 0.5f
                            val left = if (i > 0) waveH[i - 1] else waveH[i]
                            val right = if (i < waveCols - 1) waveH[i + 1] else waveH[i]
                            val rippleExc = sin((u * 7.0 + elapsedSec * 5.2).toDouble()).toFloat() * abs(verticalJolt) * 32f
                            // Live splash crater where the draft pouring stream hits the rising surface!
                            val pourSplash = if (isPouring && abs(i - centerCol) <= 2) {
                                val dist = abs(i - centerCol)
                                val pulse = sin((elapsedSec * 22.0 + dist * 1.7).toDouble()).toFloat()
                                (if (dist == 0) -85f else 55f) + pulse * 65f
                            } else 0f
                            val force = -kTension * waveH[i] - kDamping * waveV[i] +
                                kSpread * (left + right - 2f * waveH[i]) +
                                sloshDrive * u + rippleExc + pourSplash
                            waveV[i] = (waveV[i] + force * subDt).coerceIn(-220f, 220f)
                            waveNextH[i] = (waveH[i] + waveV[i] * subDt).coerceIn(-34f, 34f)
                        }
                        var sum = 0f
                        for (i in 0 until waveCols) sum += waveNextH[i]
                        val mean = sum / waveCols
                        for (i in 0 until waveCols) waveH[i] = waveNextH[i] - mean
                    }

                    // 5. Advance buoyant sparkling CO2 bubbles accelerating as they rise into the foam
                    val extraFizzCount = (fizzBoost * 34f).toInt()
                    val count = (activeBubbles + extraFizzCount).coerceAtMost(bubbles.size)
                    val fizzSpeedMult = 1f + fizzBoost * 0.85f
                    for (i in 0 until count) {
                        val b = bubbles[i]
                        val accelBoost = 1f + (1f - b.y.coerceIn(0f, 1f)) * 0.72f
                        b.y -= b.baseSpeed * accelBoost * fizzSpeedMult * dt
                        val spread = if (b.streamIndex >= 0) 0.007f else 0.014f
                        b.x += sin((elapsedSec * b.wobbleFreq + b.wobblePhase).toDouble()).toFloat() * spread * dt
                        if (b.y < 0.015f || b.x < 0.01f || b.x > 0.99f) {
                            b.x = if (b.streamIndex >= 0) {
                                (streamOrigins[b.streamIndex] + (Random.nextFloat() - 0.5f) * 0.022f).coerceIn(0.02f, 0.98f)
                            } else {
                                Random.nextFloat()
                            }
                            b.y = 0.96f + Random.nextFloat() * 0.08f
                        }
                    }
                }
            }
        }
    }

    // Pre-baked photorealistic iBeer GPU textures (0 per-frame shader allocations!)
    val bubbleSprite = remember { bakeBeerBubbleBitmap() }
    val foamStripSprite = remember { bakeRealisticFoamStripBitmap() }
    val foamLacingSprite = remember { bakeFoamLacingBitmap() }
    val glassOverlaySprite = remember { bakeColdGlassOverlayBitmap() }

    val liquidPath = remember { AndroidPath() }
    val streamPath = remember { AndroidPath() }
    val liquidPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val backlitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val streamPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val streamCorePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val splashPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val dstRect = remember { RectF() }
    val cachedGrad = remember { floatArrayOf(-1f, -1f, -1f) } // [topY, bottomY, spanX]

    // Reusable 24x2 mesh vertices for zero-allocation GPU wave warping of the foam collar
    val meshCols = waveCols - 1
    val meshRows = 2
    val meshVerts = remember { FloatArray((meshCols + 1) * (meshRows + 1) * 2) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 10f || h <= 10f) return@Canvas
        val dPx = density.coerceAtLeast(1f)
        val t = elapsedSec
        val fillFrac = currentFill.coerceIn(0f, 1.0f)

        val nc = drawContext.canvas.nativeCanvas
        val ang = liquidAngleRad
        val diag = kotlin.math.hypot(w, h)
        val spanX = diag * 0.62f
        val halfProjY = 0.5f * (w * abs(sin(ang)) + h * abs(cos(ang)))
        val bottomEdgeY = halfProjY

        // Foam band thickens naturally during pour & phone shakes, thins cleanly as glass nears empty
        val lowFillScale = (fillFrac / 0.14f).coerceIn(0.28f, 1f)
        val foamBandH = ((58f + foamBoost * 46f + sloshEnergy * 4.5f) * lowFillScale) * dPx
        val baseSurfaceY = solveExactGlassSurfaceY(w, h, ang, fillFrac)
        val gentleRippleAmp = 2.4f * dPx

        fun surfaceYAt(u: Float): Float {
            val fIdx = (u.coerceIn(0f, 1f)) * (waveCols - 1)
            val i0 = fIdx.toInt().coerceIn(0, waveCols - 1)
            val i1 = (i0 + 1).coerceAtMost(waveCols - 1)
            val frac = fIdx - i0
            val physWave = (waveH[i0] * (1f - frac) + waveH[i1] * frac) * dPx
            val ambient = sin((u * 2.4 * PI + t * 2.1).toDouble()).toFloat() * gentleRippleAmp * 0.65f +
                sin((u * 5.1 * PI - t * 2.9).toDouble()).toFloat() * gentleRippleAmp * 0.35f
            return baseSurfaceY + physWave + ambient
        }

        val cols = meshCols
        val leftX = -spanX
        val rightX = spanX
        val widthLocal = rightX - leftX
        val stepX = widthLocal / cols
        val floorY = bottomEdgeY + diag * 0.25f

        // 0. Persistent iBeer Belgian Foam Lacing clinging to the exposed glass strictly above the real tilted waterline!
        val drainedDelta = (peakFill - fillFrac).coerceAtLeast(0f)
        if (drainedDelta > 0.015f) {
            val lacingStrength = (drainedDelta * 4.2f).coerceIn(0f, 1f) * lacingFade
            val peakScreenTopY = (h * (1f - peakFill)).coerceIn(0f, h)
            val angDeg = ang * (180f / PI.toFloat())
            nc.save()
            // Clip in screen space to the region that was previously submerged
            nc.clipRect(0f, peakScreenTopY, w, h)
            // Also clip in gravity-rotated space to strictly ABOVE the current tilted liquid surface
            nc.translate(w * 0.5f, h * 0.5f)
            nc.rotate(angDeg)
            nc.clipRect(leftX, -diag, rightX, baseSurfaceY + foamBandH * 0.08f)
            // Rotate back to draw glass-fixed lacing streaks aligned to the phone glass!
            nc.rotate(-angDeg)
            nc.translate(-w * 0.5f, -h * 0.5f)
            bmpPaint.alpha = (210f * lacingStrength).toInt().coerceIn(0, 215)
            val slidePx = lacingSlide * h
            dstRect.set(0f, slidePx, w, h + slidePx)
            nc.drawBitmap(foamLacingSprite, null, dstRect, bmpPaint)
            nc.restore()
            bmpPaint.alpha = 255
        }

        nc.save()
        nc.translate(w * 0.5f, h * 0.5f)
        nc.rotate(ang * (180f / PI.toFloat()))

        // 1. Live Cylindrical Draft Pouring Stream (iBeer refill stream falling straight down into the glass!)
        if (pourFade > 0.01f && fillFrac < 0.99f) {
            val streamTopY = -halfProjY - 24f * dPx
            val impactY = surfaceYAt(0.5f) + foamBandH * 0.14f
            if (impactY > streamTopY + 8f) {
                val baseHalfW = (13.5f + sin((t * 17.0)).toFloat() * 1.9f) * dPx * pourFade
                val segs = 16
                streamPath.rewind()
                for (s in 0..segs) {
                    val f = s.toFloat() / segs
                    val sy = streamTopY + (impactY - streamTopY) * f
                    val taper = 1.08f - f * 0.30f
                    val wobble = sin((f * 12.0 - t * 26.0)).toFloat() * 3.0f * dPx
                    val sx = -baseHalfW * taper + wobble
                    if (s == 0) streamPath.moveTo(sx, sy) else streamPath.lineTo(sx, sy)
                }
                for (s in segs downTo 0) {
                    val f = s.toFloat() / segs
                    val sy = streamTopY + (impactY - streamTopY) * f
                    val taper = 1.08f - f * 0.30f
                    val wobble = sin((f * 12.0 - t * 26.0 + 0.55)).toFloat() * 3.0f * dPx
                    val sx = baseHalfW * taper + wobble
                    streamPath.lineTo(sx, sy)
                }
                streamPath.close()

                val aEdge = (145f * pourFade).toInt().coerceIn(0, 160)
                val aMid = (210f * pourFade).toInt().coerceIn(0, 215)
                val aGlint = (232f * pourFade).toInt().coerceIn(0, 238)
                streamPaint.shader = LinearGradient(
                    -baseHalfW * 1.15f, 0f, baseHalfW * 1.15f, 0f,
                    intArrayOf(
                        (aEdge shl 24) or 0xC96200,
                        (aMid shl 24) or 0xF5A00A,
                        (aGlint shl 24) or 0xFFF2AA,
                        (aMid shl 24) or 0xF59B08,
                        (aEdge shl 24) or 0xB85200
                    ),
                    floatArrayOf(0f, 0.24f, 0.42f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                nc.drawPath(streamPath, streamPaint)
                streamPaint.shader = null

                // Churning frothy splash bloom + flying foam droplets right where the stream strikes the beer
                val splashR = (46f + sin((t * 21.0)).toFloat() * 7f) * dPx * pourFade
                splashPaint.shader = RadialGradient(
                    0f, impactY, splashR.coerceAtLeast(10f),
                    intArrayOf(
                        (((238f * pourFade).toInt().coerceIn(0, 240)) shl 24) or 0xFFFFFF,
                        (((150f * pourFade).toInt().coerceIn(0, 155)) shl 24) or 0xFFE699,
                        0x00FFE699
                    ),
                    floatArrayOf(0f, 0.44f, 1f),
                    Shader.TileMode.CLAMP
                )
                nc.drawCircle(0f, impactY, splashR, splashPaint)
                splashPaint.shader = null

                streamCorePaint.style = Paint.Style.FILL
                for (dIdx in 0 until 8) {
                    val phase = (t * 4.8f + dIdx * 0.37f) % 1f
                    val side = if (dIdx % 2 == 0) -1f else 1f
                    val spread = (14f + (dIdx % 4) * 11f) * dPx
                    val dx = side * spread * phase
                    val dy = impactY - (34f * dPx * phase * (1f - phase) * 3.8f)
                    val dr = (2.8f + (1f - phase) * 2.4f) * dPx * pourFade
                    streamCorePaint.color = (((190f * (1f - phase) * pourFade).toInt().coerceIn(0, 200)) shl 24) or 0xFFFDF0
                    nc.drawCircle(dx, dy, dr, streamCorePaint)
                }
            }
        }

        if (fillFrac > 0.004f) {
            // 2. Vibrant Sunlit iBeer Amber-Gold Pilsner Body (exact 360° glass volume!)
            liquidPath.rewind()
            liquidPath.moveTo(leftX, floorY)
            liquidPath.lineTo(leftX, surfaceYAt(0f) + foamBandH * 0.16f)
            for (i in 0 until cols) {
                val u0 = i.toFloat() / cols
                val u1 = (i + 1).toFloat() / cols
                val x0 = leftX + i * stepX
                val x1 = leftX + (i + 1) * stepX
                val y0 = surfaceYAt(u0) + foamBandH * 0.16f
                val y1 = surfaceYAt(u1) + foamBandH * 0.16f
                liquidPath.quadTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
            }
            liquidPath.lineTo(rightX, surfaceYAt(1f) + foamBandH * 0.16f)
            liquidPath.lineTo(rightX, floorY)
            liquidPath.close()

            val gradTop = baseSurfaceY - 10f * dPx
            if (abs(gradTop - cachedGrad[0]) > 4f || abs(bottomEdgeY - cachedGrad[1]) > 4f || abs(spanX - cachedGrad[2]) > 4f || liquidPaint.shader == null) {
                cachedGrad[0] = gradTop
                cachedGrad[1] = bottomEdgeY
                cachedGrad[2] = spanX
                liquidPaint.shader = LinearGradient(
                    0f, gradTop, 0f, bottomEdgeY,
                    intArrayOf(
                        0xA4FFC41A.toInt(), // crisp vibrant sunlit honey-gold under foam
                        0xAEF59B08.toInt(), // iconic classic iBeer amber-gold lager
                        0xB4D96B02.toInt(), // rich glowing golden-amber mid-body
                        0xBA9A3800.toInt()  // deep toasted amber glass base
                    ),
                    floatArrayOf(0f, 0.26f, 0.68f, 1f),
                    Shader.TileMode.CLAMP
                )
                // Cylindrical backlit pint-glass warm golden glow down the center of the beer
                backlitPaint.shader = LinearGradient(
                    -spanX * 0.52f, 0f, spanX * 0.52f, 0f,
                    intArrayOf(0x00C96200, 0x2CFFD045, 0x48FFE37A, 0x2CFFD045, 0x00C96200),
                    floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            nc.drawPath(liquidPath, liquidPaint)
            nc.drawPath(liquidPath, backlitPaint)

            // 3. Sparkling Rising iBeer CO2 Champagne Streams + Turbulent Fizz Bubbles
            val bCount = (activeBubbles + (fizzBoost * 34f).toInt()).coerceAtMost(bubbles.size)
            val bubbleBandH = (bottomEdgeY - baseSurfaceY).coerceAtLeast(10f)
            for (i in 0 until bCount) {
                val b = bubbles[i]
                val bx = leftX + b.x * widthLocal
                val by = baseSurfaceY + foamBandH * 0.14f + b.y * bubbleBandH
                val surfY = surfaceYAt(b.x.coerceIn(0f, 1f)) + foamBandH * 0.10f
                if (by < surfY || by > bottomEdgeY + 24f) continue
                val pressureGrowth = 0.84f + (1f - b.y.coerceIn(0f, 1f)) * 0.36f
                val halfR = b.radiusDp * dPx * 1.44f * pressureGrowth
                bmpPaint.alpha = (b.alpha * 246f).toInt().coerceIn(55, 250)
                dstRect.set(bx - halfR, by - halfR, bx + halfR, by + halfR)
                nc.drawBitmap(bubbleSprite, null, dstRect, bmpPaint)
            }
            bmpPaint.alpha = 255

            // 4. Silky White 820-Bubble iBeer Foam Collar warped smoothly along live slosh waves!
            val meshStepX = widthLocal / meshCols
            var vi = 0
            for (row in 0..meshRows) {
                val rowFrac = row.toFloat() / meshRows
                for (col in 0..meshCols) {
                    val u = col.toFloat() / meshCols
                    val vx = leftX + col * meshStepX
                    val waveY = surfaceYAt(u)
                    val vy = (waveY - foamBandH * 0.45f) + rowFrac * foamBandH
                    meshVerts[vi++] = vx
                    meshVerts[vi++] = vy
                }
            }
            nc.drawBitmapMesh(
                foamStripSprite,
                meshCols,
                meshRows,
                meshVerts,
                0,
                null,
                0,
                bmpPaint
            )
        }

        nc.restore()

        // 5. Cold Pint-Glass Specular Edges & Chilled Condensation Droplets (screen-aligned glass!)
        val glassAlpha = ((fillFrac * 3.5f).coerceIn(0.35f, 1f) * 215f).toInt().coerceIn(0, 215)
        bmpPaint.alpha = glassAlpha
        dstRect.set(0f, 0f, w, h)
        nc.drawBitmap(glassOverlaySprite, null, dstRect, bmpPaint)
        bmpPaint.alpha = 255
    }
}

/**
 * Pre-bakes a detailed hanging dried vobla/taranka fish sprite (hung tail-up from a wooden clothespin).
 * Rendered once into an offscreen ARGB_8888 Bitmap for zero-allocation 60 FPS swinging on all devices.
 */
private fun bakeDriedFishSprite(variant: Int, widthPx: Int = 92, heightPx: Int = 228): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val cx = widthPx * 0.5f

    // Variant palette tweaks (golden amber vobla, smoky bronze taranka, silvery dried bream)
    val dorsalColor = when (variant % 3) {
        0 -> 0xFF6B4C2A.toInt()
        1 -> 0xFF5A4329.toInt()
        else -> 0xFF5E533E.toInt()
    }
    val flankColor = when (variant % 3) {
        0 -> 0xFFCFA265.toInt()
        1 -> 0xFFC28E4C.toInt()
        else -> 0xFFC9B48C.toInt()
    }
    val bellyColor = when (variant % 3) {
        0 -> 0xFFE8D09E.toInt()
        1 -> 0xFFE2BE82.toInt()
        else -> 0xFFE9DEC4.toInt()
    }
    val finColor = 0xCC9C7240.toInt()

    // 1. Wooden Clothespin clipping the tail at top
    val pinW = widthPx * 0.22f
    val pinH = heightPx * 0.13f
    p.color = 0xFFD0A46C.toInt()
    c.drawRoundRect(RectF(cx - pinW * 0.5f, 2f, cx + pinW * 0.5f, pinH), 4f, 4f, p)
    p.color = 0xFF9C7242.toInt()
    p.style = Paint.Style.STROKE
    p.strokeWidth = 2f
    c.drawRoundRect(RectF(cx - pinW * 0.5f, 2f, cx + pinW * 0.5f, pinH), 4f, 4f, p)
    // Metal spring wire on clothespin
    p.color = 0xFF777B80.toInt()
    p.strokeWidth = 2.6f
    c.drawLine(cx - pinW * 0.52f, pinH * 0.52f, cx + pinW * 0.52f, pinH * 0.52f, p)
    p.style = Paint.Style.FILL

    // 2. Forked Tail Fin (top, pinched inside clothespin)
    val tailTopY = pinH * 0.72f
    val tailBaseY = heightPx * 0.26f
    val tailPath = AndroidPath().apply {
        moveTo(cx - widthPx * 0.06f, tailBaseY)
        lineTo(cx - widthPx * 0.26f, tailTopY + 6f)
        quadTo(cx - widthPx * 0.10f, tailTopY + 12f, cx, tailTopY + 18f)
        quadTo(cx + widthPx * 0.10f, tailTopY + 12f, cx + widthPx * 0.26f, tailTopY + 6f)
        lineTo(cx + widthPx * 0.06f, tailBaseY)
        close()
    }
    p.color = finColor
    c.drawPath(tailPath, p)

    // 3. Dorsal & Pectoral Dried Fins (protruding from body sides)
    val dorsalFin = AndroidPath().apply {
        moveTo(cx - widthPx * 0.14f, heightPx * 0.44f)
        quadTo(cx - widthPx * 0.40f, heightPx * 0.52f, cx - widthPx * 0.28f, heightPx * 0.65f)
        lineTo(cx - widthPx * 0.16f, heightPx * 0.63f)
        close()
    }
    val pectoralFin = AndroidPath().apply {
        moveTo(cx + widthPx * 0.15f, heightPx * 0.64f)
        quadTo(cx + widthPx * 0.36f, heightPx * 0.70f, cx + widthPx * 0.22f, heightPx * 0.80f)
        lineTo(cx + widthPx * 0.14f, heightPx * 0.76f)
        close()
    }
    p.color = finColor
    c.drawPath(dorsalFin, p)
    c.drawPath(pectoralFin, p)

    // 4. Dried Fish Body Silhouette (tapered tail -> plump salted midsection -> pointed head down)
    val bodyW = widthPx * (if (variant % 3 == 2) 0.31f else 0.27f)
    val noseY = heightPx * 0.96f
    val bodyPath = AndroidPath().apply {
        moveTo(cx, tailBaseY - 4f)
        // Left dorsal curve (slightly straighter)
        cubicTo(
            cx - bodyW * 0.52f, heightPx * 0.36f,
            cx - bodyW * 1.02f, heightPx * 0.56f,
            cx - bodyW * 0.78f, heightPx * 0.79f
        )
        quadTo(cx - bodyW * 0.38f, heightPx * 0.91f, cx, noseY)
        // Right belly curve (fuller golden dried belly)
        quadTo(cx + bodyW * 0.42f, heightPx * 0.91f, cx + bodyW * 0.86f, heightPx * 0.77f)
        cubicTo(
            cx + bodyW * 1.12f, heightPx * 0.55f,
            cx + bodyW * 0.58f, heightPx * 0.36f,
            cx, tailBaseY - 4f
        )
        close()
    }

    // Horizontal dorsal-to-belly golden dried fish gradient
    p.shader = LinearGradient(
        cx - bodyW, heightPx * 0.55f, cx + bodyW, heightPx * 0.55f,
        intArrayOf(dorsalColor, flankColor, bellyColor, 0xFFB8894B.toInt()),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawPath(bodyPath, p)
    p.shader = null

    // 5. Crisp Dried Scale Cross-Hatch Texture (clipped inside body)
    c.save()
    c.clipPath(bodyPath)
    p.color = 0x304E351A
    p.style = Paint.Style.STROKE
    p.strokeWidth = 1.6f
    var y = heightPx * 0.30f
    while (y < heightPx * 0.74f) {
        c.drawLine(cx - bodyW, y, cx + bodyW, y + 14f, p)
        c.drawLine(cx + bodyW, y, cx - bodyW, y + 14f, p)
        y += 10f
    }

    // Translucent golden amber sun-dried sheen along midsection
    p.style = Paint.Style.FILL
    p.shader = RadialGradient(
        cx + bodyW * 0.15f, heightPx * 0.56f, bodyW * 0.95f,
        intArrayOf(0x48FFE8A3, 0x00FFE8A3),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx + bodyW * 0.15f, heightPx * 0.56f, bodyW * 0.95f, p)
    p.shader = null

    // Gill arch separating head from body
    p.style = Paint.Style.STROKE
    p.color = 0xCC4B3219.toInt()
    p.strokeWidth = 2.6f
    val gillPath = AndroidPath().apply {
        moveTo(cx - bodyW * 0.70f, heightPx * 0.75f)
        quadTo(cx, heightPx * 0.70f, cx + bodyW * 0.72f, heightPx * 0.76f)
    }
    c.drawPath(gillPath, p)
    c.restore()

    // Subtle dark body contour
    p.style = Paint.Style.STROKE
    p.color = 0x993E2712.toInt()
    p.strokeWidth = 2.0f
    c.drawPath(bodyPath, p)

    // 6. Fish Eye & Mouth detail near head (bottom)
    p.style = Paint.Style.FILL
    val eyeX = cx + bodyW * 0.18f
    val eyeY = heightPx * 0.85f
    p.color = 0xFFD9C79E.toInt()
    c.drawCircle(eyeX, eyeY, widthPx * 0.072f, p)
    p.color = 0xFF1F160E.toInt()
    c.drawCircle(eyeX, eyeY, widthPx * 0.044f, p)
    p.color = 0xC8FFFFFF.toInt()
    c.drawCircle(eyeX - 1.5f, eyeY - 1.5f, widthPx * 0.016f, p)

    // Subtle mouth notch
    p.style = Paint.Style.STROKE
    p.color = 0xB83B2410.toInt()
    p.strokeWidth = 2.0f
    c.drawLine(cx - 2f, noseY - 5f, cx + 6f, noseY - 9f, p)

    return bmp
}

/**
 * Dried fish ("вобла / таранка") drying on a draped rustic twine rope across the top of the screen
 * in place of the holiday fairy-light garland. Pre-baked sprites -> 60 FPS zero-allocation on all devices!
 */
@Composable
fun DriedFishGarlandOverlay(
    sizeMultiplier: Float = 1.0f,
    accelerometerEnabled: Boolean = true,
    isLightBackground: Boolean,
    modifier: Modifier = Modifier
) {
    val scaleFactor = sizeMultiplier.coerceIn(0.6f, 1.6f)
    val tiltHolder = rememberBeerTilt(enabled = accelerometerEnabled)
    var phaseSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                } else {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.06f)
                    lastNanos = nanos
                    phaseSec += dt
                }
            }
        }
    }

    val fishSprites = remember {
        Array(3) { idx -> bakeDriedFishSprite(idx) }
    }
    val ropePath = remember { AndroidPath() }
    val ropePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    val bmpPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
    val dstRect = remember { RectF() }
    val cachedGeom = remember { FloatArray(3) }

    val ropeColor = if (isLightBackground) 0xD98B663B.toInt() else 0xE6B58B58.toInt()
    val ropeShadow = if (isLightBackground) 0x2E000000 else 0x66000000
    val canvasHeight = (88f + 36f * scaleFactor).dp

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(canvasHeight)
            .graphicsLayer { }
    ) {
        val w = size.width
        val dPx = density
        val widthDp = w / dPx
        if (widthDp <= 10f) return@Canvas

        val numSwags = round(widthDp / 210f).toInt().coerceIn(2, 5)
        val swagW = w / numSwags
        val peakY = 4f * dPx
        val droop = 18f * dPx

        if (cachedGeom[0] != w || cachedGeom[1] != dPx || cachedGeom[2] != scaleFactor) {
            cachedGeom[0] = w
            cachedGeom[1] = dPx
            cachedGeom[2] = scaleFactor
            ropePath.rewind()
            ropePath.moveTo(0f, peakY)
            for (s in 0 until numSwags) {
                val x0 = s * swagW
                ropePath.quadTo(x0 + swagW * 0.5f, peakY + 2f * droop, x0 + swagW, peakY)
            }
        }

        val nc = drawContext.canvas.nativeCanvas
        val phase = phaseSec
        val gravityLeanDeg = if (accelerometerEnabled) {
            (kotlin.math.atan2(-tiltHolder.gx.toDouble(), tiltHolder.gy.toDouble()).toFloat() * (180f / PI.toFloat())).coerceIn(-55f, 55f)
        } else 0f

        // 1. Rustic braided twine rope (shadow + main cord)
        ropePaint.color = ropeShadow
        ropePaint.strokeWidth = 3.2f * dPx
        nc.drawPath(ropePath, ropePaint)

        ropePaint.color = ropeColor
        ropePaint.strokeWidth = 2.2f * dPx
        nc.drawPath(ropePath, ropePaint)

        // 2. Hanging dried fish clipped along the rope
        val fishCount = round(widthDp / (56f * scaleFactor.coerceAtLeast(0.85f))).toInt().coerceIn(5, 11)
        val baseFishH = (62f * scaleFactor) * dPx
        val baseFishW = baseFishH * (92f / 228f)

        for (i in 0 until fishCount) {
            val u = (i + 0.5f) / fishCount
            val attachX = u * w
            val swagIdx = (u * numSwags).toInt().coerceIn(0, numSwags - 1)
            val localT = (u * numSwags - swagIdx).coerceIn(0f, 1f)
            val attachY = peakY + 4f * droop * localT * (1f - localT)

            val sizeJitter = when (i % 3) {
                0 -> 1.04f
                1 -> 0.90f
                else -> 0.98f
            }
            val fW = baseFishW * sizeJitter
            val fH = baseFishH * sizeJitter

            // Gentle breeze pendulum sway + phone tilt gravity lean
            val breezeDeg = sin((phase * 1.35f + i * 1.15f).toDouble()).toFloat() * 5.2f +
                sin((phase * 0.72f + i * 2.1f).toDouble()).toFloat() * 2.4f
            val totalAngleDeg = breezeDeg + gravityLeanDeg

            nc.save()
            nc.translate(attachX, attachY - 3f * dPx)
            nc.rotate(totalAngleDeg)
            dstRect.set(-fW * 0.5f, 0f, fW * 0.5f, fH)
            nc.drawBitmap(fishSprites[i % fishSprites.size], null, dstRect, bmpPaint)
            nc.restore()
        }
    }
}
