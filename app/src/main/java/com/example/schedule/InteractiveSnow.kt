package com.example.schedule

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

/**
 * Trigger singleton for resetting snowdrift and snowballs from Customization or Shake.
 */
object SnowClearTrigger {
    var version by mutableIntStateOf(0)
    fun clearAll() {
        version += 1
    }
}

private class RealSnowflake(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val depth: Float,
    val baseRadiusDp: Float,
    val baseSpeed: Float,
    val turbFreq: Float,
    val turbPhase: Float,
    val alpha: Float,
    val aspect: Float
)

private class SnowParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var alpha: Float,
    var life: Float,
    var maxLife: Float,
    val canSettle: Boolean
)

private class OrganicSnowball(
    val id: Long,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var angle: Float,
    var grabbed: Boolean = false,
    val seed: Int = Random.nextInt()
) {
    // 28-point organic packed-snow silhouette contour (normalized radii around 1.0)
    val contourRadii: FloatArray
    // Tactile hand-packed snow bumps & dimples (polar coords inside the ball)
    val bumpAngle: FloatArray
    val bumpDist: FloatArray
    val bumpSize: FloatArray
    val bumpIsHighlight: BooleanArray
    // Fine snow-crystal grain specks rotating with the ball
    val grainAngle: FloatArray
    val grainDist: FloatArray
    val grainSize: FloatArray
    val grainShade: FloatArray // <0 shadow speck, >0 bright snow grain
    // Sparkling ice crystal glints that twinkle as the snowball rolls
    val glintAngle: FloatArray
    val glintDist: FloatArray
    val glintPhase: FloatArray
    // Pre-rendered photorealistic packed-snow sprite (192x192 ARGB_8888) for zero-allocation 60/120fps draw
    val sprite: android.graphics.Bitmap

    init {
        val r = Random(seed)
        val p1 = r.nextFloat() * 6.283f
        val p2 = r.nextFloat() * 6.283f
        val p3 = r.nextFloat() * 6.283f
        val p4 = r.nextFloat() * 6.283f
        val pts = 28
        contourRadii = FloatArray(pts) { i ->
            val theta = (i.toFloat() / pts) * (Math.PI.toFloat() * 2f)
            (0.93f +
                0.048f * sin(2f * theta + p1) +
                0.036f * cos(3f * theta + p2) +
                0.026f * sin(5f * theta + p3) +
                0.018f * cos(9f * theta + p4) +
                (r.nextFloat() - 0.5f) * 0.024f).coerceIn(0.84f, 1.04f)
        }

        val bumpCount = 15
        bumpAngle = FloatArray(bumpCount) { r.nextFloat() * 6.283185f }
        bumpDist = FloatArray(bumpCount) { sqrt(r.nextFloat()) * 0.68f }
        bumpSize = FloatArray(bumpCount) { 0.14f + r.nextFloat() * 0.16f }
        bumpIsHighlight = BooleanArray(bumpCount) { it % 2 == 0 }

        val grainCount = 48
        grainAngle = FloatArray(grainCount) { r.nextFloat() * 6.283185f }
        grainDist = FloatArray(grainCount) { sqrt(r.nextFloat()) * 0.84f }
        grainSize = FloatArray(grainCount) { 0.024f + r.nextFloat() * 0.045f }
        grainShade = FloatArray(grainCount) { (r.nextFloat() - 0.45f) * 2f }

        val glintCount = 10
        glintAngle = FloatArray(glintCount) { r.nextFloat() * 6.283185f }
        glintDist = FloatArray(glintCount) { sqrt(r.nextFloat()) * 0.72f }
        glintPhase = FloatArray(glintCount) { r.nextFloat() * 6.283185f }

        val rimCount = 24
        val rimAngle = FloatArray(rimCount) { (it.toFloat() / rimCount) * 6.283185f + (r.nextFloat() - 0.5f) * 0.18f }
        val rimSize = FloatArray(rimCount) { 0.035f + r.nextFloat() * 0.055f }

        sprite = bakeRealisticSnowballBitmap(
            contourRadii = contourRadii,
            bumpAngle = bumpAngle,
            bumpDist = bumpDist,
            bumpSize = bumpSize,
            bumpIsHighlight = bumpIsHighlight,
            grainAngle = grainAngle,
            grainDist = grainDist,
            grainSize = grainSize,
            grainShade = grainShade,
            rimAngle = rimAngle,
            rimSize = rimSize
        )
    }
}

private fun bakeRealisticSnowballBitmap(
    contourRadii: FloatArray,
    bumpAngle: FloatArray,
    bumpDist: FloatArray,
    bumpSize: FloatArray,
    bumpIsHighlight: BooleanArray,
    grainAngle: FloatArray,
    grainDist: FloatArray,
    grainSize: FloatArray,
    grainShade: FloatArray,
    rimAngle: FloatArray,
    rimSize: FloatArray,
    sizePx: Int = 192
): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val r = sizePx * 0.42f
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    val pts = contourRadii.size
    val stepA = (Math.PI.toFloat() * 2f) / pts
    fun ptX(idx: Int): Float {
        val j = ((idx % pts) + pts) % pts
        return cx + cos(j * stepA) * r * contourRadii[j]
    }
    fun ptY(idx: Int): Float {
        val j = ((idx % pts) + pts) % pts
        return cy + sin(j * stepA) * r * contourRadii[j]
    }
    val path = android.graphics.Path()
    path.moveTo((ptX(pts - 1) + ptX(0)) * 0.5f, (ptY(pts - 1) + ptY(0)) * 0.5f)
    for (k in 0 until pts) {
        val x0 = ptX(k); val y0 = ptY(k)
        val x1 = ptX(k + 1); val y1 = ptY(k + 1)
        path.quadTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
    }
    path.close()

    // Base glacial subsurface volume gradient
    paint.shader = android.graphics.RadialGradient(
        cx - r * 0.34f, cy - r * 0.36f, r * 1.48f,
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFFAFCFF.toInt(), 0xFFEAF1F9.toInt(), 0xFFC8D8EB.toInt(), 0xFFB3C7DF.toInt()),
        floatArrayOf(0f, 0.38f, 0.68f, 0.88f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawPath(path, paint)

    // Rim bounce light
    paint.shader = android.graphics.RadialGradient(
        cx - r * 0.12f, cy - r * 0.14f, r * 1.06f,
        intArrayOf(0x00FFFFFF, 0x00FFFFFF, 0x6BE6F0FA.toInt(), 0x4DFFFFFF.toInt()),
        floatArrayOf(0f, 0.72f, 0.94f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawPath(path, paint)

    // Hand-packed dimples & bumps
    for (k in bumpAngle.indices) {
        val a = bumpAngle[k]
        val dist = r * bumpDist[k]
        val br = r * bumpSize[k]
        val bx = cx + cos(a) * dist
        val by = cy + sin(a) * dist
        val shAlpha = if (bumpIsHighlight[k]) 0x3D else 0x52
        paint.shader = android.graphics.RadialGradient(
            bx + br * 0.22f, by + br * 0.24f, br * 1.15f,
            (shAlpha shl 24) or 0x9EB5D1, 0x009EB5D1,
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawCircle(bx + br * 0.22f, by + br * 0.24f, br * 1.15f, paint)

        val hiAlpha = if (bumpIsHighlight[k]) 0xB8 else 0x61
        paint.shader = android.graphics.RadialGradient(
            bx - br * 0.16f, by - br * 0.18f, br * 0.95f,
            (hiAlpha shl 24) or 0xFFFFFF, 0x00FFFFFF,
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawCircle(bx - br * 0.16f, by - br * 0.18f, br * 0.95f, paint)
    }

    // Fine snow-grain specks
    paint.shader = null
    for (k in grainAngle.indices) {
        val a = grainAngle[k]
        val dist = r * grainDist[k]
        val gx = cx + cos(a) * dist
        val gy = cy + sin(a) * dist
        val gr = (r * grainSize[k]).coerceIn(1.2f, 4.5f)
        val shade = grainShade[k]
        paint.color = if (shade < 0f) {
            val alpha = ((-shade * 0.34f).coerceIn(0.06f, 0.32f) * 255).toInt()
            (alpha shl 24) or 0x8FA9C8
        } else {
            val alpha = ((shade * 0.68f).coerceIn(0.15f, 0.70f) * 255).toInt()
            (alpha shl 24) or 0xFFFFFF
        }
        c.drawCircle(gx, gy, gr, paint)
    }

    // Powdery silhouette crumbs
    for (k in rimAngle.indices) {
        val a = rimAngle[k]
        val contourIdx = ((k * pts) / rimAngle.size).coerceIn(0, pts - 1)
        val edgeR = r * contourRadii[contourIdx]
        val rx = cx + cos(a) * edgeR
        val ry = cy + sin(a) * edgeR
        val crumbR = (r * rimSize[k]).coerceIn(1.5f, 5.5f)
        val lit = (-cos(a) * 0.65f - sin(a) * 0.75f).coerceIn(-1f, 1f)
        paint.color = if (lit > -0.1f) 0xE0FAFDFE.toInt() else 0xE0D0DFEE.toInt()
        c.drawCircle(rx, ry, crumbR, paint)
    }

    // Soft top-left diffuse sun highlight
    paint.shader = android.graphics.RadialGradient(
        cx - r * 0.30f, cy - r * 0.32f, r * 0.58f,
        intArrayOf(0x8CFFFFFF.toInt(), 0x24FFFFFF.toInt(), 0x00FFFFFF),
        floatArrayOf(0f, 0.55f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawCircle(cx - r * 0.30f, cy - r * 0.32f, r * 0.58f, paint)
    return bmp
}

private fun safeCoerce(value: Float, minVal: Float, maxVal: Float): Float {
    if (!value.isFinite()) return minVal
    return if (minVal <= maxVal) value.coerceIn(minVal, maxVal) else minVal
}

/**
 * Shared physics state so gestures can be observed on the PARENT container via PointerEventPass.Final
 * (AFTER all buttons/FABs/scrollables handle their own clicks!), while the visual Canvas at zIndex(200f)
 * has ZERO pointerInput and NEVER blocks any button (like "Сессия", bottom bar, cards, or sliders).
 */
private fun bakeSnowflakeSprite(withShadow: Boolean, isLightBg: Boolean, sizePx: Int = 40): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val r = sizePx * 0.28f
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    if (isLightBg) {
        // Wide cool steel-blue halo + compact icy core + subtle rim so falling flakes stand out clearly on white
        p.shader = android.graphics.RadialGradient(
            cx, cy + 0.8f, r * 1.72f,
            intArrayOf(0xB33B526E.toInt(), 0x6E55708F, 0x003B526E),
            floatArrayOf(0f, 0.56f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy + 0.8f, r * 1.72f, p)
        p.shader = android.graphics.RadialGradient(
            cx, cy, r * 1.15f,
            intArrayOf(0xF5EBF3FD.toInt(), 0xE6C6D9EE.toInt(), 0x009BB6D4),
            floatArrayOf(0f, 0.62f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r * 1.15f, p)
        p.shader = null
        p.style = android.graphics.Paint.Style.STROKE
        p.strokeWidth = sizePx * 0.045f
        p.color = 0x7A4F6B8C
        c.drawCircle(cx, cy, r * 0.92f, p)
        return bmp
    }
    if (withShadow) {
        // Stronger soft dark halo for photo/video wallpapers so flakes stay visible over bright regions too
        p.shader = android.graphics.RadialGradient(
            cx, cy + 0.6f, r * 1.72f,
            intArrayOf(0x6E000000, 0x33000000, 0x00000000),
            floatArrayOf(0f, 0.58f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy + 0.6f, r * 1.72f, p)
        p.shader = null
    }
    p.shader = android.graphics.RadialGradient(
        cx, cy, r * 1.70f,
        intArrayOf(0xF5FFFFFF.toInt(), 0xEEFFFFFF.toInt(), 0x3DFFFFFF.toInt(), 0x00FFFFFF),
        floatArrayOf(0f, 0.50f, 0.72f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cy, r * 1.70f, p)
    return bmp
}

private class GravityHolder(
    @Volatile var gx: Float = 0f,
    @Volatile var gy: Float = 1f
)

private object SnowPhysicsBridge {
    const val DRIFT_COLS = 44
    const val MAX_SNOWBALLS = 7

    val lock = Any()
    val driftHeights = FloatArray(DRIFT_COLS) { 0f }
    val backRidgeHeights = FloatArray(DRIFT_COLS) { 0f }
    val particles = mutableListOf<SnowParticle>()
    val snowballs = mutableListOf<OrganicSnowball>()
    var nextBallId = 1L
    @Volatile var canvasWidth = 0f
    @Volatile var canvasHeight = 0f
    @Volatile var densityPx = 3f

    fun groundYAtLocked(xPx: Float): Float {
        val w = canvasWidth.coerceAtLeast(100f)
        val h = canvasHeight.coerceAtLeast(200f)
        val fIdx = safeCoerce((xPx / w) * (DRIFT_COLS - 1), 0f, (DRIFT_COLS - 1).toFloat())
        val i0 = fIdx.toInt().coerceIn(0, DRIFT_COLS - 1)
        val i1 = (i0 + 1).coerceAtMost(DRIFT_COLS - 1)
        val t = fIdx - i0
        val dh = driftHeights[i0] * (1f - t) + driftHeights[i1] * t
        return h - dh
    }

    fun depositSnowLocked(xPx: Float, volumePx: Float, maxDriftPx: Float) {
        val w = canvasWidth.coerceAtLeast(100f)
        val center = ((xPx / w) * (DRIFT_COLS - 1)).toInt().coerceIn(0, DRIFT_COLS - 1)
        val weights = floatArrayOf(0.08f, 0.22f, 0.40f, 0.22f, 0.08f)
        for (offset in -2..2) {
            val idx = center + offset
            if (idx in 0 until DRIFT_COLS) {
                driftHeights[idx] = safeCoerce(
                    driftHeights[idx] + volumePx * weights[offset + 2],
                    0f,
                    maxDriftPx
                )
            }
        }
    }

    /**
     * Consumes snow from the bottom drift and returns the exact collected 2D area in px²
     * so a rolled snowball's area (π·r²) matches the exact amount of snow gathered.
     */
    fun consumeSnowAreaAtLocked(xPx: Float, radiusPx: Float, strength: Float): Float {
        val w = canvasWidth.coerceAtLeast(100f)
        val colW = w / (DRIFT_COLS - 1)
        val cCenter = (xPx / colW).toInt()
        val span = (radiusPx / colW).toInt().coerceAtLeast(1)
        var consumedArea = 0f
        for (i in (cCenter - span).coerceAtLeast(0)..(cCenter + span).coerceAtMost(DRIFT_COLS - 1)) {
            val dist = abs(i - cCenter).toFloat() / span.toFloat()
            val factor = (1f - dist * dist).coerceAtLeast(0f)
            val take = (driftHeights[i] * strength * factor).coerceAtMost(driftHeights[i])
            if (take > 0f) {
                driftHeights[i] = (driftHeights[i] - take).coerceAtLeast(0f)
                consumedArea += take * colW
            }
        }
        return consumedArea
    }

    fun spawnDustLocked(x: Float, y: Float, vxBase: Float, vyBase: Float, count: Int) {
        if (particles.size > 240) return
        val dPx = densityPx.coerceAtLeast(1f)
        repeat(count) {
            particles.add(
                SnowParticle(
                    x = x + (Random.nextFloat() - 0.5f) * 16f,
                    y = y + (Random.nextFloat() - 0.5f) * 10f,
                    vx = vxBase + (Random.nextFloat() - 0.5f) * 190f,
                    vy = vyBase - 40f - Random.nextFloat() * 170f,
                    radius = (1.3f + Random.nextFloat() * 3.1f) * dPx,
                    alpha = 0.65f + Random.nextFloat() * 0.35f,
                    life = 0f,
                    maxLife = 0.55f + Random.nextFloat() * 0.65f,
                    canSettle = true
                )
            )
        }
    }

    fun shatterSnowballLocked(sb: OrganicSnowball) {
        try {
            AppHapticManager.playClick()
        } catch (_: Throwable) {}
        val dPx = densityPx.coerceAtLeast(1f)
        val w = canvasWidth.coerceAtLeast(100f)
        val h = canvasHeight.coerceAtLeast(200f)
        val sizeRatio = safeCoerce((sb.radius / dPx) / 28f, 0.5f, 2.3f)
        val burstCount = (36 + (sizeRatio * 42).toInt()).coerceIn(36, 120)
        repeat(burstCount) {
            if (particles.size < 340) {
                val angle = Random.nextFloat() * (Math.PI.toFloat() * 2f)
                val speed = (360f + Random.nextFloat() * 1200f) * (0.75f + sizeRatio * 0.45f)
                val vx = cos(angle) * speed * 1.15f + (Random.nextFloat() - 0.5f) * 180f
                val vy = sin(angle) * speed - (380f + Random.nextFloat() * 720f)
                particles.add(
                    SnowParticle(
                        x = safeCoerce(sb.x + cos(angle) * Random.nextFloat() * sb.radius * 0.65f, 0f, w),
                        y = safeCoerce(sb.y + sin(angle) * Random.nextFloat() * sb.radius * 0.65f, 0f, h),
                        vx = vx,
                        vy = vy,
                        radius = (1.3f + Random.nextFloat() * (3.2f * sizeRatio)) * dPx,
                        alpha = 0.78f + Random.nextFloat() * 0.22f,
                        life = 0f,
                        maxLife = 1.6f + Random.nextFloat() * 2.0f,
                        canSettle = true
                    )
                )
            }
        }
    }
}

/**
 * Smart non-blocking gesture modifier for snow clearing, snowball rolling, and tap-to-explode.
 * Runs on PointerEventPass.Initial:
 * - Normal taps on buttons (e.g. "Сессия", bottom nav, cards) are NEVER consumed unless tapping directly on a snowball.
 * - Drags starting inside the snowdrift or on a snowball claim the gesture cleanly BEFORE LazyColumn / HorizontalPager
 *   can steal it, so snow clearing and snowball rolling always work effortlessly!
 */
fun Modifier.snowTouchPassthrough(enabled: Boolean): Modifier {
    if (!enabled) return this
    return this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val dPx = SnowPhysicsBridge.densityPx.coerceAtLeast(1f)
            val h = SnowPhysicsBridge.canvasHeight
            val w = SnowPhysicsBridge.canvasWidth
            if (w < 50f || h < 100f) return@awaitEachGesture

            val startX = down.position.x
            val startY = down.position.y
            val minBallRadius = 3.5f * dPx
            val maxBallRadius = 96f * dPx
            var collectedSeedArea = 0f

            var activeBall: OrganicSnowball? = null
            var startedOnBall = false
            var inSnowZone = false

            synchronized(SnowPhysicsBridge.lock) {
                activeBall = SnowPhysicsBridge.snowballs.lastOrNull { sb ->
                    val hitR = sb.radius + 26f * dPx
                    (sb.x - startX).pow(2) + (sb.y - startY).pow(2) <= hitR.pow(2)
                }
                if (activeBall != null) {
                    startedOnBall = true
                }
                val localGround = SnowPhysicsBridge.groundYAtLocked(startX)
                // Always responsive across the bottom snow band (even when snowdrift is still thin) across all tabs
                val topEdge = minOf(localGround - 34f * dPx, h - 54f * dPx)
                inSnowZone = startY >= topEdge
            }

            if (!startedOnBall && !inSnowZone) return@awaitEachGesture

            // Do NOT consume down — let normal taps on buttons ("Сессия", bottom bar) pass through untouched!
            var totalDrag = 0f
            var maxMove = 0f
            var claimedDrag = false
            var lastVx = 0f
            var lastVy = 0f
            var lastTime = System.nanoTime()
            val pointerId = down.id

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                if (!change.pressed) {
                    synchronized(SnowPhysicsBridge.lock) {
                        val ball = activeBall
                        if (ball != null) {
                            ball.grabbed = false
                            if (startedOnBall && maxMove < 20f * dPx) {
                                // Direct tap on a snowball -> explode across the whole screen!
                                SnowPhysicsBridge.shatterSnowballLocked(ball)
                                SnowPhysicsBridge.snowballs.remove(ball)
                                change.consume()
                            } else if (claimedDrag) {
                                ball.vx = safeCoerce(lastVx, -1250f, 1250f)
                                ball.vy = safeCoerce(lastVy, -1350f, 700f)
                                if (hypot(lastVx, lastVy) > 1450f) {
                                    SnowPhysicsBridge.shatterSnowballLocked(ball)
                                    SnowPhysicsBridge.snowballs.remove(ball)
                                }
                                change.consume()
                            }
                        } else if (claimedDrag) {
                            change.consume()
                        }
                    }
                    break
                }

                val delta = change.positionChange()
                val step = hypot(delta.x, delta.y)
                if (step < 0.4f) continue

                val now = System.nanoTime()
                val dt = safeCoerce((now - lastTime) / 1_000_000_000f, 0.004f, 0.05f)
                lastTime = now
                lastVx = delta.x / dt
                lastVy = delta.y / dt
                totalDrag += step
                val gxPos = change.position.x
                val gyPos = change.position.y
                maxMove = maxOf(maxMove, hypot(gxPos - startX, gyPos - startY))

                // Wait for tiny drag threshold so quick taps on "Сессия" or nav buttons NEVER get hijacked
                if (!claimedDrag) {
                    if (maxMove < 7f * dPx) continue
                    // If user is clearly doing a vertical scroll starting above the snow surface, let LazyColumn scroll!
                    val dxTotal = abs(gxPos - startX)
                    val dyTotal = abs(gyPos - startY)
                    if (!startedOnBall && dyTotal > dxTotal * 1.45f) {
                        val localGroundNow = synchronized(SnowPhysicsBridge.lock) {
                            SnowPhysicsBridge.groundYAtLocked(startX)
                        }
                        if (startY < localGroundNow + 4f * dPx) {
                            return@awaitEachGesture
                        }
                    }
                    claimedDrag = true
                }

                // We own this snow drag — consume BEFORE HorizontalPager / LazyColumn can steal it!
                change.consume()

                synchronized(SnowPhysicsBridge.lock) {
                    val curW = SnowPhysicsBridge.canvasWidth.coerceAtLeast(100f)
                    val curH = SnowPhysicsBridge.canvasHeight.coerceAtLeast(200f)
                    val localGround = SnowPhysicsBridge.groundYAtLocked(gxPos)
                    val ball = activeBall
                    if (ball != null) {
                        ball.grabbed = true
                        ball.x = safeCoerce(gxPos, ball.radius, curW - ball.radius)
                        ball.y = safeCoerce(gyPos, ball.radius, curH - ball.radius)
                        ball.angle += (delta.x + delta.y * 0.25f) / ball.radius.coerceAtLeast(minBallRadius)
                        if (gyPos + ball.radius >= localGround - 28f * dPx) {
                            if (ball.radius < maxBallRadius) {
                                val gatheredArea = SnowPhysicsBridge.consumeSnowAreaAtLocked(
                                    gxPos,
                                    ball.radius.coerceAtLeast(22f * dPx),
                                    0.32f
                                )
                                if (gatheredArea > 0.01f) {
                                    // Exact area conservation: π·r_new² = π·r_old² + gatheredArea
                                    val newR = sqrt(ball.radius * ball.radius + gatheredArea / Math.PI.toFloat())
                                    ball.radius = safeCoerce(newR, minBallRadius, maxBallRadius)
                                    if (Random.nextFloat() < 0.45f) {
                                        SnowPhysicsBridge.spawnDustLocked(gxPos, localGround, lastVx * 0.35f, -40f, 1)
                                    }
                                }
                            }
                        }
                    } else if (inSnowZone) {
                        val sweptArea = SnowPhysicsBridge.consumeSnowAreaAtLocked(gxPos, 26f * dPx, 0.52f)
                        if (sweptArea > 0.01f) {
                            collectedSeedArea += sweptArea
                            if (Random.nextFloat() < 0.55f) {
                                SnowPhysicsBridge.spawnDustLocked(gxPos, minOf(gyPos, localGround), lastVx * 0.45f, -60f, 2)
                            }
                        }
                        val seedRadius = sqrt(collectedSeedArea / Math.PI.toFloat())
                        if (seedRadius >= minBallRadius && SnowPhysicsBridge.snowballs.size < SnowPhysicsBridge.MAX_SNOWBALLS) {
                            val initR = safeCoerce(seedRadius, minBallRadius, maxBallRadius)
                            val sb = OrganicSnowball(
                                id = SnowPhysicsBridge.nextBallId++,
                                x = safeCoerce(gxPos, initR, curW - initR),
                                y = (localGround - initR).coerceAtLeast(initR),
                                vx = 0f,
                                vy = 0f,
                                radius = initR,
                                angle = 0f,
                                grabbed = true
                            )
                            SnowPhysicsBridge.snowballs.add(sb)
                            activeBall = sb
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberFullGravityVector(
    enabled: Boolean,
    onShake: (() -> Unit)?
): GravityHolder {
    val context = LocalContext.current
    val gravityHolder = remember { GravityHolder(0f, 1f) }
    val shakeCallback by rememberUpdatedState(onShake)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(enabled, context, lifecycleOwner) {
        if (!enabled) {
            gravityHolder.gx = 0f
            gravityHolder.gy = 1f
            return@DisposableEffect onDispose {}
        }

        val sensorManager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Throwable) {
            null
        }
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accel == null) {
            gravityHolder.gx = 0f
            gravityHolder.gy = 1f
            return@DisposableEffect onDispose {}
        }

        var smoothGx = 0f
        var smoothGy = 1f
        var lastShakeMs = 0L
        var isRegistered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val vals = event?.values ?: return
                if (vals.size < 3) return
                val ax = vals[0]
                val ay = vals[1]
                val az = vals[2]

                val rawGx = safeCoerce(-ax / 9.81f, -1.2f, 1.2f)
                val rawGy = safeCoerce(ay / 9.81f, -1.2f, 1.2f)

                val alpha = 0.24f
                smoothGx += (rawGx - smoothGx) * alpha
                smoothGy += (rawGy - smoothGy) * alpha

                val planarMag = hypot(smoothGx, smoothGy)
                if (planarMag < 0.22f) {
                    gravityHolder.gx = smoothGx
                    gravityHolder.gy = 0.35f
                } else {
                    gravityHolder.gx = safeCoerce(smoothGx, -1.15f, 1.15f)
                    gravityHolder.gy = safeCoerce(smoothGy, -1.15f, 1.15f)
                }

                val gForce = sqrt(ax * ax + ay * ay + az * az) / 9.81f
                if (gForce > 2.45f) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeMs > 1200L) {
                        lastShakeMs = now
                        shakeCallback?.invoke()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerSensor() {
            if (!isRegistered) {
                try {
                    sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
                    isRegistered = true
                } catch (_: Throwable) {
                }
            }
        }

        fun unregisterSensor() {
            if (isRegistered) {
                try {
                    sensorManager.unregisterListener(listener)
                } catch (_: Throwable) {
                }
                isRegistered = false
            }
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensor()
                Lifecycle.Event.ON_PAUSE -> unregisterSensor()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensor()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            unregisterSensor()
        }
    }

    return gravityHolder
}

/**
 * Purely visual snow overlay (ZERO pointerInput here — never blocks ANY button or scroll!).
 * Interactive gestures run passively via Modifier.snowTouchPassthrough(...) on the parent Box.
 */
@Composable
fun InteractiveSnowOverlay(
    amount: Float,
    sizeMultiplier: Float = 1.0f,
    speedMultiplier: Float = 1.0f,
    targetFps: Int = 60,
    isLightBackground: Boolean,
    isPhotoBackground: Boolean,
    interactiveEnabled: Boolean = true,
    accelerometerEnabled: Boolean = true,
    driftHeightRatio: Float = 0.22f,
    accumulationSpeed: Float = 1.5f,
    bottomPanelOffsetDp: Dp = 0.dp,
    renderBackFlakesOnly: Boolean = false,
    renderFrontLayerOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val maxFlakes = 180
    val driftCols = SnowPhysicsBridge.DRIFT_COLS
    val density = LocalDensity.current
    val densityPx = density.density.coerceAtLeast(1f)
    SnowPhysicsBridge.densityPx = densityPx

    val isDriftActive = driftHeightRatio >= 0.005f
    val gravityState = rememberFullGravityVector(
        enabled = accelerometerEnabled && !renderBackFlakesOnly,
        onShake = if (interactiveEnabled && isDriftActive && accelerometerEnabled && !renderBackFlakesOnly) {
            { SnowClearTrigger.clearAll() }
        } else null
    )

    val currentSpeed by rememberUpdatedState(safeCoerce(speedMultiplier, 0.2f, 4.0f))
    val currentTargetFps by rememberUpdatedState(targetFps.coerceIn(10, 120))
    val activeCount by rememberUpdatedState(amount.toInt().coerceIn(10, maxFlakes))
    val currentScale by rememberUpdatedState(safeCoerce(sizeMultiplier, 0.4f, 3.0f))
    val currentDriftRatio by rememberUpdatedState(safeCoerce(driftHeightRatio, 0f, 0.45f))
    val currentAccumSpeed by rememberUpdatedState(safeCoerce(accumulationSpeed, 0.2f, 5.0f))

    val flakes = remember {
        val rnd = Random(20261228)
        List(maxFlakes) {
            val depth = 0.28f + rnd.nextFloat() * 0.72f
            RealSnowflake(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                vx = 0f,
                vy = 0.05f + depth * 0.08f,
                depth = depth,
                baseRadiusDp = 0.85f + depth * 1.65f,
                baseSpeed = 0.055f + depth * 0.095f,
                turbFreq = 0.65f + rnd.nextFloat() * 1.35f,
                turbPhase = rnd.nextFloat() * (Math.PI.toFloat() * 2f),
                alpha = 0.35f + depth * 0.60f,
                aspect = 0.85f + rnd.nextFloat() * 0.15f
            )
        }
    }

    var canvasSize by remember { mutableStateOf(IntSize(0, 0)) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    fun respawnUpwindLocked(f: RealSnowflake, gx: Float, gy: Float) {
        val ax = abs(gx)
        val ay = abs(gy)
        val total = (ax + ay).coerceAtLeast(0.001f)
        val spawnHorizontalEdge = Random.nextFloat() < (ay / total)
        if (spawnHorizontalEdge) {
            f.x = Random.nextFloat()
            f.y = if (gy >= 0f) -0.02f - Random.nextFloat() * 0.05f else 1.02f + Random.nextFloat() * 0.05f
        } else {
            f.y = Random.nextFloat()
            f.x = if (gx >= 0f) -0.02f - Random.nextFloat() * 0.05f else 1.02f + Random.nextFloat() * 0.05f
        }
        f.vx = gx * f.baseSpeed * 0.8f
        f.vy = gy * f.baseSpeed * 0.8f
    }

    // Start with a very thin natural dusting (~4dp) so the snowdrift builds up gradually rather than starting huge.
    // When driftHeightRatio is 0%, clear any existing drift/snowballs/particles so bottom snow uses zero resources.
    LaunchedEffect(canvasSize.height, isDriftActive) {
        if (!renderBackFlakesOnly) {
            synchronized(SnowPhysicsBridge.lock) {
                if (!isDriftActive) {
                    for (i in 0 until driftCols) {
                        SnowPhysicsBridge.driftHeights[i] = 0f
                        SnowPhysicsBridge.backRidgeHeights[i] = 0f
                    }
                    SnowPhysicsBridge.snowballs.clear()
                    SnowPhysicsBridge.particles.clear()
                } else if (canvasSize.height > 200 && SnowPhysicsBridge.driftHeights.all { it <= 0.5f }) {
                    val base = 4.0f * densityPx
                    for (i in 0 until driftCols) {
                        val u = i.toFloat() / (driftCols - 1).toFloat()
                        val natural = 0.72f + sin(u * Math.PI.toFloat() * 1.9f + 0.4f) * 0.20f +
                            sin(u * Math.PI.toFloat() * 4.5f) * 0.08f
                        SnowPhysicsBridge.driftHeights[i] = (base * natural).coerceAtLeast(0f)
                        SnowPhysicsBridge.backRidgeHeights[i] = SnowPhysicsBridge.driftHeights[i] * 1.10f
                    }
                }
            }
        }
    }

    // Clear on button press or phone shake
    LaunchedEffect(SnowClearTrigger.version) {
        if (!renderBackFlakesOnly && SnowClearTrigger.version > 0) {
            synchronized(SnowPhysicsBridge.lock) {
                val w = canvasSize.width.toFloat().coerceAtLeast(100f)
                val h = canvasSize.height.toFloat().coerceAtLeast(200f)
                val colW = w / (driftCols - 1)
                for (i in 0 until driftCols step 4) {
                    val dh = SnowPhysicsBridge.driftHeights[i]
                    if (dh > 4f) {
                        SnowPhysicsBridge.spawnDustLocked(i * colW, h - dh * 0.5f, (Random.nextFloat() - 0.5f) * 280f, -180f, 2)
                    }
                }
                for (i in 0 until driftCols) {
                    SnowPhysicsBridge.driftHeights[i] = 0f
                    SnowPhysicsBridge.backRidgeHeights[i] = 0f
                }
                val copy = SnowPhysicsBridge.snowballs.toList()
                SnowPhysicsBridge.snowballs.clear()
                copy.forEach { SnowPhysicsBridge.shatterSnowballLocked(it) }
            }
        }
    }

    // Main realistic physics loop
    LaunchedEffect(Unit) {
        var lastUpdateNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastUpdateNanos == 0L) {
                    lastUpdateNanos = nanos
                } else {
                    val minInterval = 1_000_000_000L / currentTargetFps.toLong()
                    val elapsedNanos = nanos - lastUpdateNanos
                    if (elapsedNanos >= minInterval && canvasSize.width > 50 && canvasSize.height > 100) {
                        val dt = safeCoerce(elapsedNanos / 1_000_000_000f, 0.001f, 0.05f)
                        val scaledDt = dt * currentSpeed
                        elapsedSec += scaledDt

                        val w = canvasSize.width.toFloat()
                        val h = canvasSize.height.toFloat()
                        val colW = w / (driftCols - 1)
                        val driftActive = currentDriftRatio >= 0.005f
                        val maxDriftPx = if (driftActive) (h * currentDriftRatio).coerceIn(28f * densityPx, h * 0.45f) else 0f
                        val fillBoost = if (driftActive) safeCoerce(currentDriftRatio / 0.16f, 0.75f, 2.6f) * currentAccumSpeed else 0f
                        val minBallRadius = 3.5f * densityPx
                        val maxBallRadius = 96f * densityPx

                        val gx = gravityState.gx
                        val gy = gravityState.gy
                        val aspectXY = (h / w).coerceIn(0.6f, 2.5f)

                        synchronized(SnowPhysicsBridge.lock) {
                            val driftHeights = SnowPhysicsBridge.driftHeights
                            val backRidgeHeights = SnowPhysicsBridge.backRidgeHeights
                            val snowballs = SnowPhysicsBridge.snowballs
                            val particles = SnowPhysicsBridge.particles

                            // 1. Update falling flakes
                            val count = activeCount.coerceAtMost(flakes.size)
                            val gust = sin(elapsedSec * 0.55f) * 0.025f + sin(elapsedSec * 1.35f) * 0.012f
                            for (i in 0 until count) {
                                val f = flakes[i]
                                val flutter = sin(elapsedSec * f.turbFreq + f.turbPhase) * 0.032f * (1.15f - f.depth * 0.35f)
                                val targetVx = (gx * f.baseSpeed * aspectXY * 1.35f) + (gy * flutter) + gust * f.depth
                                val targetVy = (gy * f.baseSpeed) - (gx * flutter * 0.55f)

                                val blend = safeCoerce(dt * 4.5f, 0.02f, 0.35f)
                                f.vx += (targetVx - f.vx) * blend
                                f.vy += (targetVy - f.vy) * blend

                                f.x += f.vx * scaledDt
                                f.y += f.vy * scaledDt

                                if (!renderBackFlakesOnly && driftActive) {
                                    val px = f.x * w
                                    val py = f.y * h
                                    // Catch falling snowflakes when rolling/moving a snowball across the screen
                                    var caughtByBall = false
                                    if (snowballs.isNotEmpty()) {
                                        val flakeR = f.baseRadiusDp * densityPx * safeCoerce(currentScale, 0.6f, 2.0f)
                                        for (bi in snowballs.indices) {
                                            val sb = snowballs[bi]
                                            if (sb.radius >= maxBallRadius) continue
                                            val hitR = sb.radius + flakeR + (if (sb.grabbed) 8f else 3f) * densityPx
                                            val ddx = px - sb.x
                                            val ddy = py - sb.y
                                            if (ddx * ddx + ddy * ddy <= hitR * hitR) {
                                                // Gently grow snowball by caught snowflake area
                                                val boost = if (sb.grabbed) 3.4f else 1.6f
                                                sb.radius = safeCoerce(
                                                    sqrt(sb.radius * sb.radius + flakeR * flakeR * boost),
                                                    minBallRadius,
                                                    maxBallRadius
                                                )
                                                respawnUpwindLocked(f, gx, gy)
                                                caughtByBall = true
                                                break
                                            }
                                        }
                                    }
                                    if (caughtByBall) continue

                                    if (gy > 0.08f && f.vy > 0f && f.x in 0f..1f) {
                                        val col = (f.x * (driftCols - 1)).toInt().coerceIn(0, driftCols - 1)
                                        if (py >= h - driftHeights[col]) {
                                            val vol = (0.85f + f.baseRadiusDp * 0.65f) * densityPx * 0.72f * fillBoost * safeCoerce(currentScale, 0.6f, 2.0f)
                                            SnowPhysicsBridge.depositSnowLocked(px, vol, maxDriftPx)
                                            respawnUpwindLocked(f, gx, gy)
                                            continue
                                        }
                                    }
                                }

                                if (f.x < -0.07f || f.x > 1.07f || f.y < -0.07f || f.y > 1.07f) {
                                    respawnUpwindLocked(f, gx, gy)
                                }
                            }

                            if (!renderBackFlakesOnly && driftActive) {
                                // 2. Accelerometer snowpile solver
                                if (gy < -0.22f) {
                                    val detachStrength = safeCoerce((-gy - 0.22f) * 2.2f, 0.1f, 1.8f)
                                    for (i in 0 until driftCols) {
                                        val dh = driftHeights[i]
                                        if (dh > 1.2f) {
                                            val loss = (dh * 0.65f * detachStrength * dt).coerceAtMost(dh)
                                            driftHeights[i] = (dh - loss).coerceAtLeast(0f)
                                            if (particles.size < 220 && Random.nextFloat() < 0.045f * detachStrength) {
                                                particles.add(
                                                    SnowParticle(
                                                        x = i * colW + (Random.nextFloat() - 0.5f) * colW,
                                                        y = h - dh * (0.4f + Random.nextFloat() * 0.6f),
                                                        vx = gx * 240f + (Random.nextFloat() - 0.5f) * 90f,
                                                        vy = gy * (220f + Random.nextFloat() * 180f),
                                                        radius = (1.5f + Random.nextFloat() * 3.0f) * densityPx,
                                                        alpha = 0.72f + Random.nextFloat() * 0.26f,
                                                        life = 0f,
                                                        maxLife = 1.6f + Random.nextFloat() * 1.4f,
                                                        canSettle = false
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    val effGy = gy.coerceAtLeast(0.28f)
                                    val tiltSlope = (gx / effGy) * 0.72f
                                    val reposeSlope = 0.26f
                                    for (pass in 0 until 2) {
                                        val forward = (pass % 2 == 0)
                                        val start = if (forward) 0 else driftCols - 2
                                        val end = if (forward) driftCols - 2 else 0
                                        val step = if (forward) 1 else -1
                                        var i = start
                                        while (if (forward) i <= end else i >= end) {
                                            val hL = driftHeights[i]
                                            val hR = driftHeights[i + 1]
                                            val slope = ((hL - hR) / colW) + tiltSlope
                                            val excess = abs(slope) - reposeSlope
                                            if (excess > 0f) {
                                                val dir = sign(slope)
                                                val rawFlow = excess * colW * 0.22f
                                                val flow = if (dir > 0f) {
                                                    rawFlow.coerceAtMost(hL * 0.38f)
                                                } else {
                                                    -rawFlow.coerceAtMost(hR * 0.38f)
                                                }
                                                val newL = safeCoerce(hL - flow, 0f, maxDriftPx)
                                                val actualFlow = hL - newL
                                                val newR = safeCoerce(hR + actualFlow, 0f, maxDriftPx)
                                                driftHeights[i] = newL + (actualFlow - (newR - hR))
                                                driftHeights[i + 1] = newR
                                            }
                                            i += step
                                        }
                                    }

                                    for (i in 1 until driftCols - 1) {
                                        val avg = (driftHeights[i - 1] + driftHeights[i] * 2f + driftHeights[i + 1]) * 0.25f
                                        driftHeights[i] = safeCoerce(driftHeights[i] + (avg - driftHeights[i]) * 0.14f, 0f, maxDriftPx)
                                    }
                                    driftHeights[0] = safeCoerce(driftHeights[0], 0f, maxDriftPx)
                                    driftHeights[driftCols - 1] = safeCoerce(driftHeights[driftCols - 1], 0f, maxDriftPx)
                                }

                                for (i in 0 until driftCols) {
                                    val left = driftHeights[(i - 2).coerceAtLeast(0)]
                                    val right = driftHeights[(i + 2).coerceAtMost(driftCols - 1)]
                                    val targetBack = (left + driftHeights[i] + right) / 3f * 1.09f
                                    backRidgeHeights[i] += (targetBack - backRidgeHeights[i]) * 0.12f
                                }

                                // 3. Snowballs physics
                                val gScale = 1220f
                                val accelX = gx * gScale
                                val accelY = gy * gScale
                                for (i in snowballs.indices) {
                                    val sb = snowballs[i]
                                    if (!sb.grabbed) {
                                        sb.vx += accelX * dt
                                        sb.vy += accelY * dt
                                        sb.vx *= 0.993f
                                        sb.vy *= 0.996f
                                        sb.x += sb.vx * dt
                                        sb.y += sb.vy * dt

                                        if (sb.x - sb.radius < 0f) {
                                            sb.x = sb.radius
                                            sb.vx = abs(sb.vx) * 0.48f
                                        } else if (sb.x + sb.radius > w) {
                                            sb.x = (w - sb.radius).coerceAtLeast(sb.radius)
                                            sb.vx = -abs(sb.vx) * 0.48f
                                        }
                                        if (sb.y - sb.radius < 0f) {
                                            sb.y = sb.radius
                                            sb.vy = abs(sb.vy) * 0.40f
                                        }

                                        val gY = SnowPhysicsBridge.groundYAtLocked(sb.x)
                                        if (sb.y + sb.radius >= gY) {
                                            sb.y = (gY - sb.radius).coerceAtLeast(sb.radius)
                                            if (sb.vy > 180f) {
                                                SnowPhysicsBridge.spawnDustLocked(sb.x, gY, sb.vx * 0.35f, -60f, 5)
                                                sb.vy = -sb.vy * 0.20f
                                            } else if (gy >= 0f) {
                                                sb.vy = 0f
                                            }

                                            val rollPx = abs(sb.vx * dt)
                                            if (rollPx > 0.25f) {
                                                sb.angle += (sb.vx * dt) / sb.radius.coerceAtLeast(minBallRadius)
                                                if (sb.radius < maxBallRadius) {
                                                    val gatheredArea = SnowPhysicsBridge.consumeSnowAreaAtLocked(sb.x, sb.radius * 0.95f, 0.16f)
                                                    if (gatheredArea > 0.01f) {
                                                        val newR = sqrt(sb.radius * sb.radius + gatheredArea / Math.PI.toFloat())
                                                        sb.radius = safeCoerce(newR, minBallRadius, maxBallRadius)
                                                    }
                                                }
                                                if (rollPx > 2.0f && Random.nextFloat() < 0.28f) {
                                                    SnowPhysicsBridge.spawnDustLocked(
                                                        sb.x - sign(sb.vx) * sb.radius * 0.5f,
                                                        gY,
                                                        -sb.vx * 0.22f,
                                                        -30f,
                                                        1
                                                    )
                                                }
                                            }
                                            sb.vx *= 0.978f
                                        }
                                    }
                                }

                                // 4. Flying particles
                                val pIter = particles.iterator()
                                while (pIter.hasNext()) {
                                    val p = pIter.next()
                                    p.life += dt
                                    if (p.life >= p.maxLife) {
                                        pIter.remove()
                                    } else {
                                        p.vx = p.vx * 0.985f + gx * 520f * dt
                                        p.vy = p.vy * 0.986f + gy * 560f * dt
                                        p.x += p.vx * dt
                                        p.y += p.vy * dt

                                        if (p.x < 0f) {
                                            p.x = 0f; p.vx = abs(p.vx) * 0.35f
                                        } else if (p.x > w) {
                                            p.x = w; p.vx = -abs(p.vx) * 0.35f
                                        }
                                        if (p.y < -40f || p.y > h + 40f) {
                                            pIter.remove()
                                            continue
                                        }

                                        // Snowballs rolling across the screen also absorb loose airborne snow particles
                                        var absorbed = false
                                        if (p.life > 0.14f && snowballs.isNotEmpty()) {
                                            for (bi in snowballs.indices) {
                                                val sb = snowballs[bi]
                                                if (sb.radius >= maxBallRadius) continue
                                                val hitR = sb.radius + p.radius + 3f * densityPx
                                                val ddx = p.x - sb.x
                                                val ddy = p.y - sb.y
                                                if (ddx * ddx + ddy * ddy <= hitR * hitR) {
                                                    sb.radius = safeCoerce(
                                                        sqrt(sb.radius * sb.radius + p.radius * p.radius * 2.0f),
                                                        minBallRadius,
                                                        maxBallRadius
                                                    )
                                                    pIter.remove()
                                                    absorbed = true
                                                    break
                                                }
                                            }
                                        }
                                        if (absorbed) continue

                                        if (p.canSettle && gy > 0.1f && p.vy > 0f && p.y >= SnowPhysicsBridge.groundYAtLocked(p.x)) {
                                            SnowPhysicsBridge.depositSnowLocked(p.x, p.radius * 0.42f, maxDriftPx)
                                            pIter.remove()
                                        }
                                    }
                                }
                            }
                        }

                        lastUpdateNanos = nanos
                        frameTick = nanos
                    }
                }
            }
        }
    }

    // Reusable zero-allocation drawing primitives + pre-baked snowflake sprite for 60 FPS even on SD821/Android 8
    val backNativePath = remember { android.graphics.Path() }
    val driftNativePath = remember { android.graphics.Path() }
    val driftEdgePath = remember { android.graphics.Path() }
    val flakePaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val backRidgePaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val driftFillPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val driftEdgePaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
    }
    val bmpPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    }
    val dstRect = remember { android.graphics.RectF() }
    val cachedGradState = remember { floatArrayOf(-1f, -1f, -1f) } // [gradTop, h, themeFlag]
    val flakeSprite = remember(isLightBackground, isPhotoBackground) {
        bakeSnowflakeSprite(withShadow = isLightBackground || isPhotoBackground, isLightBg = isLightBackground)
    }

    // PURELY VISUAL CANVAS — ZERO pointerInput, hardware-isolated via graphicsLayer so scrolling stays 60 FPS!
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { }
            .onSizeChanged {
                canvasSize = it
                SnowPhysicsBridge.canvasWidth = it.width.toFloat()
                SnowPhysicsBridge.canvasHeight = it.height.toFloat()
            }
    ) {
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val w = size.width
        val h = size.height
        if (w <= 10f || h <= 10f) return@Canvas
        val dPx = this.density.coerceAtLeast(1f)
        val count = activeCount.coerceAtMost(flakes.size)
        val scaleFactor = currentScale
        val nc = drawContext.canvas.nativeCanvas

        synchronized(SnowPhysicsBridge.lock) {
            val driftHeights = SnowPhysicsBridge.driftHeights
            val backRidgeHeights = SnowPhysicsBridge.backRidgeHeights
            val snowballs = SnowPhysicsBridge.snowballs
            val particles = SnowPhysicsBridge.particles

            // 1. Falling tiny white soft flakes — 1 textured GPU quad per flake (3x fewer draw calls!)
            for (i in 0 until count) {
                val f = flakes[i]
                if (renderBackFlakesOnly && f.depth >= 0.55f) continue
                if (renderFrontLayerOnly && f.depth < 0.55f) continue

                val cx = f.x * w
                val cy = f.y * h
                if (cx < -20f || cx > w + 20f || cy < -20f || cy > h + 20f) continue

                val halfDraw = if (isLightBackground) {
                    (f.baseRadiusDp * dPx * scaleFactor * 1.90f).coerceAtLeast(2.2f * dPx)
                } else {
                    (f.baseRadiusDp * dPx * scaleFactor * 1.72f).coerceAtLeast(1.4f)
                }
                val flakeAlpha = if (isLightBackground) {
                    (0.58f + f.alpha * 0.42f).coerceIn(0f, 1f)
                } else {
                    (f.alpha * 0.96f).coerceIn(0f, 1f)
                }
                bmpPaint.alpha = (flakeAlpha * 255f).toInt()
                dstRect.set(cx - halfDraw, cy - halfDraw, cx + halfDraw, cy + halfDraw)
                nc.drawBitmap(flakeSprite, null, dstRect, bmpPaint)
            }
            bmpPaint.alpha = 255

            if (renderBackFlakesOnly || currentDriftRatio < 0.005f) return@Canvas

            // 2. Pillowy two-layer snowbank along the bottom edge (native Paths + cached LinearGradient shader!)
            val colW = w / (driftCols - 1)
            var maxH = 0f
            for (i in 0 until driftCols) {
                if (driftHeights[i] > maxH) maxH = driftHeights[i]
            }

            if (maxH > 0.6f) {
                backNativePath.rewind()
                backNativePath.moveTo(0f, h)
                backNativePath.lineTo(0f, h - backRidgeHeights[0])
                for (i in 0 until driftCols - 1) {
                    val x0 = i * colW
                    val y0 = h - backRidgeHeights[i]
                    val x1 = (i + 1) * colW
                    val y1 = h - backRidgeHeights[i + 1]
                    backNativePath.quadTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
                }
                backNativePath.lineTo(w, h - backRidgeHeights[driftCols - 1])
                backNativePath.lineTo(w, h)
                backNativePath.close()

                backRidgePaint.color = when {
                    isLightBackground -> 0xA6AFC4DC.toInt()
                    isPhotoBackground -> 0x75D6E3F2.toInt()
                    else -> 0x57DDE7F3.toInt()
                }
                nc.drawPath(backNativePath, backRidgePaint)

                driftNativePath.rewind()
                driftEdgePath.rewind()
                driftNativePath.moveTo(0f, h)
                driftNativePath.lineTo(0f, h - driftHeights[0])
                driftEdgePath.moveTo(0f, h - driftHeights[0])
                for (i in 0 until driftCols - 1) {
                    val x0 = i * colW
                    val y0 = h - driftHeights[i]
                    val x1 = (i + 1) * colW
                    val y1 = h - driftHeights[i + 1]
                    val mx = (x0 + x1) * 0.5f
                    val my = (y0 + y1) * 0.5f
                    driftNativePath.quadTo(x0, y0, mx, my)
                    driftEdgePath.quadTo(x0, y0, mx, my)
                }
                val lastDriftY = h - driftHeights[driftCols - 1]
                driftNativePath.lineTo(w, lastDriftY)
                driftEdgePath.lineTo(w, lastDriftY)
                driftNativePath.lineTo(w, h)
                driftNativePath.close()

                val gradTop = (h - maxH - 4f * dPx).coerceAtMost(h - 2f)
                val themeFlag = if (isLightBackground) 1f else if (isPhotoBackground) 2f else 0f
                if (kotlin.math.abs(gradTop - cachedGradState[0]) > 2.5f || h != cachedGradState[1] || themeFlag != cachedGradState[2] || driftFillPaint.shader == null) {
                    cachedGradState[0] = gradTop
                    cachedGradState[1] = h
                    cachedGradState[2] = themeFlag
                    val gradColors = when {
                        isLightBackground -> intArrayOf(0xFAF4F8FD.toInt(), 0xF5DFEAF7.toInt(), 0xF2C6D8EC.toInt())
                        isPhotoBackground -> intArrayOf(0xFAFFFFFF.toInt(), 0xF5F0F5FC.toInt(), 0xF2DDE6F2.toInt())
                        else -> intArrayOf(0xFAFFFFFF.toInt(), 0xF5F6F9FC.toInt(), 0xF2E7EEF6.toInt())
                    }
                    driftFillPaint.shader = android.graphics.LinearGradient(
                        0f, gradTop, 0f, h,
                        gradColors,
                        floatArrayOf(0f, 0.5f, 1f),
                        android.graphics.Shader.TileMode.CLAMP
                    )
                }
                nc.drawPath(driftNativePath, driftFillPaint)

                if (isLightBackground || isPhotoBackground) {
                    driftEdgePaint.color = if (isLightBackground) 0x9E7F9AB8.toInt() else 0x55758BA6.toInt()
                    driftEdgePaint.strokeWidth = (if (isLightBackground) 1.3f else 1.0f) * dPx
                    nc.drawPath(driftEdgePath, driftEdgePaint)
                }
            }

            // 3. Photorealistic hand-packed snowballs (pre-baked 192px sprite -> 1 drawBitmap per ball, 0 shader allocations!)
            for (i in snowballs.indices) {
                val sb = snowballs[i]
                val r = sb.radius.coerceAtLeast(3f)
                val cx = sb.x
                val cy = sb.y
                val rot = sb.angle

                // Soft contact shadow
                val shA = if (isLightBackground) 0x42 else 0x44
                val shRgb = if (isLightBackground) 0x243B55 else 0x1A283B
                flakePaint.color = (shA shl 24) or shRgb
                nc.drawCircle(cx + r * 0.12f, cy + r * 0.24f, r * 0.98f, flakePaint)

                // Draw pre-baked photorealistic snowball bitmap (sprite radius = 0.42 * sizePx -> halfDraw = r / 0.84)
                val halfDraw = r * 1.19f
                dstRect.set(cx - halfDraw, cy - halfDraw, cx + halfDraw, cy + halfDraw)
                val rotDeg = rot * (180f / Math.PI.toFloat())
                nc.save()
                nc.rotate(rotDeg, cx, cy)
                nc.drawBitmap(sb.sprite, null, dstRect, bmpPaint)
                nc.restore()

                if (isLightBackground) {
                    driftEdgePaint.color = 0x627E98B5.toInt()
                    driftEdgePaint.strokeWidth = 1.0f * dPx
                    nc.drawCircle(cx, cy, r * 0.99f, driftEdgePaint)
                }

                // Live twinkling ice-crystal glints as the snowball rotates
                if (r > 8f * dPx) {
                    for (k in sb.glintAngle.indices) {
                        val twinkle = sin(sb.glintPhase[k] + rot * 3.5f + elapsedSec * 1.6f)
                        if (twinkle > 0.68f) {
                            val intensity = ((twinkle - 0.68f) / 0.32f).coerceIn(0f, 1f)
                            val a = sb.glintAngle[k] + rot
                            val dist = r * sb.glintDist[k]
                            val sx = cx + cos(a) * dist
                            val sy = cy + sin(a) * dist
                            val sr = (1.0f + intensity * 1.4f) * dPx
                            val ga = ((intensity * 0.42f) * 255f).toInt()
                            flakePaint.color = (ga shl 24) or 0xFFFFFF
                            nc.drawCircle(sx, sy, sr * 2.0f, flakePaint)
                            val ca = ((intensity * 0.95f) * 255f).toInt()
                            flakePaint.color = (ca shl 24) or 0xFFFFFF
                            nc.drawCircle(sx, sy, sr * 0.7f, flakePaint)
                        }
                    }
                }
            }

            // 4. Exploded & swept snow particles (direct nativeCanvas draw)
            for (i in particles.indices) {
                val p = particles[i]
                val t = safeCoerce(p.life / p.maxLife.coerceAtLeast(0.01f), 0f, 1f)
                val fade = safeCoerce((1f - t * t) * p.alpha, 0f, 1f)
                val rad = p.radius.coerceAtLeast(0.9f)
                if (isLightBackground) {
                    val sa = ((fade * 0.26f).coerceIn(0f, 1f) * 255f).toInt()
                    flakePaint.color = (sa shl 24) or 0x344B66
                    nc.drawCircle(p.x, p.y + 0.6f * dPx, rad * 1.25f, flakePaint)
                }
                val pa = (fade.coerceIn(0f, 1f) * 255f).toInt()
                val pRgb = if (isLightBackground) 0xEAF2FC else 0xFFFFFF
                flakePaint.color = (pa shl 24) or pRgb
                nc.drawCircle(p.x, p.y, (rad * (1f - t * 0.25f)).coerceAtLeast(0.8f), flakePaint)
            }
        }
    }
}
