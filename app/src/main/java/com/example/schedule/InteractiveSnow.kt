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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
    // Loose snow crumbs clinging along the outer silhouette edge
    val rimAngle: FloatArray
    val rimSize: FloatArray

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

        val glintCount = 12
        glintAngle = FloatArray(glintCount) { r.nextFloat() * 6.283185f }
        glintDist = FloatArray(glintCount) { sqrt(r.nextFloat()) * 0.72f }
        glintPhase = FloatArray(glintCount) { r.nextFloat() * 6.283185f }

        val rimCount = 24
        rimAngle = FloatArray(rimCount) { (it.toFloat() / rimCount) * 6.283185f + (r.nextFloat() - 0.5f) * 0.18f }
        rimSize = FloatArray(rimCount) { 0.035f + r.nextFloat() * 0.055f }
    }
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
private object SnowPhysicsBridge {
    const val DRIFT_COLS = 128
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
): State<Pair<Float, Float>> {
    val context = LocalContext.current
    val gravityState = remember { mutableStateOf(0f to 1f) }
    val shakeCallback by rememberUpdatedState(onShake)

    DisposableEffect(enabled, context) {
        if (!enabled) {
            gravityState.value = 0f to 1f
            return@DisposableEffect onDispose {}
        }

        val sensorManager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Throwable) {
            null
        }
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accel == null) {
            gravityState.value = 0f to 1f
            return@DisposableEffect onDispose {}
        }

        var smoothGx = 0f
        var smoothGy = 1f
        var lastShakeMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val vals = event?.values ?: return
                if (vals.size < 3) return
                val ax = vals[0]
                val ay = vals[1]
                val az = vals[2]

                val rawGx = safeCoerce(-ax / 9.81f, -1.2f, 1.2f)
                val rawGy = safeCoerce(ay / 9.81f, -1.2f, 1.2f)

                val alpha = 0.18f
                smoothGx += (rawGx - smoothGx) * alpha
                smoothGy += (rawGy - smoothGy) * alpha

                val planarMag = hypot(smoothGx, smoothGy)
                val finalGx: Float
                val finalGy: Float
                if (planarMag < 0.22f) {
                    finalGx = smoothGx
                    finalGy = 0.35f
                } else {
                    finalGx = safeCoerce(smoothGx, -1.15f, 1.15f)
                    finalGy = safeCoerce(smoothGy, -1.15f, 1.15f)
                }

                gravityState.value = finalGx to finalGy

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

        try {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        } catch (_: Throwable) {
        }

        onDispose {
            try {
                sensorManager.unregisterListener(listener)
            } catch (_: Throwable) {
            }
        }
    }

    return gravityState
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

    val gravityState = rememberFullGravityVector(
        enabled = accelerometerEnabled && !renderBackFlakesOnly,
        onShake = if (interactiveEnabled && accelerometerEnabled && !renderBackFlakesOnly) {
            { SnowClearTrigger.clearAll() }
        } else null
    )

    val isPowerSave by rememberPowerSaveMode()
    val currentSpeed by rememberUpdatedState(safeCoerce(speedMultiplier, 0.2f, 4.0f))
    val currentTargetFps by rememberUpdatedState(
        if (isPowerSave) targetFps.coerceIn(10, 20) else targetFps.coerceIn(10, 120)
    )
    val activeCount by rememberUpdatedState(
        if (isPowerSave) (amount.toInt() / 2).coerceIn(8, maxFlakes / 2) else amount.toInt().coerceIn(10, maxFlakes)
    )
    val currentScale by rememberUpdatedState(safeCoerce(sizeMultiplier, 0.4f, 3.0f))
    val currentDriftRatio by rememberUpdatedState(safeCoerce(driftHeightRatio, 0.05f, 0.45f))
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

    // Start with a very thin natural dusting (~4dp) so the snowdrift builds up gradually rather than starting huge
    LaunchedEffect(canvasSize.height) {
        if (!renderBackFlakesOnly && canvasSize.height > 200) {
            synchronized(SnowPhysicsBridge.lock) {
                if (SnowPhysicsBridge.driftHeights.all { it <= 0.5f }) {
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
                        val maxDriftPx = (h * currentDriftRatio).coerceIn(28f * densityPx, h * 0.45f)
                        val fillBoost = safeCoerce(currentDriftRatio / 0.16f, 0.75f, 2.6f) * currentAccumSpeed
                        val minBallRadius = 3.5f * densityPx
                        val maxBallRadius = 96f * densityPx

                        val (gx, gy) = gravityState.value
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

                                if (!renderBackFlakesOnly) {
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

                            if (!renderBackFlakesOnly) {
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
                                    for (pass in 0 until 4) {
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

    // PURELY VISUAL CANVAS — ZERO pointerInput, NEVER blocks ANY button (e.g. "Сессия")!
    Canvas(
        modifier = modifier
            .fillMaxSize()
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

        synchronized(SnowPhysicsBridge.lock) {
            val driftHeights = SnowPhysicsBridge.driftHeights
            val backRidgeHeights = SnowPhysicsBridge.backRidgeHeights
            val snowballs = SnowPhysicsBridge.snowballs
            val particles = SnowPhysicsBridge.particles

            // 1. Falling tiny white soft flakes
            for (i in 0 until count) {
                val f = flakes[i]
                if (renderBackFlakesOnly && f.depth >= 0.55f) continue
                if (renderFrontLayerOnly && f.depth < 0.55f) continue

                val cx = f.x * w
                val cy = f.y * h
                if (cx < -20f || cx > w + 20f || cy < -20f || cy > h + 20f) continue

                val r = (f.baseRadiusDp * dPx * scaleFactor).coerceAtLeast(0.75f)
                val center = Offset(cx, cy)

                if (isLightBackground) {
                    drawCircle(
                        color = Color(0xFF1F2937).copy(alpha = f.alpha * 0.11f),
                        radius = r * 1.25f,
                        center = Offset(cx, cy + 0.45f * dPx)
                    )
                } else if (isPhotoBackground) {
                    drawCircle(
                        color = Color.Black.copy(alpha = f.alpha * 0.14f),
                        radius = r * 1.25f,
                        center = Offset(cx, cy + 0.5f * dPx)
                    )
                }

                drawCircle(
                    color = Color.White.copy(alpha = f.alpha * 0.22f),
                    radius = r * 1.75f,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = f.alpha * 0.94f),
                    radius = r * f.aspect,
                    center = center
                )
            }

            if (renderBackFlakesOnly) return@Canvas

            // 2. Pillowy two-layer snowbank along the bottom edge
            val colW = w / (driftCols - 1)
            var maxH = 0f
            for (i in 0 until driftCols) {
                if (driftHeights[i] > maxH) maxH = driftHeights[i]
            }

            if (maxH > 0.6f) {
                val backPath = Path()
                backPath.moveTo(0f, h)
                backPath.lineTo(0f, h - backRidgeHeights[0])
                for (i in 0 until driftCols - 1) {
                    val x0 = i * colW
                    val y0 = h - backRidgeHeights[i]
                    val x1 = (i + 1) * colW
                    val y1 = h - backRidgeHeights[i + 1]
                    backPath.quadraticBezierTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
                }
                backPath.lineTo(w, h - backRidgeHeights[driftCols - 1])
                backPath.lineTo(w, h)
                backPath.close()

                drawPath(
                    path = backPath,
                    color = if (isLightBackground) {
                        Color(0xFFDCE6F2).copy(alpha = 0.52f)
                    } else {
                        Color(0xFFDDE7F3).copy(alpha = 0.34f)
                    }
                )

                val driftPath = Path()
                driftPath.moveTo(0f, h)
                driftPath.lineTo(0f, h - driftHeights[0])
                for (i in 0 until driftCols - 1) {
                    val x0 = i * colW
                    val y0 = h - driftHeights[i]
                    val x1 = (i + 1) * colW
                    val y1 = h - driftHeights[i + 1]
                    driftPath.quadraticBezierTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
                }
                driftPath.lineTo(w, h - driftHeights[driftCols - 1])
                driftPath.lineTo(w, h)
                driftPath.close()

                val gradTop = (h - maxH - 4f * dPx).coerceAtMost(h - 2f)
                drawPath(
                    path = driftPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF).copy(alpha = 0.98f),
                            Color(0xFFF6F9FC).copy(alpha = 0.96f),
                            Color(0xFFE7EEF6).copy(alpha = 0.95f)
                        ),
                        startY = gradTop,
                        endY = h
                    )
                )
            }

            // 3. Photorealistic hand-packed snowballs (organic silhouette, subsurface cool shading, dimples, grain & ice glints)
            for (i in snowballs.indices) {
                val sb = snowballs[i]
                val r = sb.radius.coerceAtLeast(3f)
                val cx = sb.x
                val cy = sb.y
                val rot = sb.angle

                // 3a. Soft radial drop & contact ambient-occlusion shadow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1A283B).copy(alpha = if (isLightBackground) 0.24f else 0.42f),
                            Color(0xFF1A283B).copy(alpha = if (isLightBackground) 0.10f else 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(cx + r * 0.14f, cy + r * 0.26f),
                        radius = (r * 1.24f).coerceAtLeast(3f)
                    ),
                    radius = (r * 1.24f).coerceAtLeast(3f),
                    center = Offset(cx + r * 0.14f, cy + r * 0.26f)
                )

                // 3b. Smooth organic bumpy packed-snow silhouette Path
                val pts = sb.contourRadii.size
                val contourPath = Path()
                val stepA = (Math.PI.toFloat() * 2f) / pts
                fun ptX(idx: Int): Float {
                    val j = ((idx % pts) + pts) % pts
                    val a = j * stepA + rot
                    return cx + cos(a) * r * sb.contourRadii[j]
                }
                fun ptY(idx: Int): Float {
                    val j = ((idx % pts) + pts) % pts
                    val a = j * stepA + rot
                    return cy + sin(a) * r * sb.contourRadii[j]
                }
                val startMidX = (ptX(pts - 1) + ptX(0)) * 0.5f
                val startMidY = (ptY(pts - 1) + ptY(0)) * 0.5f
                contourPath.moveTo(startMidX, startMidY)
                for (k in 0 until pts) {
                    val x0 = ptX(k)
                    val y0 = ptY(k)
                    val x1 = ptX(k + 1)
                    val y1 = ptY(k + 1)
                    contourPath.quadraticBezierTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
                }
                contourPath.close()

                // 3c. Base spherical volume shading with cool glacial subsurface terminator
                drawPath(
                    path = contourPath,
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFFFFFFF),
                            0.38f to Color(0xFFFAFCFF),
                            0.68f to Color(0xFFEAF1F9),
                            0.88f to Color(0xFFC8D8EB),
                            1.0f to Color(0xFFB3C7DF)
                        ),
                        center = Offset(cx - r * 0.34f, cy - r * 0.36f),
                        radius = (r * 1.48f).coerceAtLeast(3f)
                    )
                )

                // 3d. Subtle cool sky-bounce rim light on lower-right edge (real snow scattering)
                drawPath(
                    path = contourPath,
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.72f to Color.Transparent,
                            0.94f to Color(0xFFE6F0FA).copy(alpha = 0.42f),
                            1.0f to Color(0xFFFFFFFF).copy(alpha = 0.30f)
                        ),
                        center = Offset(cx - r * 0.12f, cy - r * 0.14f),
                        radius = (r * 1.06f).coerceAtLeast(3f)
                    )
                )

                // 3e. Hand-packed snow dimples & tactile clumps (each with shadow + lit ridge, rotating with ball)
                for (k in sb.bumpAngle.indices) {
                    val a = sb.bumpAngle[k] + rot
                    val dist = r * sb.bumpDist[k]
                    val br = (r * sb.bumpSize[k]).coerceAtLeast(1.4f)
                    val bx = cx + cos(a) * dist
                    val by = cy + sin(a) * dist
                    // Directional shadow offset (bottom-right relative to top-left key light)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF9EB5D1).copy(alpha = if (sb.bumpIsHighlight[k]) 0.24f else 0.32f),
                                Color.Transparent
                            ),
                            center = Offset(bx + br * 0.22f, by + br * 0.24f),
                            radius = br * 1.15f
                        ),
                        radius = br * 1.15f,
                        center = Offset(bx + br * 0.22f, by + br * 0.24f)
                    )
                    // Lit snow crest (top-left)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (sb.bumpIsHighlight[k]) 0.72f else 0.38f),
                                Color.Transparent
                            ),
                            center = Offset(bx - br * 0.16f, by - br * 0.18f),
                            radius = br * 0.95f
                        ),
                        radius = br * 0.95f,
                        center = Offset(bx - br * 0.16f, by - br * 0.18f)
                    )
                }

                // 3f. Micro snow-grain texture (fine porous granular feel)
                if (r > 7f * dPx) {
                    for (k in sb.grainAngle.indices) {
                        val a = sb.grainAngle[k] + rot
                        val dist = r * sb.grainDist[k]
                        val gxP = cx + cos(a) * dist
                        val gyP = cy + sin(a) * dist
                        val gr = (r * sb.grainSize[k]).coerceIn(0.65f * dPx, 2.6f * dPx)
                        val shade = sb.grainShade[k]
                        val col = if (shade < 0f) {
                            Color(0xFF8FA9C8).copy(alpha = (-shade * 0.32f).coerceIn(0.06f, 0.30f))
                        } else {
                            Color.White.copy(alpha = (shade * 0.65f).coerceIn(0.15f, 0.68f))
                        }
                        drawCircle(color = col, radius = gr, center = Offset(gxP, gyP))
                    }

                    // 3g. Twinkling ice crystal specular glints as the snowball rolls
                    for (k in sb.glintAngle.indices) {
                        val twinkle = sin(sb.glintPhase[k] + rot * 3.5f + elapsedSec * 1.6f)
                        if (twinkle > 0.62f) {
                            val intensity = ((twinkle - 0.62f) / 0.38f).coerceIn(0f, 1f)
                            val a = sb.glintAngle[k] + rot
                            val dist = r * sb.glintDist[k]
                            val sx = cx + cos(a) * dist
                            val sy = cy + sin(a) * dist
                            val sr = (1.1f + intensity * 1.6f) * dPx
                            drawCircle(
                                color = Color.White.copy(alpha = intensity * 0.45f),
                                radius = sr * 2.1f,
                                center = Offset(sx, sy)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = intensity * 0.96f),
                                radius = sr * 0.72f,
                                center = Offset(sx, sy)
                            )
                        }
                    }
                }

                // 3h. Soft powdery snow crumbs along silhouette so edge looks flaky, not vector-smooth
                for (k in sb.rimAngle.indices) {
                    val a = sb.rimAngle[k] + rot
                    val contourIdx = ((k * pts) / sb.rimAngle.size).coerceIn(0, pts - 1)
                    val edgeR = r * sb.contourRadii[contourIdx]
                    val rx = cx + cos(a) * edgeR
                    val ry = cy + sin(a) * edgeR
                    val crumbR = (r * sb.rimSize[k]).coerceIn(0.8f * dPx, 3.4f * dPx)
                    val lit = (-cos(a) * 0.65f - sin(a) * 0.75f).coerceIn(-1f, 1f)
                    val crumbCol = if (lit > -0.1f) Color(0xFFFAFDFE) else Color(0xFFD0DFEE)
                    drawCircle(
                        color = crumbCol.copy(alpha = 0.88f),
                        radius = crumbR,
                        center = Offset(rx, ry)
                    )
                }

                // 3i. Soft top-left diffuse sun highlight
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(cx - r * 0.30f, cy - r * 0.32f),
                        radius = (r * 0.58f).coerceAtLeast(2f)
                    ),
                    radius = (r * 0.58f).coerceAtLeast(2f),
                    center = Offset(cx - r * 0.30f, cy - r * 0.32f)
                )
            }

            // 4. Exploded & swept snow particles
            for (i in particles.indices) {
                val p = particles[i]
                val t = safeCoerce(p.life / p.maxLife.coerceAtLeast(0.01f), 0f, 1f)
                val fade = safeCoerce((1f - t * t) * p.alpha, 0f, 1f)
                val rad = p.radius.coerceAtLeast(0.9f)
                if (isLightBackground) {
                    drawCircle(
                        color = Color(0xFF1F2937).copy(alpha = fade * 0.11f),
                        radius = rad * 1.2f,
                        center = Offset(p.x, p.y + 0.5f * dPx)
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = fade * 0.26f),
                    radius = rad * 1.55f,
                    center = Offset(p.x, p.y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = fade),
                    radius = (rad * (1f - t * 0.25f)).coerceAtLeast(0.8f),
                    center = Offset(p.x, p.y)
                )
            }
        }
    }
}
