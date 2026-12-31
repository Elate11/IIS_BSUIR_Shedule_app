package com.example.schedule

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Android 16 Material Kit 3 Expressive Bubble Lesson Card:
 * - Rounded color-coded tonal bubble (Green ЛК, Purple ПЗ, Orange ЛР, Red ЭКЗ, Blue КОНС, Gold ЗАЧ)
 * - Diagonal repeating Material Kit 3 typographic wallpaper of tiny lesson-type labels in background
 * - Symmetric layout: Start Time (left) | Short Subject + Auditory pill (center) | End Time (right)
 * - Live Material 3 Expressive pill progress bar along the bottom that fills smoothly as the class progresses
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MaterialKitBubbleLessonCard(
    lesson: Lesson,
    minAccent: Color,
    isDarkTheme: Boolean,
    currentTimeMillis: Long,
    hasNotes: Boolean = false,
    notePreview: String? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val rawType = lesson.lessonType.trim()
    val isLecture = rawType.contains("ЛК", ignoreCase = true) || rawType.contains("Лекц", ignoreCase = true)
    val isPractice = rawType.contains("ПЗ", ignoreCase = true) || rawType.contains("Практ", ignoreCase = true)
    val isLab = rawType.contains("ЛР", ignoreCase = true) || rawType.contains("Лаб", ignoreCase = true)
    val isExam = rawType.contains("Экзамен", ignoreCase = true) || rawType.equals("Экз", ignoreCase = true)
    val isConsult = rawType.contains("Консульт", ignoreCase = true) || rawType.equals("Конс", ignoreCase = true)
    val isCredit = rawType.contains("Зачет", ignoreCase = true) ||
        rawType.contains("Зачёт", ignoreCase = true) ||
        rawType.contains("Дифф", ignoreCase = true) ||
        rawType.equals("Зач", ignoreCase = true)

    val patternLabel = when {
        isLecture -> "ЛК"
        isPractice -> "ПЗ"
        isLab -> "ЛР"
        isExam -> "ЭКЗ"
        isConsult -> "КОНС"
        isCredit -> "ЗАЧ"
        rawType.isNotBlank() -> rawType.take(4).uppercase()
        else -> "ПАРА"
    }

    val topSessionLabel = when {
        isExam -> "Экзамен"
        isConsult -> "Консультация"
        isCredit -> if (rawType.contains("Дифф", ignoreCase = true)) "Дифф. зачет" else "Зачет"
        else -> null
    }

    // Rich Material You tonal container + vibrant accent + high-contrast ink per lesson type
    val (bubbleBg, accentCol, primaryInk, secondaryInk) = when {
        isLecture -> if (isDarkTheme) {
            listOf(Color(0xFF173524).copy(alpha = 0.92f), Color(0xFF4ADE80), Color(0xFFEDFFF3), Color(0xFFA7E3BC))
        } else {
            listOf(Color(0xFFD9F7E4), Color(0xFF15803D), Color(0xFF0A2E19), Color(0xFF285E3B))
        }
        isPractice -> if (isDarkTheme) {
            listOf(Color(0xFF2D1C46).copy(alpha = 0.92f), Color(0xFFC084FC), Color(0xFFF8EEFF), Color(0xFFD6B4F8))
        } else {
            listOf(Color(0xFFF1E3FF), Color(0xFF7E22CE), Color(0xFF270B42), Color(0xFF5B3185))
        }
        isLab -> if (isDarkTheme) {
            listOf(Color(0xFF3E220F).copy(alpha = 0.92f), Color(0xFFFB923C), Color(0xFFFFF4EA), Color(0xFFF6C296))
        } else {
            listOf(Color(0xFFFFEAD6), Color(0xFFC2410C), Color(0xFF3A1705), Color(0xFF7C3B1A))
        }
        isExam -> if (isDarkTheme) {
            listOf(Color(0xFF42181D).copy(alpha = 0.92f), Color(0xFFFF6961), Color(0xFFFFF0F1), Color(0xFFF7B5B8))
        } else {
            listOf(Color(0xFFFFE2E5), Color(0xFFD70015), Color(0xFF3E0A10), Color(0xFF83222C))
        }
        isConsult -> if (isDarkTheme) {
            listOf(Color(0xFF142D47).copy(alpha = 0.92f), Color(0xFF64D2FF), Color(0xFFEDF8FF), Color(0xFFA7D9F5))
        } else {
            listOf(Color(0xFFDDF1FF), Color(0xFF0066CC), Color(0xFF08233D), Color(0xFF245482))
        }
        isCredit -> if (isDarkTheme) {
            listOf(Color(0xFF3D2C0F).copy(alpha = 0.92f), Color(0xFFFFB340), Color(0xFFFFF9EA), Color(0xFFF3D094))
        } else {
            listOf(Color(0xFFFEF1C7), Color(0xFFB45309), Color(0xFF381F05), Color(0xFF7A4B14))
        }
        else -> if (isDarkTheme) {
            listOf(Color(0xFF1F2430).copy(alpha = 0.92f), minAccent, Color(0xFFF4F6FB), Color(0xFFB5BCD0))
        } else {
            listOf(Color(0xFFEAEFF8), minAccent, Color(0xFF171C26), Color(0xFF4A5366))
        }
    }

    val cleanAuditory = remember(lesson.auditory, lesson.title, lesson.lessonType) {
        val raw = lesson.auditory.trim()
        when {
            raw.isNotBlank() -> raw.replace(Regex("^(ауд\\.?\\s*|aud\\.?\\s*)", RegexOption.IGNORE_CASE), "").trim()
            lesson.title.contains("Физ", ignoreCase = true) || lesson.lessonType.contains("Физ", ignoreCase = true) -> "спортзал"
            else -> "—"
        }
    }
    val shortTitle = remember(lesson.title, lesson.subgroup) {
        if (lesson.subgroup != 0) "${lesson.title} (${lesson.subgroup} п.)" else lesson.title
    }

    // Compute live real-time progress fraction (0..1) and remaining minutes
    val (rawProgress, remainingMin) = remember(currentTimeMillis, lesson.isActive, lesson.progress, lesson.startTime, lesson.endTime) {
        val baseProg = (lesson.progress ?: 0f).coerceIn(0f, 1f)
        if (lesson.isActive) {
            fun parseMins(t: String): Int {
                val p = t.trim().split(":")
                val h = p.getOrNull(0)?.trim()?.toIntOrNull() ?: return -1
                val m = p.getOrNull(1)?.trim()?.toIntOrNull() ?: return -1
                return h * 60 + m
            }
            val sMin = parseMins(lesson.startTime)
            val eMin = parseMins(lesson.endTime)
            if (sMin >= 0 && eMin > sMin) {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
                val nowSec = cal.get(java.util.Calendar.HOUR_OF_DAY) * 3600 +
                    cal.get(java.util.Calendar.MINUTE) * 60 +
                    cal.get(java.util.Calendar.SECOND)
                val startSec = sMin * 60
                val endSec = eMin * 60
                val frac = ((nowSec - startSec).toFloat() / (endSec - startSec).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val remMin = ((endSec - nowSec).coerceAtLeast(0) + 59) / 60
                frac to remMin
            } else {
                baseProg to null
            }
        } else {
            baseProg to null
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "bubbleLessonProgress"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f),
        label = "bubbleCardScale"
    )
    val cardCorner by animateDpAsState(
        targetValue = if (isPressed) 18.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "bubbleCardCorner"
    )

    // Pre-allocated native paint for zero-alloc Material Kit 3 typographic wallpaper pattern
    val patternPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Keep exam / consultation pill centered above the card just like Session section
        if (topSessionLabel != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentCol.copy(alpha = if (isDarkTheme) 0.22f else 0.16f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = topSessionLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentCol,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        val bubbleShape = RoundedCornerShape(cardCorner)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .scale(cardScale)
                .clip(bubbleShape)
                .background(bubbleBg)
                .drawBehind {
                    // Material Kit 3 Expressive diagonal repeating tiny lesson-type wallpaper pattern
                    val w = size.width
                    val h = size.height
                    if (w > 10f && h > 10f) {
                        val nc = drawContext.canvas.nativeCanvas
                        patternPaint.color = accentCol.copy(alpha = if (isDarkTheme) 0.12f else 0.11f).toArgb()
                        patternPaint.textSize = 11.sp.toPx()
                        val tileText = "$patternLabel  ·"
                        val stepX = (patternPaint.measureText(tileText) + 18.dp.toPx()).coerceAtLeast(48.dp.toPx())
                        val stepY = 22.dp.toPx()
                        val diag = kotlin.math.hypot(w, h)
                        nc.save()
                        nc.translate(w * 0.5f, h * 0.5f)
                        nc.rotate(-16f)
                        var rowIdx = 0
                        var y = -diag * 0.55f
                        while (y <= diag * 0.55f) {
                            val stagger = if (rowIdx % 2 == 0) 0f else stepX * 0.5f
                            var x = -diag * 0.6f + stagger
                            while (x <= diag * 0.6f) {
                                nc.drawText(tileText, x, y, patternPaint)
                                x += stepX
                            }
                            y += stepY
                            rowIdx++
                        }
                        nc.restore()
                    }
                }
                .border(
                    width = if (lesson.isActive) 1.5.dp else 1.dp,
                    color = accentCol.copy(alpha = if (lesson.isActive) 0.68f else if (isDarkTheme) 0.28f else 0.24f),
                    shape = bubbleShape
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        AppHapticManager.playClick()
                        onClick()
                    },
                    onLongClick = {
                        AppHapticManager.playClick()
                        onLongClick()
                    }
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Main Symmetric Row: Start Time (Left) | Short Subject + Auditory (Center) | End Time (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Start time
                    Text(
                        text = lesson.startTime.ifBlank { "—" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryInk,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(end = 8.dp)
                    )

                    // Center: Abbreviated subject title + Auditory pill
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AutoResizedText(
                            text = shortTitle,
                            fontSize = 18.sp,
                            minFontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryInk,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accentCol.copy(alpha = if (isDarkTheme) 0.20f else 0.16f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = accentCol,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = cleanAuditory,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryInk,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (hasNotes) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(accentCol.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StickyNote2,
                                        contentDescription = "Есть заметка",
                                        tint = accentCol,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Right: End time
                    Text(
                        text = lesson.endTime.ifBlank { "—" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryInk,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                // Optional compact note preview if attached
                if (!notePreview.isNullOrBlank()) {
                    Text(
                        text = notePreview,
                        fontSize = 12.sp,
                        color = secondaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Material Kit 3 Expressive Pill Progress Bar (fills smoothly as the lesson progresses)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (lesson.isActive && remainingMin != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Идёт сейчас",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentCol
                            )
                            Text(
                                text = "ост. $remainingMin мин · ${(animatedProgress * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = secondaryInk
                            )
                        }
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val r = h * 0.5f
                        val gap = 4.dp.toPx()
                        val frac = animatedProgress.coerceIn(0f, 1f)
                        val activeW = (w * frac).coerceIn(0f, w)

                        // Active filled bar
                        if (activeW > 1.5f) {
                            drawRoundRect(
                                color = accentCol,
                                topLeft = Offset.Zero,
                                size = Size(activeW, h),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }

                        // Remaining inactive track with clean M3 gap
                        val inactiveStart = if (activeW > 1.5f) (activeW + gap).coerceAtMost(w) else 0f
                        val inactiveW = (w - inactiveStart).coerceAtLeast(0f)
                        if (inactiveW > 2f) {
                            drawRoundRect(
                                color = accentCol.copy(alpha = if (isDarkTheme) 0.22f else 0.20f),
                                topLeft = Offset(inactiveStart, 0f),
                                size = Size(inactiveW, h),
                                cornerRadius = CornerRadius(r, r)
                            )
                            // Signature M3 stop indicator dot at right end
                            val dotX = w - r
                            if (dotX > inactiveStart + r) {
                                drawCircle(
                                    color = accentCol.copy(alpha = 0.65f),
                                    radius = 1.8.dp.toPx(),
                                    center = Offset(dotX, h * 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
