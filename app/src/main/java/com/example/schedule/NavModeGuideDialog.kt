package com.example.schedule

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

/**
 * Interactive looping animated guide shown when the user selects non-default navigation modes
 * (Hold radial menu or Swipe gesture) in Customization.
 */
@Composable
fun NavModeVideoGuideDialog(
    mode: NavigationMode,
    isDarkTheme: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val stageBg = if (isDarkTheme) Color(0xFF0A0A0D) else Color(0xFFF2F2F7)
    val hairline = if (isDarkTheme) Color(0x22FFFFFF) else Color(0x14000000)
    val titleColor = if (isDarkTheme) Color(0xFFF5F5F7) else Color(0xFF1D1D1F)
    val subColor = Color(0xFF86868B)
    val activeAccent = if (accentColor.alpha > 0.1f) accentColor else Color(0xFF007AFF)

    val durationMs = if (mode == NavigationMode.Hold) 4600 else 3800
    val infiniteTransition = rememberInfiniteTransition(label = "navGuideLoop")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "navGuideProgress"
    )

    val activeStepIndex = when (mode) {
        NavigationMode.Hold -> when {
            progress < 0.42f -> 0
            progress < 0.64f -> 1
            else -> 2
        }
        NavigationMode.Swipe -> when {
            progress < 0.52f -> 0
            else -> 1
        }
        NavigationMode.Buttons -> 0
    }

    val steps = when (mode) {
        NavigationMode.Hold -> listOf(
            "Зажмите палец на экране на полсекунды",
            "Появится круговое меню разделов",
            "Нажмите на нужную вкладку для перехода"
        )
        NavigationMode.Swipe -> listOf(
            "Проведите пальцем влево, чтобы открыть следующий экран",
            "Проведите вправо, чтобы вернуться обратно"
        )
        NavigationMode.Buttons -> listOf("Используйте 4 кнопки навигации внизу экрана")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cardShape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 400.dp)
                .clip(cardShape)
                .background(cardBg)
                .border(0.75.dp, hairline, cardShape)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Guide badge + close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(activeAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Видеогид",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = activeAccent
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
                        .clickable {
                            AppHapticManager.playClick()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Закрыть",
                        tint = subColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = when (mode) {
                    NavigationMode.Hold -> "Навигация «Зажатие»"
                    NavigationMode.Swipe -> "Навигация «Свайп»"
                    NavigationMode.Buttons -> "Навигация «Кнопки»"
                },
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = titleColor,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (mode) {
                    NavigationMode.Hold -> "Быстрое переключение через круговое меню"
                    NavigationMode.Swipe -> "Плавное перелистывание экранов жестами"
                    NavigationMode.Buttons -> "Классическая панель внизу экрана"
                },
                fontSize = 14.sp,
                color = subColor,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Animated Video-Like Stage
            val stageShape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(258.dp)
                    .clip(stageShape)
                    .background(stageBg)
                    .border(0.75.dp, hairline, stageShape)
            ) {
                when (mode) {
                    NavigationMode.Hold -> HoldGestureAnimatedPreview(
                        progress = progress,
                        isDarkTheme = isDarkTheme,
                        accent = activeAccent,
                        modifier = Modifier.fillMaxSize().padding(top = 14.dp, bottom = 18.dp)
                    )
                    NavigationMode.Swipe -> SwipeGestureAnimatedPreview(
                        progress = progress,
                        isDarkTheme = isDarkTheme,
                        accent = activeAccent,
                        modifier = Modifier.fillMaxSize().padding(top = 14.dp, bottom = 18.dp)
                    )
                    NavigationMode.Buttons -> Unit
                }

                // Video-style scrubbing progress track at bottom of stage
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                            .clip(CircleShape)
                            .background(activeAccent)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Synced Step Instructions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                steps.forEachIndexed { idx, stepText ->
                    val isCurrent = idx == activeStepIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (isCurrent) activeAccent.copy(alpha = if (isDarkTheme) 0.15f else 0.10f)
                                else if (isDarkTheme) Color(0xFF2C2C2E).copy(alpha = 0.45f) else Color(0xFFF5F5F7)
                            )
                            .border(
                                width = if (isCurrent) 1.dp else 0.5.dp,
                                color = if (isCurrent) activeAccent.copy(alpha = 0.5f) else hairline,
                                shape = RoundedCornerShape(13.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isCurrent) activeAccent else subColor.copy(alpha = 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurrent) Color.White else titleColor
                            )
                        }
                        Text(
                            text = stepText,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isCurrent) titleColor else subColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val btnInteraction = remember { MutableInteractionSource() }
            val btnPressed by btnInteraction.collectIsPressedAsState()
            val btnScale by animateFloatAsState(
                targetValue = if (btnPressed) 0.97f else 1f,
                animationSpec = spring(stiffness = 550f, dampingRatio = 0.72f),
                label = "guideOkScale"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(btnScale)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(activeAccent)
                    .clickable(
                        interactionSource = btnInteraction,
                        indication = null
                    ) {
                        AppHapticManager.playClick()
                        onDismiss()
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Понятно",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun HoldGestureAnimatedPreview(
    progress: Float,
    isDarkTheme: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val phoneH = size.height
        val phoneW = (phoneH * 0.58f).coerceAtMost(size.width * 0.68f)
        val phoneLeft = (size.width - phoneW) / 2f
        val phoneTop = 0f
        val phoneCorner = phoneW * 0.16f

        val bezelColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFD2D2D7)
        val screenBg = if (isDarkTheme) Color(0xFF14151B) else Color(0xFFFFFFFF)
        val mockCard = if (isDarkTheme) Color(0xFF232530) else Color(0xFFEEEEF3)
        val mockCardAlt = if (isDarkTheme) Color(0xFF1F2736) else Color(0xFFE7EFFD)

        // Phone body
        drawRoundRect(
            color = screenBg,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(phoneCorner, phoneCorner)
        )
        drawRoundRect(
            color = bezelColor,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(phoneCorner, phoneCorner),
            style = Stroke(width = 2.5.dp.toPx())
        )

        // Dynamic island pill
        val islandW = phoneW * 0.28f
        val islandH = phoneH * 0.032f
        drawRoundRect(
            color = if (isDarkTheme) Color(0xFF000000) else Color(0xFF1D1D1F),
            topLeft = Offset(phoneLeft + (phoneW - islandW) / 2f, phoneTop + phoneH * 0.04f),
            size = Size(islandW, islandH),
            cornerRadius = CornerRadius(islandH, islandH)
        )

        // Screen switches to page 2 ("Оценки") after radial item tap (progress >= 0.78)
        val switchedScreen = smoothStep(0.76f, 0.84f, progress)
        val padX = phoneW * 0.10f
        val innerW = phoneW - padX * 2f

        clipRect(phoneLeft + 2f, phoneTop + 2f, phoneLeft + phoneW - 2f, phoneTop + phoneH - 2f) {
            // Mock schedule screen cards (fade out when switched)
            val schedAlpha = 1f - switchedScreen
            if (schedAlpha > 0.01f) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.85f * schedAlpha),
                    topLeft = Offset(phoneLeft + padX, phoneTop + phoneH * 0.13f),
                    size = Size(innerW * 0.45f, phoneH * 0.045f),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                for (i in 0..3) {
                    val top = phoneTop + phoneH * (0.22f + i * 0.165f)
                    drawRoundRect(
                        color = mockCard.copy(alpha = schedAlpha),
                        topLeft = Offset(phoneLeft + padX, top),
                        size = Size(innerW, phoneH * 0.13f),
                        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                    )
                    drawRoundRect(
                        color = accent.copy(alpha = 0.45f * schedAlpha),
                        topLeft = Offset(phoneLeft + padX + 8.dp.toPx(), top + 8.dp.toPx()),
                        size = Size(innerW * 0.22f, phoneH * 0.032f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            // Mock marks screen cards (fade in after tap!)
            if (switchedScreen > 0.01f) {
                drawRoundRect(
                    color = Color(0xFF34C759).copy(alpha = 0.9f * switchedScreen),
                    topLeft = Offset(phoneLeft + padX, phoneTop + phoneH * 0.13f),
                    size = Size(innerW * 0.55f, phoneH * 0.045f),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                // Summary bento box
                drawRoundRect(
                    color = mockCardAlt.copy(alpha = switchedScreen),
                    topLeft = Offset(phoneLeft + padX, phoneTop + phoneH * 0.22f),
                    size = Size(innerW, phoneH * 0.22f),
                    cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
                )
                for (i in 0..1) {
                    val top = phoneTop + phoneH * (0.49f + i * 0.17f)
                    drawRoundRect(
                        color = mockCard.copy(alpha = switchedScreen),
                        topLeft = Offset(phoneLeft + padX, top),
                        size = Size(innerW, phoneH * 0.13f),
                        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                    )
                }
            }

            // Center point for Hold gesture
            val center = Offset(phoneLeft + phoneW * 0.5f, phoneTop + phoneH * 0.54f)

            // Phase 1: Charging aura (0.12 -> 0.42)
            val chargeProgress = smoothStep(0.12f, 0.42f, progress)
            val isCharging = progress in 0.10f..0.44f
            if (isCharging) {
                val auraR = phoneW * 0.19f
                drawCircle(
                    color = accent.copy(alpha = 0.18f),
                    radius = auraR,
                    center = center
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * chargeProgress,
                    useCenter = false,
                    topLeft = Offset(center.x - auraR, center.y - auraR),
                    size = Size(auraR * 2f, auraR * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Phase 2: Radial menu open (0.42 -> 0.78)
            val radialOpen = when {
                progress < 0.42f -> 0f
                progress < 0.52f -> smoothStep(0.42f, 0.52f, progress)
                progress < 0.76f -> 1f
                progress < 0.83f -> 1f - smoothStep(0.76f, 0.83f, progress)
                else -> 0f
            }

            val orbitR = phoneW * 0.28f * radialOpen
            val targetAngleRad = (-PI / 4.0).toFloat() // Top-right node ("Оценки")
            val targetNodePos = Offset(
                center.x + cos(targetAngleRad) * orbitR,
                center.y + sin(targetAngleRad) * orbitR
            )

            if (radialOpen > 0.02f) {
                // Dim backdrop inside phone
                drawRect(
                    color = Color.Black.copy(alpha = 0.48f * radialOpen),
                    topLeft = Offset(phoneLeft, phoneTop),
                    size = Size(phoneW, phoneH)
                )

                val angles = listOf(-3f * PI.toFloat() / 4f, -PI.toFloat() / 4f, PI.toFloat() / 4f, 3f * PI.toFloat() / 4f)
                val nodeHighlighted = progress in 0.68f..0.80f
                angles.forEachIndexed { idx, angle ->
                    val nodePos = Offset(
                        center.x + cos(angle) * orbitR,
                        center.y + sin(angle) * orbitR
                    )
                    val isTarget = idx == 1 && nodeHighlighted
                    val nodeR = phoneW * (if (isTarget) 0.135f else 0.115f) * radialOpen
                    drawCircle(
                        color = if (isTarget) accent else if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFFFFFFF),
                        radius = nodeR,
                        center = nodePos
                    )
                    drawCircle(
                        color = if (isTarget) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f),
                        radius = nodeR,
                        center = nodePos,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Inner glyph dot/bar representing tab icon
                    drawCircle(
                        color = if (isTarget) Color.White else accent.copy(alpha = 0.9f),
                        radius = nodeR * 0.34f,
                        center = nodePos
                    )
                }
            }

            // Animated finger touch indicator
            val fingerPos: Offset
            val fingerAlpha: Float
            val fingerScale: Float
            when {
                progress < 0.12f -> {
                    val t = smoothStep(0f, 0.12f, progress)
                    fingerPos = Offset(center.x, lerpFloat(center.y + phoneH * 0.16f, center.y, t))
                    fingerAlpha = t
                    fingerScale = lerpFloat(1.15f, 0.92f, t)
                }
                progress < 0.44f -> {
                    fingerPos = center
                    fingerAlpha = 1f
                    fingerScale = 0.90f
                }
                progress < 0.54f -> {
                    val t = smoothStep(0.44f, 0.54f, progress)
                    fingerPos = center
                    fingerAlpha = lerpFloat(1f, 0.45f, t)
                    fingerScale = lerpFloat(0.90f, 1.12f, t)
                }
                progress < 0.68f -> {
                    val t = smoothStep(0.54f, 0.68f, progress)
                    fingerPos = Offset(
                        lerpFloat(center.x, targetNodePos.x, t),
                        lerpFloat(center.y, targetNodePos.y, t)
                    )
                    fingerAlpha = lerpFloat(0.45f, 1f, t)
                    fingerScale = 1.05f
                }
                progress < 0.78f -> {
                    fingerPos = targetNodePos
                    fingerAlpha = 1f
                    fingerScale = 0.86f
                }
                else -> {
                    val t = smoothStep(0.78f, 0.88f, progress)
                    fingerPos = targetNodePos
                    fingerAlpha = 1f - t
                    fingerScale = lerpFloat(0.86f, 1.2f, t)
                }
            }

            if (fingerAlpha > 0.02f) {
                val baseFingerR = phoneW * 0.095f * fingerScale
                drawCircle(
                    color = Color.White.copy(alpha = 0.30f * fingerAlpha),
                    radius = baseFingerR * 1.45f,
                    center = fingerPos
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f * fingerAlpha),
                    radius = baseFingerR,
                    center = fingerPos
                )
                drawCircle(
                    color = accent.copy(alpha = 0.85f * fingerAlpha),
                    radius = baseFingerR,
                    center = fingerPos,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun SwipeGestureAnimatedPreview(
    progress: Float,
    isDarkTheme: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val phoneH = size.height
        val phoneW = (phoneH * 0.58f).coerceAtMost(size.width * 0.68f)
        val phoneLeft = (size.width - phoneW) / 2f
        val phoneTop = 0f
        val phoneCorner = phoneW * 0.16f

        val bezelColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFD2D2D7)
        val screenBg = if (isDarkTheme) Color(0xFF14151B) else Color(0xFFFFFFFF)
        val mockCard = if (isDarkTheme) Color(0xFF232530) else Color(0xFFEEEEF3)
        val mockCardAlt = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE7EFFD)

        // Phone body
        drawRoundRect(
            color = screenBg,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(phoneCorner, phoneCorner)
        )
        drawRoundRect(
            color = bezelColor,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(phoneCorner, phoneCorner),
            style = Stroke(width = 2.5.dp.toPx())
        )

        // Dynamic island
        val islandW = phoneW * 0.28f
        val islandH = phoneH * 0.032f
        drawRoundRect(
            color = if (isDarkTheme) Color(0xFF000000) else Color(0xFF1D1D1F),
            topLeft = Offset(phoneLeft + (phoneW - islandW) / 2f, phoneTop + phoneH * 0.04f),
            size = Size(islandW, islandH),
            cornerRadius = CornerRadius(islandH, islandH)
        )

        // Page slide progress: 0 -> 1 on swipe left (0.14..0.44), hold (0.44..0.56), 1 -> 0 on swipe right (0.56..0.86)
        val pageOffset = when {
            progress < 0.14f -> 0f
            progress < 0.44f -> smoothStep(0.14f, 0.44f, progress)
            progress < 0.56f -> 1f
            progress < 0.86f -> 1f - smoothStep(0.56f, 0.86f, progress)
            else -> 0f
        }

        val padX = phoneW * 0.10f
        val innerW = phoneW - padX * 2f

        clipRect(phoneLeft + 3f, phoneTop + phoneH * 0.10f, phoneLeft + phoneW - 3f, phoneTop + phoneH - 3f) {
            // Page 0: Schedule
            val p0Left = phoneLeft - pageOffset * phoneW
            drawRoundRect(
                color = accent.copy(alpha = 0.88f),
                topLeft = Offset(p0Left + padX, phoneTop + phoneH * 0.14f),
                size = Size(innerW * 0.48f, phoneH * 0.045f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            for (i in 0..3) {
                val top = phoneTop + phoneH * (0.23f + i * 0.155f)
                drawRoundRect(
                    color = mockCard,
                    topLeft = Offset(p0Left + padX, top),
                    size = Size(innerW, phoneH * 0.12f),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )
            }

            // Page 1: Marks
            val p1Left = p0Left + phoneW
            drawRoundRect(
                color = Color(0xFF34C759).copy(alpha = 0.9f),
                topLeft = Offset(p1Left + padX, phoneTop + phoneH * 0.14f),
                size = Size(innerW * 0.54f, phoneH * 0.045f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = mockCardAlt,
                topLeft = Offset(p1Left + padX, phoneTop + phoneH * 0.23f),
                size = Size(innerW, phoneH * 0.22f),
                cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
            )
            for (i in 0..1) {
                val top = phoneTop + phoneH * (0.50f + i * 0.16f)
                drawRoundRect(
                    color = mockCard,
                    topLeft = Offset(p1Left + padX, top),
                    size = Size(innerW, phoneH * 0.125f),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )
            }

            // Bottom page indicator dots inside phone
            val dotY = phoneTop + phoneH * 0.91f
            val dotGap = 9.dp.toPx()
            val activeDot = if (pageOffset > 0.5f) 1 else 0
            for (i in 0..2) {
                val dx = phoneLeft + phoneW / 2f + (i - 1) * dotGap
                drawCircle(
                    color = if (i == activeDot) accent else bezelColor.copy(alpha = 0.65f),
                    radius = if (i == activeDot) 3.2.dp.toPx() else 2.2.dp.toPx(),
                    center = Offset(dx, dotY)
                )
            }

            // Swipe finger + motion trail
            val fingerY = phoneTop + phoneH * 0.58f
            val leftX = phoneLeft + phoneW * 0.22f
            val rightX = phoneLeft + phoneW * 0.78f

            val isSwipingLeft = progress in 0.08f..0.48f
            val isSwipingRight = progress in 0.52f..0.92f
            if (isSwipingLeft || isSwipingRight) {
                val fingerX: Float
                val trailStartX: Float
                val alpha: Float
                if (isSwipingLeft) {
                    val moveT = smoothStep(0.14f, 0.44f, progress)
                    fingerX = lerpFloat(rightX, leftX, moveT)
                    trailStartX = lerpFloat(rightX, rightX - (rightX - leftX) * 0.35f, moveT)
                    alpha = when {
                        progress < 0.14f -> smoothStep(0.08f, 0.14f, progress)
                        progress > 0.42f -> 1f - smoothStep(0.42f, 0.48f, progress)
                        else -> 1f
                    }
                } else {
                    val moveT = smoothStep(0.56f, 0.86f, progress)
                    fingerX = lerpFloat(leftX, rightX, moveT)
                    trailStartX = lerpFloat(leftX, leftX + (rightX - leftX) * 0.35f, moveT)
                    alpha = when {
                        progress < 0.56f -> smoothStep(0.52f, 0.56f, progress)
                        progress > 0.84f -> 1f - smoothStep(0.84f, 0.92f, progress)
                        else -> 1f
                    }
                }

                // Soft swipe motion trail
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = if (isSwipingLeft) listOf(
                            accent.copy(alpha = 0.75f * alpha),
                            accent.copy(alpha = 0f)
                        ) else listOf(
                            accent.copy(alpha = 0f),
                            accent.copy(alpha = 0.75f * alpha)
                        ),
                        startX = minOf(fingerX, trailStartX),
                        endX = maxOf(fingerX, trailStartX)
                    ),
                    start = Offset(trailStartX, fingerY),
                    end = Offset(fingerX, fingerY),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val fingerR = phoneW * 0.095f
                drawCircle(
                    color = Color.White.copy(alpha = 0.32f * alpha),
                    radius = fingerR * 1.4f,
                    center = Offset(fingerX, fingerY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.94f * alpha),
                    radius = fingerR,
                    center = Offset(fingerX, fingerY)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.9f * alpha),
                    radius = fingerR,
                    center = Offset(fingerX, fingerY),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }
    }
}
