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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
    var x: Float,       // 0..1
    var y: Float,       // 0..1 (from top)
    var speed: Float,   // fraction of height per sec
    val radiusDp: Float,
    val wobblePhase: Float,
    val wobbleFreq: Float,
    val alpha: Float
)

private class BeerTiltHolder(
    @Volatile var gx: Float = 0f,
    @Volatile var gy: Float = 1f
)

@Composable
private fun rememberBeerTilt(enabled: Boolean): BeerTiltHolder {
    val context = LocalContext.current
    val holder = remember { BeerTiltHolder(0f, 1f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(enabled, context, lifecycleOwner) {
        if (!enabled) {
            holder.gx = 0f
            holder.gy = 1f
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
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val v = event?.values ?: return
                if (v.size < 3) return
                val rawGx = (-v[0] / 9.81f).coerceIn(-1.2f, 1.2f)
                val rawGy = (v[1] / 9.81f).coerceIn(-1.2f, 1.2f)
                smoothGx += (rawGx - smoothGx) * 0.20f
                smoothGy += (rawGy - smoothGy) * 0.20f
                val mag = kotlin.math.hypot(smoothGx, smoothGy)
                if (mag < 0.16f) {
                    // Phone lying nearly flat on table -> gentle default upright bias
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
                    sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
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

private fun bakeBeerBubbleBitmap(sizePx: Int = 28): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val r = sizePx * 0.42f
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    // Translucent bright effervescent rim
    p.shader = RadialGradient(
        cx, cy, r,
        intArrayOf(0x18FFF9E2, 0x35FFEAA0, 0xB8FFF8DC.toInt(), 0x00FFF8DC),
        floatArrayOf(0f, 0.58f, 0.88f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r, p)

    // Crisp specular pinpoint highlight
    p.shader = null
    p.color = 0xE6FFFFFF.toInt()
    c.drawCircle(cx - r * 0.30f, cy - r * 0.30f, r * 0.24f, p)
    return bmp
}

private fun bakeFoamPuffBitmap(sizePx: Int = 64): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val r = sizePx * 0.46f
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = RadialGradient(
        cx - r * 0.16f, cy - r * 0.24f, r * 1.15f,
        intArrayOf(0xF8FFFFFF.toInt(), 0xF2FFFBF0.toInt(), 0xDCF3E5C8.toInt(), 0x00EAD4A8),
        floatArrayOf(0f, 0.52f, 0.82f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r, p)
    return bmp
}

/**
 * Fullscreen beer-with-foam Easter egg overlay.
 * Zero-allocation 60 FPS rendering: pours smoothly from the bottom up, tilts with the accelerometer,
 * renders golden translucent lager (keeping UI legible), rising CO2 bubbles, and a lush creamy foam head.
 */
@Composable
fun BeerScreenOverlay(
    fillLevel: Float = 0.92f,
    bubbleCount: Int = 65,
    accelerometerEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val targetFill by rememberUpdatedState(fillLevel.coerceIn(0.25f, 1.0f))
    val activeBubbles by rememberUpdatedState(bubbleCount.coerceIn(15, 130))
    val currentAccel by rememberUpdatedState(accelerometerEnabled)
    val tiltHolder = rememberBeerTilt(enabled = accelerometerEnabled)

    // Pouring fill-up animation on enable
    val pourAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pourAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing)
        )
    }

    val bubbles = remember {
        val rnd = Random(13370505)
        List(130) {
            BeerBubble(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                speed = 0.08f + rnd.nextFloat() * 0.16f,
                radiusDp = 1.2f + rnd.nextFloat() * 2.8f,
                wobblePhase = rnd.nextFloat() * 6.283f,
                wobbleFreq = 1.8f + rnd.nextFloat() * 2.4f,
                alpha = 0.45f + rnd.nextFloat() * 0.50f
            )
        }
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var liquidAngleRad by remember { mutableFloatStateOf(0f) }
    var sloshEnergy by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var angleVel = 0f
        var prevTargetAngle = 0f
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                } else {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastNanos = nanos
                    elapsedSec += dt

                    // Full 360-degree gravity angle: 0 = upright, +/-PI/2 = sideways, PI = upside down
                    val targetAngle = if (currentAccel) {
                        kotlin.math.atan2(-tiltHolder.gx.toDouble(), tiltHolder.gy.toDouble()).toFloat()
                    } else 0f

                    // Shortest angular delta (wraps cleanly across +/-PI without spinning)
                    var delta = targetAngle - liquidAngleRad
                    while (delta > PI.toFloat()) delta -= (2.0 * PI).toFloat()
                    while (delta < -PI.toFloat()) delta += (2.0 * PI).toFloat()

                    // Damped spring-pendulum slosh physics
                    val accel = delta * 26f - angleVel * 4.8f
                    angleVel += accel * dt
                    liquidAngleRad += angleVel * dt
                    while (liquidAngleRad > PI.toFloat()) liquidAngleRad -= (2.0 * PI).toFloat()
                    while (liquidAngleRad < -PI.toFloat()) liquidAngleRad += (2.0 * PI).toFloat()

                    // Track tilt agitation to amplify surface ripples when tilting/shaking phone
                    var targetDelta = targetAngle - prevTargetAngle
                    while (targetDelta > PI.toFloat()) targetDelta -= (2.0 * PI).toFloat()
                    while (targetDelta < -PI.toFloat()) targetDelta += (2.0 * PI).toFloat()
                    prevTargetAngle = targetAngle
                    val agitation = (abs(angleVel) * 0.45f + abs(targetDelta / dt) * 0.25f).coerceIn(0f, 3.5f)
                    sloshEnergy = (sloshEnergy * (1f - dt * 2.4f) + agitation * dt * 2.4f).coerceIn(0f, 2.5f)

                    // Advance buoyant bubbles in gravity-aligned local space (0 = top edge, 1 = bottom edge)
                    val count = activeBubbles.coerceAtMost(bubbles.size)
                    for (i in 0 until count) {
                        val b = bubbles[i]
                        b.y -= b.speed * dt
                        b.x += sin((elapsedSec * b.wobbleFreq + b.wobblePhase).toDouble()).toFloat() * 0.012f * dt
                        if (b.y < 0.04f || b.x < 0f || b.x > 1f) {
                            b.x = Random.nextFloat()
                            b.y = 0.96f + Random.nextFloat() * 0.08f
                        }
                    }
                }
            }
        }
    }

    val bubbleSprite = remember { bakeBeerBubbleBitmap() }
    val foamPuffSprite = remember { bakeFoamPuffBitmap() }
    val liquidPath = remember { AndroidPath() }
    val foamBackPath = remember { AndroidPath() }
    val foamFrontPath = remember { AndroidPath() }
    val liquidPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val foamBackPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCF0DFBE.toInt() } }
    val foamFrontPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6FFFDF6.toInt() } }
    val foamHighlightPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8FFFFFF.toInt() } }
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val dstRect = remember { RectF() }
    val cachedGrad = remember { floatArrayOf(-1f, -1f) } // [topY, bottomY]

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
        val fillFrac = (targetFill * pourAnim.value).coerceIn(0f, 1.0f)
        if (fillFrac <= 0.005f) return@Canvas

        val nc = drawContext.canvas.nativeCanvas
        val ang = liquidAngleRad
        val diag = kotlin.math.hypot(w, h)
        val spanX = diag * 0.65f
        val halfProjY = 0.5f * (w * abs(sin(ang)) + h * abs(cos(ang)))
        val topEdgeY = -halfProjY
        val bottomEdgeY = halfProjY
        val totalSpanY = (bottomEdgeY - topEdgeY).coerceAtLeast(100f)

        // Surface sits at exact physical fill level along the live 360-degree gravity axis
        val foamThick = (26f + 16f * pourAnim.value) * dPx
        val baseSurfaceY = bottomEdgeY - totalSpanY * (fillFrac * 0.92f)
        val waveAmp = (5.0f + sloshEnergy * 11.5f) * dPx

        fun surfaceYAt(u: Float): Float {
            val wave = sin((u * 2.2 * PI + t * 2.6).toDouble()).toFloat() * waveAmp * 0.65f +
                sin((u * 4.5 * PI - t * 3.5).toDouble()).toFloat() * waveAmp * 0.35f
            return baseSurfaceY + wave
        }

        val cols = 30
        val leftX = -spanX
        val rightX = spanX
        val widthLocal = rightX - leftX
        val stepX = widthLocal / cols
        val floorY = bottomEdgeY + diag * 0.25f

        nc.save()
        nc.translate(w * 0.5f, h * 0.5f)
        nc.rotate(ang * (180f / PI.toFloat()))

        // 1. Translucent Golden Amber Lager Body (follows 360-degree gravity!)
        liquidPath.rewind()
        liquidPath.moveTo(leftX, floorY)
        liquidPath.lineTo(leftX, surfaceYAt(0f) + foamThick * 0.35f)
        for (i in 0 until cols) {
            val u0 = i.toFloat() / cols
            val u1 = (i + 1).toFloat() / cols
            val x0 = leftX + i * stepX
            val x1 = leftX + (i + 1) * stepX
            val y0 = surfaceYAt(u0) + foamThick * 0.35f
            val y1 = surfaceYAt(u1) + foamThick * 0.35f
            liquidPath.quadTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
        }
        liquidPath.lineTo(rightX, surfaceYAt(1f) + foamThick * 0.35f)
        liquidPath.lineTo(rightX, floorY)
        liquidPath.close()

        val gradTop = baseSurfaceY - 30f * dPx
        if (abs(gradTop - cachedGrad[0]) > 4f || abs(bottomEdgeY - cachedGrad[1]) > 4f || liquidPaint.shader == null) {
            cachedGrad[0] = gradTop
            cachedGrad[1] = bottomEdgeY
            liquidPaint.shader = LinearGradient(
                0f, gradTop, 0f, bottomEdgeY,
                intArrayOf(
                    0x6CF7CA44.toInt(), // bright honey-gold near foam
                    0x75E59A18.toInt(), // classic rich golden lager
                    0x7DC66E09.toInt(), // deep amber body
                    0x829A4805.toInt()  // warm dark copper base
                ),
                floatArrayOf(0f, 0.32f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        nc.drawPath(liquidPath, liquidPaint)

        // 2. Buoyant Sparkling CO2 Bubbles (ALWAYS float directly against gravity straight into the foam!)
        val bCount = activeBubbles.coerceAtMost(bubbles.size)
        val bubbleBandH = (bottomEdgeY - baseSurfaceY).coerceAtLeast(10f)
        for (i in 0 until bCount) {
            val b = bubbles[i]
            val bx = leftX + b.x * widthLocal
            val by = baseSurfaceY + foamThick * 0.32f + b.y * bubbleBandH
            val surfY = surfaceYAt(b.x.coerceIn(0f, 1f)) + foamThick * 0.28f
            if (by < surfY || by > bottomEdgeY + 24f) continue
            val halfR = b.radiusDp * dPx * 1.45f
            bmpPaint.alpha = (b.alpha * 235f).toInt().coerceIn(40, 240)
            dstRect.set(bx - halfR, by - halfR, bx + halfR, by + halfR)
            nc.drawBitmap(bubbleSprite, null, dstRect, bmpPaint)
        }
        bmpPaint.alpha = 255

        // 3. Creamy Layered Beer Foam Head riding perpendicular to gravity
        foamBackPath.rewind()
        foamBackPath.moveTo(leftX, surfaceYAt(0f) + foamThick * 0.85f)
        for (i in 0..cols) {
            val u = i.toFloat() / cols
            val x = leftX + i * stepX
            val ridge = sin((u * 11.0 * PI + 0.7).toDouble()).toFloat() * 4.5f * dPx
            foamBackPath.lineTo(x, surfaceYAt(u) - foamThick * 0.42f + ridge)
        }
        for (i in cols downTo 0) {
            val u = i.toFloat() / cols
            val x = leftX + i * stepX
            val under = sin((u * 7.5 * PI - t * 1.4).toDouble()).toFloat() * 4f * dPx
            foamBackPath.lineTo(x, surfaceYAt(u) + foamThick * 0.72f + under)
        }
        foamBackPath.close()
        nc.drawPath(foamBackPath, foamBackPaint)

        // Creamy foam puffs along the crest
        val puffCount = 20
        for (p in 0..puffCount) {
            val u = p.toFloat() / puffCount
            val px = leftX + u * widthLocal
            val py = surfaceYAt(u) - foamThick * 0.12f + sin((p * 1.7 + t * 0.9).toDouble()).toFloat() * 2.5f * dPx
            val pr = foamThick * (0.64f + 0.22f * abs(sin((p * 2.3).toDouble()).toFloat()))
            bmpPaint.alpha = 232
            dstRect.set(px - pr, py - pr * 0.78f, px + pr, py + pr * 0.72f)
            nc.drawBitmap(foamPuffSprite, null, dstRect, bmpPaint)
        }
        bmpPaint.alpha = 255

        // Front bright creamy foam band
        foamFrontPath.rewind()
        foamFrontPath.moveTo(leftX, surfaceYAt(0f) + foamThick * 0.45f)
        for (i in 0..cols) {
            val u = i.toFloat() / cols
            val x = leftX + i * stepX
            val crest = sin((u * 15.0 * PI + t * 0.6).toDouble()).toFloat() * 3.0f * dPx
            foamFrontPath.lineTo(x, surfaceYAt(u) - foamThick * 0.18f + crest)
        }
        for (i in cols downTo 0) {
            val u = i.toFloat() / cols
            val x = leftX + i * stepX
            val drip = sin((u * 9.0 * PI + 1.2).toDouble()).toFloat() * 5.0f * dPx
            foamFrontPath.lineTo(x, surfaceYAt(u) + foamThick * 0.46f + drip)
        }
        foamFrontPath.close()
        nc.drawPath(foamFrontPath, foamFrontPaint)

        // Micro-foam bubbles embedded inside the creamy head
        for (k in 0 until 28) {
            val u = ((k * 0.036f) + 0.015f).coerceIn(0.015f, 0.985f)
            val fx = leftX + u * widthLocal
            val fy = surfaceYAt(u) + ((k % 3) - 1) * foamThick * 0.14f
            val fr = (1.6f + (k % 4) * 0.9f) * dPx
            nc.drawCircle(fx, fy, fr, foamHighlightPaint)
        }

        nc.restore()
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
