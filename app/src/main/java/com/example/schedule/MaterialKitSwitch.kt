package com.example.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

/**
 * Android Material 3 / Material Kit 3 Switch drop-in replacement for the entire app:
 * - Authentic 52dp x 32dp pill track: solid accent fill when ON, surface-container + 2dp outline when OFF
 * - Morphing circular thumb: 16dp (OFF) -> 24dp with animated checkmark (ON) -> 28dp squishy press morph
 * - Smooth spring physics, press halo, and support for both tap & horizontal flick gestures
 */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    if (!LocalMaterialKit3Enabled.current) {
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            thumbContent = thumbContent,
            enabled = enabled,
            colors = colors ?: androidx.compose.material3.SwitchDefaults.colors(),
            interactionSource = interactionSource
        )
        return
    }
    MaterialKitSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = thumbContent,
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource
    )
}

@Composable
fun MaterialKitSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val currentEnabled by rememberUpdatedState(enabled)

    val appButtonAccent = LocalAppButtonColors.current.containerColor
    val fallbackAccent = if (appButtonAccent != Color.Unspecified) {
        appButtonAccent
    } else {
        MaterialTheme.colorScheme.primary
    }

    // Resolve the true vibrant accent regardless of whether caller passed semi-transparent checkedTrackColor or solid checkedTrackColor
    val resolvedAccent = when {
        colors == null -> fallbackAccent
        colors.checkedTrackColor.alpha >= 0.85f && colors.checkedTrackColor != Color.Unspecified -> colors.checkedTrackColor
        colors.checkedThumbColor.alpha >= 0.85f && colors.checkedThumbColor != Color.Unspecified -> colors.checkedThumbColor
        else -> fallbackAccent
    }

    // Detect dark vs light surface reliably even when caller omitted uncheckedTrackColor
    val defaultSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val explicitUnchecked = colors?.uncheckedTrackColor?.takeIf {
        it != Color.Unspecified && it.alpha > 0.2f && it != defaultSurfaceVariant
    }
    val appInputSurface = LocalAppInputColors.current.containerColor.takeIf { it != Color.Unspecified }
    val isDarkSurface = (explicitUnchecked ?: appInputSurface ?: MaterialTheme.colorScheme.surface).luminance() < 0.45f

    val onTrackTarget = if (enabled) resolvedAccent else resolvedAccent.copy(alpha = 0.34f)
    val offTrackTarget = if (isDarkSurface) {
        Color(0xFF2B2D33).copy(alpha = if (enabled) 1f else 0.45f)
    } else {
        Color(0xFFE6E8EE).copy(alpha = if (enabled) 1f else 0.55f)
    }
    val offBorderTarget = if (isDarkSurface) {
        Color(0xFF8E9099).copy(alpha = if (enabled) 1f else 0.35f)
    } else {
        Color(0xFF74777F).copy(alpha = if (enabled) 1f else 0.35f)
    }

    // High-contrast M3 thumb colors: crisp white (or dark charcoal on bright yellow/pastel) when ON; outline tone when OFF
    val onThumbTarget = if (resolvedAccent.luminance() > 0.58f) {
        Color(0xFF1D1B20).copy(alpha = if (enabled) 1f else 0.6f)
    } else {
        Color.White.copy(alpha = if (enabled) 1f else 0.72f)
    }
    val offThumbTarget = if (isDarkSurface) {
        Color(0xFF9EA1AB).copy(alpha = if (enabled) 1f else 0.38f)
    } else {
        Color(0xFF74777F).copy(alpha = if (enabled) 1f else 0.38f)
    }
    val checkStrokeColor = if (resolvedAccent.luminance() > 0.58f) {
        resolvedAccent
    } else {
        resolvedAccent.copy(alpha = if (enabled) 1f else 0.45f)
    }

    var isPressed by remember { mutableStateOf(false) }
    var dragDeltaPx by remember { mutableFloatStateOf(0f) }

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 560f),
        label = "mkSwitchPos"
    )
    val thumbDiameterDp by animateDpAsState(
        targetValue = when {
            isPressed -> 28.dp
            checked -> 24.dp
            else -> 16.dp
        },
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 620f),
        label = "mkSwitchThumbSize"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) onTrackTarget else offTrackTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
        label = "mkSwitchTrackColor"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) onThumbTarget else offThumbTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
        label = "mkSwitchThumbColor"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (checked) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 560f),
        label = "mkSwitchBorderAlpha"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.14f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "mkSwitchHalo"
    )

    val checkPath = remember { Path() }

    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        val released = tryAwaitRelease()
                        isPressed = false
                        if (released) {
                            currentOnCheckedChange?.invoke(!currentChecked)
                        }
                    }
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isPressed = true
                        dragDeltaPx = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragDeltaPx += dragAmount
                    },
                    onDragEnd = {
                        isPressed = false
                        val threshold = 10.dp.toPx()
                        if (dragDeltaPx > threshold && !currentChecked) {
                            currentOnCheckedChange?.invoke(true)
                        } else if (dragDeltaPx < -threshold && currentChecked) {
                            currentOnCheckedChange?.invoke(false)
                        }
                        dragDeltaPx = 0f
                    },
                    onDragCancel = {
                        isPressed = false
                        dragDeltaPx = 0f
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val trackRadius = h * 0.5f

            // 1. Pill Track Fill
            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(trackRadius, trackRadius)
            )

            // 2. Crisp 2dp M3 Outline when unchecked
            if (borderAlpha > 0.01f) {
                val strokeW = 2.dp.toPx()
                val halfStroke = strokeW * 0.5f
                drawRoundRect(
                    color = offBorderTarget.copy(alpha = offBorderTarget.alpha * borderAlpha),
                    topLeft = Offset(halfStroke, halfStroke),
                    size = Size(w - strokeW, h - strokeW),
                    cornerRadius = CornerRadius(trackRadius - halfStroke, trackRadius - halfStroke),
                    style = Stroke(width = strokeW)
                )
            }

            // Thumb horizontal center travels smoothly from h/2 (left) to w - h/2 (right)
            val startCx = h * 0.5f
            val endCx = w - h * 0.5f
            val thumbCx = startCx + (endCx - startCx) * thumbProgress
            val thumbCy = h * 0.5f
            val thumbR = thumbDiameterDp.toPx() * 0.5f

            // 3. Soft M3 state-layer halo on press
            if (haloAlpha > 0.005f) {
                drawCircle(
                    color = (if (checked) resolvedAccent else offThumbTarget).copy(alpha = haloAlpha),
                    radius = 20.dp.toPx(),
                    center = Offset(thumbCx, thumbCy)
                )
            }

            // 4. Morphing Circular Thumb
            drawCircle(
                color = thumbColor,
                radius = thumbR,
                center = Offset(thumbCx, thumbCy)
            )

            // 5. Crisp animated Material Kit 3 Checkmark inside the ON thumb (unless custom thumbContent provided)
            if (thumbContent == null && thumbProgress > 0.35f) {
                val checkAlpha = ((thumbProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val s = thumbR * (0.58f + 0.14f * checkAlpha)
                checkPath.reset()
                checkPath.moveTo(thumbCx - s * 0.56f, thumbCy + s * 0.02f)
                checkPath.lineTo(thumbCx - s * 0.12f, thumbCy + s * 0.48f)
                checkPath.lineTo(thumbCx + s * 0.62f, thumbCy - s * 0.42f)
                drawPath(
                    path = checkPath,
                    color = checkStrokeColor.copy(alpha = checkStrokeColor.alpha * checkAlpha),
                    style = Stroke(
                        width = 2.0.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}
