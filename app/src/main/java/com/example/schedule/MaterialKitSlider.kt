package com.example.schedule

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Android Material 3 Expressive / Material Kit Slider drop-in replacement for the entire app:
 * - 16dp thick pill track with asymmetric corners (8dp outer pill, 2dp inner edges facing thumb)
 * - Clean 6dp separation gap on both sides of the vertical capsule handle
 * - Spring-animated vertical pill thumb (4dp x 36dp resting -> 2.5dp x 40dp active) + soft press halo
 * - Authentic M3 end stop indicator dot + discrete step tick dots + subtle endpoint/step haptics
 * - Scroll-safe horizontal drag + tap-to-seek (never hijacks vertical LazyColumn scrolling)
 */
@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    MaterialKitSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource
    )
}

@Composable
fun MaterialKitSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).let { if (it <= 1e-6f) 1f else it }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentSteps by rememberUpdatedState(steps.coerceAtLeast(0))

    val appButtonAccent = LocalAppButtonColors.current.containerColor
    val fallbackAccent = if (appButtonAccent != Color.Unspecified) {
        appButtonAccent
    } else {
        MaterialTheme.colorScheme.primary
    }

    val activeColor = when {
        colors != null -> if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
        enabled -> fallbackAccent
        else -> fallbackAccent.copy(alpha = 0.38f)
    }
    val thumbColor = when {
        colors != null -> if (enabled) colors.thumbColor else colors.disabledThumbColor
        enabled -> fallbackAccent
        else -> fallbackAccent.copy(alpha = 0.38f)
    }
    val rawInactive = when {
        colors != null -> if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
        else -> activeColor.copy(alpha = if (enabled) 0.22f else 0.12f)
    }
    // Keep the thick 16dp Material Kit inactive pill softly tinted instead of a heavy opaque bar
    val inactiveColor = if (colors != null) {
        val softAlpha = when {
            !enabled -> 0.12f
            rawInactive.alpha > 0.42f -> 0.24f
            else -> rawInactive.alpha.coerceIn(0.16f, 0.36f)
        }
        rawInactive.copy(alpha = softAlpha)
    } else {
        rawInactive
    }
    val activeTickColor = if (activeColor.luminance() > 0.55f) {
        Color(0xFF1A1C1E).copy(alpha = 0.42f)
    } else {
        Color.White.copy(alpha = 0.52f)
    }
    val inactiveTickColor = activeColor.copy(alpha = if (enabled) 0.48f else 0.20f)

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }

    val activeInteraction = isPressed || isDragging

    // Smooth M3 Expressive spring physics for the vertical handle
    val handleWidthDp by animateDpAsState(
        targetValue = if (activeInteraction) 2.5.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "mkSliderHandleW"
    )
    val handleHeightDp by animateDpAsState(
        targetValue = if (activeInteraction) 40.dp else 34.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "mkSliderHandleH"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (activeInteraction) 0.16f else 0f,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = 500f),
        label = "mkSliderHalo"
    )

    val rawFraction = ((value - start) / span).coerceIn(0f, 1f)
    val snappedFraction = if (currentSteps > 0) {
        val intervals = currentSteps + 1
        (rawFraction * intervals).roundToInt().toFloat() / intervals.toFloat()
    } else {
        rawFraction
    }

    val activePath = remember { Path() }
    val inactivePath = remember { Path() }

    fun emitValueForX(xPx: Float, padPx: Float) {
        if (!currentEnabled || trackWidthPx <= padPx * 2f) return
        val usable = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
        var frac = ((xPx - padPx) / usable).coerceIn(0f, 1f)
        if (currentSteps > 0) {
            val intervals = currentSteps + 1
            val bucket = (frac * intervals).roundToInt().coerceIn(0, intervals)
            frac = bucket.toFloat() / intervals.toFloat()
            if (bucket != lastHapticBucket) {
                if (lastHapticBucket != -1) AppHapticManager.playTick()
                lastHapticBucket = bucket
            }
        } else {
            val edgeBucket = when {
                frac <= 0.002f -> 0
                frac >= 0.998f -> 2
                else -> 1
            }
            if (edgeBucket != lastHapticBucket && (edgeBucket == 0 || edgeBucket == 2)) {
                if (lastHapticBucket != -1) AppHapticManager.playTick()
            }
            lastHapticBucket = edgeBucket
        }
        val mapped = (start + frac * span).coerceIn(start, end)
        currentOnValueChange(mapped)
    }

    // Reserve small horizontal inset so the press halo and handle never clip at edges
    val horizontalInsetDp = 6.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(enabled, start, end, currentSteps) {
                if (!enabled) return@pointerInput
                val padPx = horizontalInsetDp.toPx()
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    isPressed = true
                    isDragging = false
                    lastHapticBucket = -1
                    var lockedHorizontal = false
                    var cancelledByVerticalScroll = false
                    var finishedInvoked = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!cancelledByVerticalScroll) {
                                    // Clean tap or drag finish -> commit final position
                                    emitValueForX(change.position.x, padPx)
                                    finishedInvoked = true
                                    currentOnFinished?.invoke()
                                }
                                break
                            }
                            val dx = change.position.x - downPos.x
                            val dy = change.position.y - downPos.y
                            if (!lockedHorizontal) {
                                if (kotlin.math.abs(dy) > touchSlop && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.4f) {
                                    // User is scrolling the parent list vertically -> yield cleanly
                                    cancelledByVerticalScroll = true
                                    break
                                }
                                if (kotlin.math.abs(dx) > 4f || kotlin.math.abs(dy) < touchSlop) {
                                    if (kotlin.math.abs(dx) > touchSlop * 0.35f) {
                                        lockedHorizontal = true
                                        isDragging = true
                                        change.consume()
                                        emitValueForX(change.position.x, padPx)
                                    }
                                }
                            } else {
                                change.consume()
                                emitValueForX(change.position.x, padPx)
                            }
                        }
                    } finally {
                        if (lockedHorizontal && !finishedInvoked && !cancelledByVerticalScroll) {
                            currentOnFinished?.invoke()
                        }
                        isPressed = false
                        isDragging = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            val padPx = horizontalInsetDp.toPx()
            val trackStart = padPx
            val trackEnd = (w - padPx).coerceAtLeast(trackStart + 1f)
            val usableW = (trackEnd - trackStart).coerceAtLeast(1f)
            val cy = h * 0.5f

            val trackH = 16.dp.toPx()
            val trackTop = cy - trackH * 0.5f
            val trackBottom = cy + trackH * 0.5f
            val outerR = CornerRadius(trackH * 0.5f, trackH * 0.5f)
            val innerR = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

            val handleW = handleWidthDp.toPx()
            val handleH = handleHeightDp.toPx()
            val gapPx = 6.dp.toPx()
            val thumbCx = trackStart + usableW * snappedFraction

            // 1. Active left pill segment (rounded 8dp left, crisp 2.5dp right facing gap)
            val activeRight = (thumbCx - handleW * 0.5f - gapPx).coerceAtMost(trackEnd)
            if (activeRight - trackStart > 2f) {
                activePath.reset()
                activePath.addRoundRect(
                    RoundRect(
                        rect = Rect(trackStart, trackTop, activeRight, trackBottom),
                        topLeft = outerR,
                        bottomLeft = outerR,
                        topRight = innerR,
                        bottomRight = innerR
                    )
                )
                drawPath(activePath, color = activeColor)
            }

            // 2. Inactive right pill segment (crisp 2.5dp left facing gap, rounded 8dp right)
            val inactiveLeft = (thumbCx + handleW * 0.5f + gapPx).coerceAtLeast(trackStart)
            if (trackEnd - inactiveLeft > 2f) {
                inactivePath.reset()
                inactivePath.addRoundRect(
                    RoundRect(
                        rect = Rect(inactiveLeft, trackTop, trackEnd, trackBottom),
                        topLeft = innerR,
                        bottomLeft = innerR,
                        topRight = outerR,
                        bottomRight = outerR
                    )
                )
                drawPath(inactivePath, color = inactiveColor)
            }

            // 3. Discrete step tick dots (when steps > 0) OR iconic M3 end stop dot
            val dotR = 2.dp.toPx()
            if (currentSteps > 0) {
                val intervals = currentSteps + 1
                for (i in 0..intervals) {
                    val f = i.toFloat() / intervals.toFloat()
                    val tx = trackStart + usableW * f
                    // Skip dots obscured by the thumb or its side gaps
                    if (kotlin.math.abs(tx - thumbCx) < handleW * 0.5f + gapPx + dotR * 1.4f) continue
                    val clampedTx = tx.coerceIn(trackStart + trackH * 0.5f, trackEnd - trackH * 0.5f)
                    val isOnActive = clampedTx < thumbCx
                    drawCircle(
                        color = if (isOnActive) activeTickColor else inactiveTickColor,
                        radius = dotR,
                        center = Offset(clampedTx, cy)
                    )
                }
            } else {
                // Signature Material 3 Expressive stop indicator dot at far right end of inactive track
                val stopDotX = trackEnd - trackH * 0.5f
                if (stopDotX > inactiveLeft + dotR * 2.2f) {
                    drawCircle(
                        color = activeColor.copy(alpha = if (enabled) 0.72f else 0.25f),
                        radius = dotR,
                        center = Offset(stopDotX, cy)
                    )
                }
            }

            // 4. Soft press/drag halo behind vertical handle
            val safeHaloAlpha = haloAlpha.coerceIn(0f, 1f)
            if (safeHaloAlpha > 0.005f) {
                val haloW = 18.dp.toPx()
                val haloH = handleH + 8.dp.toPx()
                drawRoundRect(
                    color = thumbColor.copy(alpha = safeHaloAlpha),
                    topLeft = Offset(thumbCx - haloW * 0.5f, cy - haloH * 0.5f),
                    size = androidx.compose.ui.geometry.Size(haloW, haloH),
                    cornerRadius = CornerRadius(haloW * 0.5f, haloW * 0.5f)
                )
            }

            // 5. Crisp Material Kit vertical capsule handle
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbCx - handleW * 0.5f, cy - handleH * 0.5f),
                size = androidx.compose.ui.geometry.Size(handleW, handleH),
                cornerRadius = CornerRadius(handleW * 0.5f, handleW * 0.5f)
            )
        }
    }
}
