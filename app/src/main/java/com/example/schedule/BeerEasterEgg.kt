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
    var x: Float,          // 0..1 across local gravity width
    var y: Float,          // 0..1 (0 = foam surface, 1 = bottom)
    var baseSpeed: Float,  // fraction of height per sec
    val radiusDp: Float,
    val wobblePhase: Float,
    val wobbleFreq: Float,
    val alpha: Float,
    val streamIndex: Int   // -1 = free bubble, 0..7 = rising carbonation column
)

private class BeerTiltHolder(
    @Volatile var gx: Float = 0f,
    @Volatile var gy: Float = 1f,
    @Volatile var linearAx: Float = 0f,
    @Volatile var linearAy: Float = 0f
)

@Composable
private fun rememberBeerTilt(enabled: Boolean): BeerTiltHolder {
    val context = LocalContext.current
    val holder = remember { BeerTiltHolder(0f, 1f, 0f, 0f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(enabled, context, lifecycleOwner) {
        if (!enabled) {
            holder.gx = 0f
            holder.gy = 1f
            holder.linearAx = 0f
            holder.linearAy = 0f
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
                val rawGx = (-v[0] / 9.81f).coerceIn(-2.5f, 2.5f)
                val rawGy = (v[1] / 9.81f).coerceIn(-2.5f, 2.5f)

                // High-pass linear acceleration (hand shakes & sideways glass jolts!)
                holder.linearAx = (rawGx - smoothGx).coerceIn(-2.2f, 2.2f)
                holder.linearAy = (rawGy - smoothGy).coerceIn(-2.2f, 2.2f)

                // Low-pass gravity direction
                smoothGx += (rawGx.coerceIn(-1.2f, 1.2f) - smoothGx) * 0.22f
                smoothGy += (rawGy.coerceIn(-1.2f, 1.2f) - smoothGy) * 0.22f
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
 * Photorealistic refractive CO2 bubble sprite:
 * dark golden bottom refraction meniscus + bright champagne rim + crisp pinpoint specular gleam.
 */
private fun bakeBeerBubbleBitmap(sizePx: Int = 32): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val r = sizePx * 0.40f
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    // Subtle dark amber underside shadow/refraction
    p.shader = RadialGradient(
        cx, cy + r * 0.22f, r * 1.05f,
        intArrayOf(0x00000000, 0x266B2F00, 0x558A3E00, 0x008A3E00),
        floatArrayOf(0f, 0.58f, 0.88f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r, p)

    // Luminous translucent golden-white gas sphere rim
    p.shader = RadialGradient(
        cx - r * 0.14f, cy - r * 0.18f, r * 1.04f,
        intArrayOf(0x14FFFDF0, 0x2CFFE89E, 0xCCFFF8DC.toInt(), 0x00FFF8DC),
        floatArrayOf(0f, 0.62f, 0.90f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r, p)

    // Crisp top-left glass-like specular highlight + tiny bottom bounce
    p.shader = null
    p.color = 0xF5FFFFFF.toInt()
    c.drawCircle(cx - r * 0.30f, cy - r * 0.32f, r * 0.22f, p)
    p.color = 0x66FFE8A0
    c.drawCircle(cx + r * 0.22f, cy + r * 0.28f, r * 0.13f, p)
    return bmp
}

/**
 * Pre-bakes a high-detail 512x168 photorealistic cellular beer foam head strip (seamless horizontally)
 * with 700+ layered creamy micro-bubbles, warm golden wet meniscus, frothy subsurface shading, and
 * delicate lacing tendrils. Warped in real time with Canvas.drawBitmapMesh for 60 FPS sloshing!
 */
private fun bakeRealisticFoamStripBitmap(w: Int = 512, h: Int = 168): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val rnd = Random(20260711)

    // Organic billowing top contour & soft undulating bottom beer-foam boundary
    fun topEdgeY(x: Float): Float {
        val u = x / w
        val a = 2.0 * PI * u
        return h * 0.21f +
            sin(a * 2.0 + 0.4).toFloat() * 7.5f +
            sin(a * 5.0 - 1.1).toFloat() * 4.5f +
            sin(a * 9.0 + 2.3).toFloat() * 2.5f +
            cos(a * 14.0 + 0.9).toFloat() * 1.6f
    }

    fun bottomEdgeY(x: Float): Float {
        val u = x / w
        val a = 2.0 * PI * u
        return h * 0.72f +
            sin(a * 3.0 + 1.5).toFloat() * 8.0f +
            sin(a * 7.0 - 0.6).toFloat() * 5.0f +
            cos(a * 11.0 + 0.3).toFloat() * 2.5f
    }

    // 1. Soft golden frothy haze fading downward into the beer (eliminates hard cartoon seam!)
    val mistPath = AndroidPath().apply {
        moveTo(0f, topEdgeY(0f) + 12f)
        for (xi in 0..w step 4) {
            lineTo(xi.toFloat(), topEdgeY(xi.toFloat()) + 12f)
        }
        lineTo(w.toFloat(), h.toFloat())
        lineTo(0f, h.toFloat())
        close()
    }
    p.shader = LinearGradient(
        0f, h * 0.50f, 0f, h.toFloat(),
        intArrayOf(0xDDF4DFB6.toInt(), 0x8CECC572.toInt(), 0x2AE2A62C, 0x00D89112),
        floatArrayOf(0f, 0.38f, 0.74f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawPath(mistPath, p)
    p.shader = null

    // 2. Dense creamy foam body silhouette with subsurface ivory-to-cream vertical shading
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
        0f, h * 0.14f, 0f, h * 0.80f,
        intArrayOf(
            0xFAFFFFFF.toInt(), // sunlit snow-white foam cap
            0xF5FFFBF2.toInt(), // dense silky crema
            0xECF6E8CC.toInt(), // warm creamy mid-foam
            0xDCE8CD9B.toInt(), // wet beer-soaked lower foam
            0x90DFB668.toInt()  // golden meniscus transition
        ),
        floatArrayOf(0f, 0.28f, 0.58f, 0.84f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawPath(bodyPath, p)
    p.shader = null

    // Helper to draw wrapped seamlessly across x=0..w
    fun drawBubbleWrapped(bx: Float, by: Float, br: Float, drawFn: (Float, Float, Float) -> Unit) {
        drawFn(bx, by, br)
        if (bx - br < 0f) drawFn(bx + w, by, br)
        if (bx + br > w) drawFn(bx - w, by, br)
    }

    // 3. Billowing organic top crest clouds (soft overlapping creamy mounds along the upper edge)
    for (i in 0 until 46) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val br = 7f + rnd.nextFloat() * 14f
        val by = ty + rnd.nextFloat() * 10f - 2f
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.shader = RadialGradient(
                x - r * 0.22f, y - r * 0.28f, r * 1.18f,
                intArrayOf(0xF8FFFFFF.toInt(), 0xEEFFFDF7.toInt(), 0xC8EAD5B0.toInt(), 0x00EAD5B0),
                floatArrayOf(0f, 0.52f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x, y, r, p)
        }
    }
    p.shader = null

    // 4. Hundreds of real cellular foam bubbles inside the head (large, medium, fine micro-froth)
    c.save()
    c.clipPath(bodyPath)

    // 4a. Soft warm-beige cellular pockets (gives authentic 3D spongey froth depth!)
    for (i in 0 until 130) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val byMax = bottomEdgeY(bx)
        val vFrac = rnd.nextFloat()
        val by = ty + (byMax - ty) * vFrac
        val br = 4.5f + rnd.nextFloat() * 9.5f
        val shadeAlpha = (24 + (vFrac * 44).toInt()).coerceIn(18, 72)
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            // Warm underside pocket shadow
            p.shader = RadialGradient(
                x + r * 0.22f, y + r * 0.25f, r * 1.1f,
                intArrayOf((shadeAlpha shl 24) or 0xA88246, 0x00A88246),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x + r * 0.16f, y + r * 0.18f, r, p)

            // Creamy white bubble dome highlight
            p.shader = RadialGradient(
                x - r * 0.25f, y - r * 0.28f, r * 0.95f,
                intArrayOf(0xD8FFFFFF.toInt(), 0x45FFFBF0, 0x00FFFFFF),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x - r * 0.12f, y - r * 0.14f, r * 0.85f, p)
        }
    }

    // 4b. Crisp medium froth cells with delicate rim outlines (typical of fresh poured lager)
    p.shader = null
    for (i in 0 until 240) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val byMax = bottomEdgeY(bx)
        val vFrac = rnd.nextFloat()
        val by = ty + (byMax - ty) * vFrac
        val br = 1.8f + rnd.nextFloat() * 4.4f
        val rimA = (28 + (vFrac * 48).toInt()).coerceIn(22, 82)
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = 0.85f
            p.color = (rimA shl 24) or 0x9C753C
            c.drawCircle(x, y, r, p)
            p.style = Paint.Style.FILL
            p.color = 0xC8FFFFFF.toInt()
            c.drawCircle(x - r * 0.28f, y - r * 0.28f, (r * 0.34f).coerceAtLeast(0.7f), p)
        }
    }

    // 4c. Fine micro-froth pinprick speckles (340 micro bubbles for silky realistic grain)
    p.style = Paint.Style.FILL
    for (i in 0 until 340) {
        val bx = rnd.nextFloat() * w
        val ty = topEdgeY(bx)
        val byMax = bottomEdgeY(bx)
        val by = ty + (byMax - ty) * rnd.nextFloat()
        val br = 0.7f + rnd.nextFloat() * 1.5f
        val isDark = rnd.nextFloat() < 0.38f
        p.color = if (isDark) {
            ((18 + rnd.nextInt(30)) shl 24) or 0x8F6830
        } else {
            ((120 + rnd.nextInt(125)) shl 24) or 0xFFFFFF
        }
        c.drawCircle(bx, by, br, p)
    }
    c.restore()

    // 5. Delicate wet golden foam lacing wisps hanging just below the beer-foam interface
    for (i in 0 until 55) {
        val bx = rnd.nextFloat() * w
        val by = bottomEdgeY(bx) + rnd.nextFloat() * 24f - 4f
        val br = 1.4f + rnd.nextFloat() * 4.5f
        val a = (55 + rnd.nextInt(95)).coerceIn(40, 155)
        drawBubbleWrapped(bx, by, br) { x, y, r ->
            p.shader = RadialGradient(
                x, y, r * 1.3f,
                intArrayOf((a shl 24) or 0xFFF2D6, 0x00F6DC9E),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x, y, r * 1.3f, p)
        }
    }
    p.shader = null

    return bmp
}

/**
 * Pre-bakes subtle cold-glass condensation micro-droplets and curved glass edge reflections
 * so the screen feels like looking straight through a chilled pint glass.
 */
private fun bakeColdGlassOverlayBitmap(w: Int = 270, h: Int = 480): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val rnd = Random(998877)

    // Subtle cylindrical pint-glass side reflections (left bright highlight + right soft bounce)
    p.shader = LinearGradient(
        0f, 0f, w.toFloat(), 0f,
        intArrayOf(
            0x303D1800, // left glass wall amber depth
            0x1EFFF6D6, // left curved specular gleam
            0x00FFFFFF,
            0x00FFFFFF,
            0x14FFEFC2, // right subtle glass bounce
            0x343D1800  // right glass wall amber depth
        ),
        floatArrayOf(0f, 0.09f, 0.22f, 0.78f, 0.91f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = null

    // Tiny chilled glass condensation droplets clinging to the outer surface
    for (i in 0 until 75) {
        val dx = rnd.nextFloat() * w
        val dy = rnd.nextFloat() * h
        // Slightly denser near glass edges
        val edgeBias = abs((dx / w) - 0.5f) * 2f
        val dr = (1.1f + rnd.nextFloat() * (2.6f + edgeBias * 1.8f))
        // Tiny downward shadow under droplet
        p.color = 0x22381600
        c.drawCircle(dx, dy + dr * 0.45f, dr * 0.95f, p)
        // Translucent chilled water bead
        p.color = 0x24FFF9E8
        c.drawCircle(dx, dy, dr, p)
        // Pinpoint specular glint on droplet
        p.color = 0x62FFFFFF
        c.drawCircle(dx - dr * 0.28f, dy - dr * 0.28f, (dr * 0.32f).coerceAtLeast(0.6f), p)
    }

    return bmp
}

/**
 * Photorealistic fullscreen beer-with-foam Easter egg overlay.
 * - Full 360-degree accelerometer gravity + damped spring slosh physics
 * - Cylindrical backlit Pilsner/Lager glass lighting + chilled glass condensation droplets
 * - Nucleated rising carbonation bubble streams floating strictly against gravity into the foam
 * - 700-bubble pre-baked creamy foam head warped smoothly along live slosh waves via GPU drawBitmapMesh
 */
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

@Composable
fun BeerScreenOverlay(
    fillLevel: Float = 0.78f,
    bubbleCount: Int = 65,
    accelerometerEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val targetFill by rememberUpdatedState(fillLevel.coerceIn(0.20f, 0.98f))
    val activeBubbles by rememberUpdatedState(bubbleCount.coerceIn(15, 130))
    val currentAccel by rememberUpdatedState(accelerometerEnabled)
    val tiltHolder = rememberBeerTilt(enabled = accelerometerEnabled)

    // Smooth pouring fill-up animation on enable
    val pourAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pourAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
        )
    }

    // 8 nucleation points along the bottom producing realistic rising champagne-like bubble streams
    val streamOrigins = remember {
        floatArrayOf(0.14f, 0.25f, 0.37f, 0.48f, 0.57f, 0.68f, 0.79f, 0.88f)
    }
    val bubbles = remember {
        val rnd = Random(13370505)
        List(140) { idx ->
            val inStream = idx < 84
            val sIdx = if (inStream) idx % streamOrigins.size else -1
            val startX = if (inStream) {
                (streamOrigins[sIdx] + (rnd.nextFloat() - 0.5f) * 0.03f).coerceIn(0.03f, 0.97f)
            } else {
                rnd.nextFloat()
            }
            BeerBubble(
                x = startX,
                y = rnd.nextFloat(),
                baseSpeed = if (inStream) 0.14f + rnd.nextFloat() * 0.14f else 0.07f + rnd.nextFloat() * 0.11f,
                radiusDp = if (inStream) 0.85f + rnd.nextFloat() * 1.45f else 1.4f + rnd.nextFloat() * 2.1f,
                wobblePhase = rnd.nextFloat() * 6.283f,
                wobbleFreq = 2.2f + rnd.nextFloat() * 2.8f,
                alpha = if (inStream) 0.52f + rnd.nextFloat() * 0.44f else 0.38f + rnd.nextFloat() * 0.48f,
                streamIndex = sIdx
            )
        }
    }

    // 1D Coupled Shallow-Water Wave Columns across the glass surface (reflective glass walls!)
    val waveCols = 25
    val waveH = remember { FloatArray(waveCols) }
    val waveV = remember { FloatArray(waveCols) }
    val waveNextH = remember { FloatArray(waveCols) }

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
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                    lastNanos = nanos
                    elapsedSec += dt

                    // Full 360-degree gravity angle: 0 = upright, +/-PI/2 = sideways, PI = upside down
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

                    var targetDelta = targetAngle - prevTargetAngle
                    while (targetDelta > PI.toFloat()) targetDelta -= (2.0 * PI).toFloat()
                    while (targetDelta < -PI.toFloat()) targetDelta += (2.0 * PI).toFloat()
                    prevTargetAngle = targetAngle

                    // Project hand linear jolt (shake/move) onto tangent of the liquid surface
                    val cosA = cos(liquidAngleRad)
                    val sinA = sin(liquidAngleRad)
                    val tangentialJolt = if (currentAccel) {
                        (tiltHolder.linearAx * cosA + tiltHolder.linearAy * sinA).coerceIn(-2.0f, 2.0f)
                    } else 0f
                    val verticalJolt = if (currentAccel) {
                        (-tiltHolder.linearAx * sinA + tiltHolder.linearAy * cosA).coerceIn(-2.0f, 2.0f)
                    } else 0f

                    val agitation = (abs(angleVel) * 0.55f + abs(tangentialJolt) * 1.4f + abs(verticalJolt) * 0.8f).coerceIn(0f, 3.8f)
                    sloshEnergy = (sloshEnergy * (1f - dt * 2.2f) + agitation * dt * 2.2f).coerceIn(0f, 2.6f)

                    // Solve 1D shallow-water spring-coupled wave equation with reflective glass boundaries
                    val subSteps = 2
                    val subDt = dt / subSteps
                    val kTension = 16.5f
                    val kDamping = 2.4f
                    val kSpread = 28.0f
                    val sloshDrive = (tangentialJolt * 260f - angleVel * 48f).coerceIn(-380f, 380f)

                    repeat(subSteps) {
                        for (i in 0 until waveCols) {
                            val u = i.toFloat() / (waveCols - 1) - 0.5f // -0.5 left wall .. +0.5 right wall
                            val left = if (i > 0) waveH[i - 1] else waveH[i]
                            val right = if (i < waveCols - 1) waveH[i + 1] else waveH[i]
                            val rippleExc = sin((u * 7.0 + elapsedSec * 5.2).toDouble()).toFloat() * abs(verticalJolt) * 32f
                            val force = -kTension * waveH[i] - kDamping * waveV[i] +
                                kSpread * (left + right - 2f * waveH[i]) +
                                sloshDrive * u + rippleExc
                            waveV[i] = (waveV[i] + force * subDt).coerceIn(-220f, 220f)
                            waveNextH[i] = (waveH[i] + waveV[i] * subDt).coerceIn(-34f, 34f)
                        }
                        // Subtract mean height so the 1D wave strictly conserves liquid volume!
                        var sum = 0f
                        for (i in 0 until waveCols) sum += waveNextH[i]
                        val mean = sum / waveCols
                        for (i in 0 until waveCols) waveH[i] = waveNextH[i] - mean
                    }

                    // Advance buoyant bubbles accelerating slightly as they rise toward the foam
                    val count = activeBubbles.coerceAtMost(bubbles.size)
                    for (i in 0 until count) {
                        val b = bubbles[i]
                        val accelBoost = 1f + (1f - b.y.coerceIn(0f, 1f)) * 0.65f
                        b.y -= b.baseSpeed * accelBoost * dt
                        val spread = if (b.streamIndex >= 0) 0.008f else 0.015f
                        b.x += sin((elapsedSec * b.wobbleFreq + b.wobblePhase).toDouble()).toFloat() * spread * dt
                        if (b.y < 0.02f || b.x < 0.01f || b.x > 0.99f) {
                            b.x = if (b.streamIndex >= 0) {
                                (streamOrigins[b.streamIndex] + (Random.nextFloat() - 0.5f) * 0.024f).coerceIn(0.02f, 0.98f)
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

    // Pre-baked photorealistic GPU textures (0 per-frame shader allocations!)
    val bubbleSprite = remember { bakeBeerBubbleBitmap() }
    val foamStripSprite = remember { bakeRealisticFoamStripBitmap() }
    val glassOverlaySprite = remember { bakeColdGlassOverlayBitmap() }

    val liquidPath = remember { AndroidPath() }
    val liquidPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val backlitPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bmpPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val dstRect = remember { RectF() }
    val cachedGrad = remember { floatArrayOf(-1f, -1f, -1f) } // [topY, bottomY, spanX]

    // Reusable 24x2 mesh vertices for zero-allocation GPU wave warping of the photorealistic foam strip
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
        val fillFrac = (targetFill * pourAnim.value).coerceIn(0f, 1.0f)
        if (fillFrac <= 0.005f) return@Canvas

        val nc = drawContext.canvas.nativeCanvas
        val ang = liquidAngleRad
        val diag = kotlin.math.hypot(w, h)
        val spanX = diag * 0.62f
        val halfProjY = 0.5f * (w * abs(sin(ang)) + h * abs(cos(ang)))
        val bottomEdgeY = halfProjY

        // EXACT volume-conserving liquid level inside the phone's [w x h] glass walls at any 360° angle!
        val foamBandH = (56f + 24f * pourAnim.value + sloshEnergy * 5f) * dPx
        val baseSurfaceY = solveExactGlassSurfaceY(w, h, ang, fillFrac)
        val gentleRippleAmp = 2.6f * dPx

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

        nc.save()
        nc.translate(w * 0.5f, h * 0.5f)
        nc.rotate(ang * (180f / PI.toFloat()))

        // 1. Rich Translucent Czech Pilsner / Golden Lager Body (exact glass volume at 360°)
        liquidPath.rewind()
        liquidPath.moveTo(leftX, floorY)
        liquidPath.lineTo(leftX, surfaceYAt(0f) + foamBandH * 0.18f)
        for (i in 0 until cols) {
            val u0 = i.toFloat() / cols
            val u1 = (i + 1).toFloat() / cols
            val x0 = leftX + i * stepX
            val x1 = leftX + (i + 1) * stepX
            val y0 = surfaceYAt(u0) + foamBandH * 0.18f
            val y1 = surfaceYAt(u1) + foamBandH * 0.18f
            liquidPath.quadTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
        }
        liquidPath.lineTo(rightX, surfaceYAt(1f) + foamBandH * 0.18f)
        liquidPath.lineTo(rightX, floorY)
        liquidPath.close()

        val gradTop = baseSurfaceY - 12f * dPx
        if (abs(gradTop - cachedGrad[0]) > 4f || abs(bottomEdgeY - cachedGrad[1]) > 4f || abs(spanX - cachedGrad[2]) > 4f || liquidPaint.shader == null) {
            cachedGrad[0] = gradTop
            cachedGrad[1] = bottomEdgeY
            cachedGrad[2] = spanX
            liquidPaint.shader = LinearGradient(
                0f, gradTop, 0f, bottomEdgeY,
                intArrayOf(
                    0x8CF9D452.toInt(), // sunlit golden meniscus under foam
                    0x94E89E15.toInt(), // crisp golden lager
                    0x9AC96F07.toInt(), // deep rich amber
                    0xA08E3B02.toInt()  // warm toasted copper bottom
                ),
                floatArrayOf(0f, 0.28f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
            backlitPaint.shader = RadialGradient(
                0f, (gradTop + bottomEdgeY) * 0.48f, ((bottomEdgeY - gradTop) * 0.72f).coerceAtLeast(120f),
                intArrayOf(0x3DFFE98A, 0x1AFFC947, 0x00C86B00),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        nc.drawPath(liquidPath, liquidPaint)
        nc.drawPath(liquidPath, backlitPaint)

        // 2. Nucleated Carbonation Bubble Streams + Free Bubbles (strictly rising against gravity!)
        val bCount = activeBubbles.coerceAtMost(bubbles.size)
        val bubbleBandH = (bottomEdgeY - baseSurfaceY).coerceAtLeast(10f)
        for (i in 0 until bCount) {
            val b = bubbles[i]
            val bx = leftX + b.x * widthLocal
            val by = baseSurfaceY + foamBandH * 0.16f + b.y * bubbleBandH
            val surfY = surfaceYAt(b.x.coerceIn(0f, 1f)) + foamBandH * 0.12f
            if (by < surfY || by > bottomEdgeY + 24f) continue
            val pressureGrowth = 0.85f + (1f - b.y.coerceIn(0f, 1f)) * 0.35f
            val halfR = b.radiusDp * dPx * 1.48f * pressureGrowth
            bmpPaint.alpha = (b.alpha * 242f).toInt().coerceIn(50, 245)
            dstRect.set(bx - halfR, by - halfR, bx + halfR, by + halfR)
            nc.drawBitmap(bubbleSprite, null, dstRect, bmpPaint)
        }
        bmpPaint.alpha = 255

        // 3. Photorealistic 700-Bubble Cellular Foam Head warped along the live shallow-water slosh mesh!
        val meshStepX = widthLocal / meshCols
        var vi = 0
        for (row in 0..meshRows) {
            val rowFrac = row.toFloat() / meshRows
            for (col in 0..meshCols) {
                val u = col.toFloat() / meshCols
                val vx = leftX + col * meshStepX
                val waveY = surfaceYAt(u)
                val vy = (waveY - foamBandH * 0.44f) + rowFrac * foamBandH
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

        nc.restore()

        // 4. Cold Pint-Glass Edge Vignette & Chilled Condensation Droplets (screen-aligned glass walls!)
        bmpPaint.alpha = (210f * pourAnim.value).toInt().coerceIn(0, 215)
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
