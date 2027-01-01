package com.example.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders a crisp Material Kit 3 Bubble Lesson Card bitmap for the Home Screen Widget,
 * synced 1:1 with the user's in-app BubbleCardConfig (colors, gradient intensity, opacity,
 * vividness, corner radius, border, diagonal type pattern, layout, progress bar, and custom font).
 */
object WidgetBubbleCardRenderer {

    data class WidgetLessonRenderData(
        val startTime: String,
        val endTime: String,
        val typeAbbrev: String,
        val rawSubject: String,
        val subgroup: Int,
        val teacher: String,
        val auditory: String,
        val isActiveNow: Boolean,
        val progress: Float,
        val remainingMin: Int?
    )

    fun render(
        context: Context,
        lesson: WidgetLessonRenderData,
        config: BubbleCardConfig,
        minAccentArgb: Int,
        isDarkTheme: Boolean,
        isMaterialKit3: Boolean,
        widthDp: Float
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val scale = dm.density.coerceIn(1.5f, 2.25f)
        val dp = { v: Float -> v * scale }
        val sp = { v: Float -> v * scale }

        val wPx = dp(widthDp.coerceIn(180f, 420f)).roundToInt().coerceIn(320, 920)
        val w = wPx.toFloat()

        val classifiedType = BubbleCardPrefs.classifyLessonType(lesson.typeAbbrev)
        val customColorArgb = classifiedType?.let { config.typeColors[it] }
        val palette = BubbleCardPrefs.resolvePalette(
            type = classifiedType,
            customColorArgb = customColorArgb,
            minAccent = Color(minAccentArgb),
            isDarkTheme = isDarkTheme,
            bgAlpha = config.bgAlpha,
            vividness = config.colorVividness,
            gradientIntensity = config.gradientIntensity
        )

        val bgArgb = palette.bubbleBg.toArgb()
        val bgStartArgb = palette.bubbleBgStart.toArgb()
        val bgEndArgb = palette.bubbleBgEnd.toArgb()
        val accentArgb = palette.accent.toArgb()
        val ink1Argb = palette.primaryInk.toArgb()
        val ink2Argb = palette.secondaryInk.toArgb()

        val patternLabel = classifiedType?.badge
            ?: lesson.typeAbbrev.trim().take(4).uppercase().ifBlank { "ПАРА" }
        val classicBadge = when {
            isMaterialKit3 -> ""
            classifiedType == BubbleLessonType.EXAM ||
                classifiedType == BubbleLessonType.CONSULT ||
                classifiedType == BubbleLessonType.CREDIT -> ""
            classifiedType != null -> classifiedType.badge
            else -> lesson.typeAbbrev.trim().take(3)
        }

        val displayTitle = if (config.showSubgroup && lesson.subgroup != 0) {
            "${lesson.rawSubject} (${lesson.subgroup} п.)"
        } else {
            lesson.rawSubject
        }
        val cleanTeacher = lesson.teacher.takeIf { it.isNotBlank() && it != "Не указан" }.orEmpty()
        val showTeacher = config.effectiveShowTeacher && cleanTeacher.isNotBlank()
        val cleanAud = lesson.auditory.trim().ifBlank { "—" }

        val shouldShowProgress = when (config.progressMode) {
            BubbleProgressMode.ALWAYS -> true
            BubbleProgressMode.ACTIVE_ONLY -> lesson.isActiveNow
            BubbleProgressMode.OFF -> false
        }
        val showLiveRow = shouldShowProgress && config.showLiveStatus && lesson.isActiveNow && lesson.remainingMin != null

        val padH = dp((config.paddingPreset.horizontalDp * 0.85f).coerceIn(10f, 16f))
        val padV = dp((config.paddingPreset.verticalDp * 0.72f).coerceIn(7f, 14f))
        val barH = dp(config.progressHeightDp.coerceIn(3f, 10f))
        val progressCanvasH = if (config.progressStyle == BubbleProgressStyle.WAVY) {
            dp((config.progressHeightDp + 3.5f).coerceIn(6.5f, 14f))
        } else {
            barH
        }

        val bodyHeight = when (config.layout) {
            BubbleCardLayout.COMPACT -> if (showTeacher) dp(34f) else dp(24f)
            BubbleCardLayout.CLASSIC -> if (showTeacher) dp(38f) else dp(32f)
            BubbleCardLayout.CENTERED -> {
                var h = dp(20f) // subject
                if (config.showAuditory) h += dp(20f)
                if (showTeacher) h += dp(14f)
                h.coerceAtLeast(dp(34f))
            }
        }
        val liveRowH = if (showLiveRow) dp(14f) else 0f
        val progressSectionH = if (shouldShowProgress) dp(6f) + liveRowH + progressCanvasH else 0f
        val hPx = (padV * 2f + bodyHeight + progressSectionH).roundToInt().coerceIn(dp(44f).roundToInt(), dp(128f).roundToInt())
        val h = hPx.toFloat()

        val bitmap = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        bitmap.density = (scale * 160f).roundToInt()
        val canvas = Canvas(bitmap)

        val cornerR = dp(config.cornerRadiusDp.coerceIn(8, 36).toFloat()).coerceAtMost(h * 0.48f)
        val borderW = if (config.borderWidthDp <= 0.05f) 0f else {
            dp(if (lesson.isActiveNow) config.borderWidthDp + 0.5f else config.borderWidthDp)
        }
        val inset = (borderW * 0.5f).coerceAtLeast(0.5f)
        val cardRect = RectF(inset, inset, w - inset, h - inset)
        val clipPath = Path().apply { addRoundRect(cardRect, cornerR, cornerR, Path.Direction.CW) }

        val boldTf = CustomFontManager.resolveAndroidTypeface(context, bold = true)
        val regularTf = CustomFontManager.resolveAndroidTypeface(context, bold = false)

        // 1. Background Fill (Solid or 3-stop Diagonal Gradient)
        canvas.save()
        canvas.clipPath(clipPath)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (config.bgStyle == BubbleBgStyle.GRADIENT) {
            bgPaint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(bgStartArgb, bgArgb, bgEndArgb),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        } else {
            bgPaint.color = bgArgb
        }
        canvas.drawRoundRect(cardRect, cornerR, cornerR, bgPaint)

        // 2. Diagonal Repeating Type Label Wallpaper Pattern
        val densityLevel = config.patternDensity.coerceIn(0, 5)
        if (densityLevel > 0) {
            val sizeRatio = (config.patternSizeSp / 11f).coerceIn(0.72f, 1.85f)
            val (extraGapDp, stepYDp, minStepXDp) = when (densityLevel) {
                1 -> Triple(64f, 52f, 96f)
                2 -> Triple(38f, 34f, 68f)
                3 -> Triple(18f, 22f, 48f)
                4 -> Triple(10f, 16f, 38f)
                else -> Triple(4f, 12.5f, 30f)
            }
            val scaledAlpha = (config.patternAlpha * (0.55f + 0.45f * config.bgAlpha.coerceIn(0.10f, 1f)))
                .coerceIn(0.03f, 0.45f)
            val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = sp((config.patternSizeSp * 0.9f).coerceIn(7.5f, 18f))
                color = withAlpha(accentArgb, scaledAlpha)
            }
            val tileText = "$patternLabel  ·"
            val stepX = (patternPaint.measureText(tileText) + dp(extraGapDp * sizeRatio))
                .coerceAtLeast(dp(minStepXDp * sizeRatio))
            val stepY = dp(stepYDp * sizeRatio).coerceAtLeast(dp(10f))
            val diag = hypot(w, h)
            canvas.save()
            canvas.translate(w * 0.5f, h * 0.5f)
            canvas.rotate(config.patternAngleDeg)
            var rowIdx = 0
            var y = -diag * 0.55f
            while (y <= diag * 0.55f) {
                val stagger = if (rowIdx % 2 == 0) 0f else stepX * 0.5f
                var x = -diag * 0.6f + stagger
                while (x <= diag * 0.6f) {
                    canvas.drawText(tileText, x, y, patternPaint)
                    x += stepX
                }
                y += stepY
                rowIdx++
            }
            canvas.restore()
        }
        canvas.restore()

        // 3. Crisp Rounded Border
        if (borderW > 0f) {
            val borderAlpha = if (lesson.isActiveNow) 0.72f else if (isDarkTheme) 0.30f else 0.25f
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = borderW
                color = withAlpha(accentArgb, borderAlpha)
            }
            canvas.drawRoundRect(cardRect, cornerR, cornerR, borderPaint)
        }

        // 4. Card Content Layout (Centered / Classic / Compact)
        val contentLeft = padH
        val contentRight = w - padH
        val contentTop = padV
        val bodyCenterY = contentTop + bodyHeight * 0.5f

        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = boldTf
        }
        val regPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = regularTf
        }
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(0.9f)
        }

        when (config.layout) {
            BubbleCardLayout.CENTERED -> {
                boldPaint.textSize = sp(13.5f)
                boldPaint.color = ink1Argb
                val startStr = lesson.startTime.ifBlank { "—" }
                val endStr = lesson.endTime.ifBlank { "—" }
                val startW = boldPaint.measureText(startStr)
                val endW = boldPaint.measureText(endStr)
                val timeBaseY = bodyCenterY - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                canvas.drawText(startStr, contentLeft, timeBaseY, boldPaint)
                boldPaint.color = ink2Argb
                canvas.drawText(endStr, contentRight - endW, timeBaseY, boldPaint)

                val centerLeft = contentLeft + startW + dp(8f)
                val centerRight = contentRight - endW - dp(8f)
                val centerW = (centerRight - centerLeft).coerceAtLeast(dp(40f))
                val centerX = (centerLeft + centerRight) * 0.5f

                // Auto-fit subject font size cleanly
                var subjSp = 15.5f
                boldPaint.color = ink1Argb
                boldPaint.textSize = sp(subjSp)
                while (subjSp > 11.5f && boldPaint.measureText(displayTitle) > centerW) {
                    subjSp -= 0.75f
                    boldPaint.textSize = sp(subjSp)
                }
                val drawnTitle = TextUtils.ellipsize(displayTitle, boldPaint, centerW, TextUtils.TruncateAt.END).toString()
                val titleW = boldPaint.measureText(drawnTitle)

                val audRowH = if (config.showAuditory) dp(18f) else 0f
                val teacherRowH = if (showTeacher) dp(13f) else 0f
                val titleRowH = dp(18f)
                val totalStackH = titleRowH + (if (audRowH > 0f) dp(3f) + audRowH else 0f) + (if (teacherRowH > 0f) dp(2f) + teacherRowH else 0f)
                var curY = bodyCenterY - totalStackH * 0.5f

                val titleBaseY = curY + titleRowH * 0.5f - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                canvas.drawText(drawnTitle, centerX - titleW * 0.5f, titleBaseY, boldPaint)
                curY += titleRowH

                if (config.showAuditory) {
                    curY += dp(3f)
                    boldPaint.textSize = sp(11f)
                    val maxAudTextW = (centerW - dp(16f)).coerceAtLeast(dp(24f))
                    val drawnAud = TextUtils.ellipsize(cleanAud, boldPaint, maxAudTextW, TextUtils.TruncateAt.END).toString()
                    val audTextW = boldPaint.measureText(drawnAud)
                    val pillW = audTextW + dp(14f)
                    val pillRect = RectF(centerX - pillW * 0.5f, curY, centerX + pillW * 0.5f, curY + audRowH)
                    pillBgPaint.color = withAlpha(accentArgb, if (isDarkTheme) 0.22f else 0.16f)
                    canvas.drawRoundRect(pillRect, audRowH * 0.5f, audRowH * 0.5f, pillBgPaint)
                    boldPaint.color = ink1Argb
                    val audBaseY = pillRect.centerY() - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnAud, centerX - audTextW * 0.5f, audBaseY, boldPaint)
                    curY += audRowH
                }

                if (showTeacher) {
                    curY += dp(2f)
                    regPaint.textSize = sp(10.5f)
                    regPaint.color = ink2Argb
                    val drawnT = TextUtils.ellipsize(cleanTeacher, regPaint, centerW, TextUtils.TruncateAt.END).toString()
                    val tW = regPaint.measureText(drawnT)
                    val tBaseY = curY + teacherRowH * 0.5f - (regPaint.descent() + regPaint.ascent()) * 0.5f
                    canvas.drawText(drawnT, centerX - tW * 0.5f, tBaseY, regPaint)
                }
            }

            BubbleCardLayout.CLASSIC -> {
                var cursorX = contentLeft
                // 1. Time column (start over end)
                val timeColW = dp(44f)
                boldPaint.textSize = sp(13.5f)
                boldPaint.color = if (lesson.isActiveNow) accentArgb else ink1Argb
                val st = lesson.startTime.ifBlank { "—" }
                val stW = boldPaint.measureText(st)
                if (lesson.endTime.isNotBlank()) {
                    val topY = bodyCenterY - dp(7.5f) - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(st, cursorX + (timeColW - stW) * 0.5f, topY, boldPaint)
                    regPaint.textSize = sp(11f)
                    regPaint.color = ink2Argb
                    val etW = regPaint.measureText(lesson.endTime)
                    val botY = bodyCenterY + dp(8f) - (regPaint.descent() + regPaint.ascent()) * 0.5f
                    canvas.drawText(lesson.endTime, cursorX + (timeColW - etW) * 0.5f, botY, regPaint)
                } else {
                    val midY = bodyCenterY - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(st, cursorX + (timeColW - stW) * 0.5f, midY, boldPaint)
                }
                cursorX += timeColW + dp(8f)

                // 2. Optional Type Badge Pill (hidden when Material Kit 3 is enabled)
                if (classicBadge.isNotBlank()) {
                    boldPaint.textSize = sp(10f)
                    val bTextW = boldPaint.measureText(classicBadge)
                    val bW = bTextW + dp(12f)
                    val bH = dp(19f)
                    val bRect = RectF(cursorX, bodyCenterY - bH * 0.5f, cursorX + bW, bodyCenterY + bH * 0.5f)
                    pillBgPaint.color = withAlpha(accentArgb, if (isDarkTheme) 0.24f else 0.16f)
                    pillBorderPaint.color = withAlpha(accentArgb, 0.42f)
                    canvas.drawRoundRect(bRect, dp(6f), dp(6f), pillBgPaint)
                    canvas.drawRoundRect(bRect, dp(6f), dp(6f), pillBorderPaint)
                    boldPaint.color = accentArgb
                    val bBaseY = bRect.centerY() - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(classicBadge, bRect.centerX() - bTextW * 0.5f, bBaseY, boldPaint)
                    cursorX += bW + dp(8f)
                }

                // 3. Auditory chip on right
                var rightLimit = contentRight
                if (config.showAuditory && cleanAud.isNotBlank()) {
                    boldPaint.textSize = sp(11.5f)
                    val maxAudW = dp(76f)
                    val drawnAud = TextUtils.ellipsize(cleanAud, boldPaint, maxAudW, TextUtils.TruncateAt.END).toString()
                    val audTextW = boldPaint.measureText(drawnAud)
                    val chipW = audTextW + dp(14f)
                    val chipH = dp(22f)
                    val chipRect = RectF(contentRight - chipW, bodyCenterY - chipH * 0.5f, contentRight, bodyCenterY + chipH * 0.5f)
                    pillBgPaint.color = withAlpha(accentArgb, if (isDarkTheme) 0.18f else 0.15f)
                    pillBorderPaint.color = withAlpha(accentArgb, 0.28f)
                    canvas.drawRoundRect(chipRect, dp(8f), dp(8f), pillBgPaint)
                    canvas.drawRoundRect(chipRect, dp(8f), dp(8f), pillBorderPaint)
                    boldPaint.color = ink1Argb
                    val aBaseY = chipRect.centerY() - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnAud, chipRect.centerX() - audTextW * 0.5f, aBaseY, boldPaint)
                    rightLimit = chipRect.left - dp(8f)
                }

                // 4. Subject + Teacher in middle
                val midW = (rightLimit - cursorX).coerceAtLeast(dp(36f))
                boldPaint.textSize = sp(14.5f)
                boldPaint.color = ink1Argb
                val drawnSubj = TextUtils.ellipsize(displayTitle, boldPaint, midW, TextUtils.TruncateAt.END).toString()
                if (showTeacher) {
                    val sY = bodyCenterY - dp(7f) - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnSubj, cursorX, sY, boldPaint)
                    regPaint.textSize = sp(11.5f)
                    regPaint.color = ink2Argb
                    val drawnT = TextUtils.ellipsize(cleanTeacher, regPaint, midW, TextUtils.TruncateAt.END).toString()
                    val tY = bodyCenterY + dp(8f) - (regPaint.descent() + regPaint.ascent()) * 0.5f
                    canvas.drawText(drawnT, cursorX, tY, regPaint)
                } else {
                    val sY = bodyCenterY - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnSubj, cursorX, sY, boldPaint)
                }
            }

            BubbleCardLayout.COMPACT -> {
                val timeStr = if (lesson.endTime.isNotBlank()) "${lesson.startTime}–${lesson.endTime}" else lesson.startTime.ifBlank { "—" }
                boldPaint.textSize = sp(11.5f)
                boldPaint.color = ink2Argb
                val timeW = boldPaint.measureText(timeStr)
                val timeY = bodyCenterY - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                canvas.drawText(timeStr, contentLeft, timeY, boldPaint)

                var rightLimit = contentRight
                if (config.showAuditory && cleanAud.isNotBlank()) {
                    boldPaint.textSize = sp(11f)
                    val drawnAud = TextUtils.ellipsize(cleanAud, boldPaint, dp(68f), TextUtils.TruncateAt.END).toString()
                    val audW = boldPaint.measureText(drawnAud)
                    val pillW = audW + dp(12f)
                    val pillH = dp(18f)
                    val pRect = RectF(contentRight - pillW, bodyCenterY - pillH * 0.5f, contentRight, bodyCenterY + pillH * 0.5f)
                    pillBgPaint.color = withAlpha(accentArgb, if (isDarkTheme) 0.20f else 0.16f)
                    canvas.drawRoundRect(pRect, pillH * 0.5f, pillH * 0.5f, pillBgPaint)
                    boldPaint.color = ink1Argb
                    val aY = pRect.centerY() - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnAud, pRect.centerX() - audW * 0.5f, aY, boldPaint)
                    rightLimit = pRect.left - dp(6f)
                }

                val midLeft = contentLeft + timeW + dp(7f)
                val midW = (rightLimit - midLeft).coerceAtLeast(dp(32f))
                boldPaint.textSize = sp(13.5f)
                boldPaint.color = ink1Argb
                val drawnSubj = TextUtils.ellipsize(displayTitle, boldPaint, midW, TextUtils.TruncateAt.END).toString()
                if (showTeacher) {
                    val sY = bodyCenterY - dp(6f) - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnSubj, midLeft, sY, boldPaint)
                    regPaint.textSize = sp(10.5f)
                    regPaint.color = ink2Argb
                    val drawnT = TextUtils.ellipsize(cleanTeacher, regPaint, midW, TextUtils.TruncateAt.END).toString()
                    val tY = bodyCenterY + dp(7.5f) - (regPaint.descent() + regPaint.ascent()) * 0.5f
                    canvas.drawText(drawnT, midLeft, tY, regPaint)
                } else {
                    val sY = bodyCenterY - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                    canvas.drawText(drawnSubj, midLeft, sY, boldPaint)
                }
            }
        }

        // 5. Optional Live Status + M3 Progress Bar (Pill / Wavy / Solid)
        if (shouldShowProgress) {
            var pTop = contentTop + bodyHeight + dp(6f)
            if (showLiveRow && lesson.remainingMin != null) {
                boldPaint.textSize = sp(9.8f)
                boldPaint.color = accentArgb
                val liveBaseY = pTop + liveRowH * 0.5f - (boldPaint.descent() + boldPaint.ascent()) * 0.5f
                canvas.drawText("Идёт сейчас", contentLeft, liveBaseY, boldPaint)
                val remText = "ост. ${lesson.remainingMin} мин · ${(lesson.progress.coerceIn(0f, 1f) * 100).toInt()}%"
                boldPaint.color = ink2Argb
                val remW = boldPaint.measureText(remText)
                canvas.drawText(remText, contentRight - remW, liveBaseY, boldPaint)
                pTop += liveRowH
            }

            val barW = (contentRight - contentLeft).coerceAtLeast(10f)
            val cy = pTop + progressCanvasH * 0.5f
            val r = barH * 0.5f
            val frac = lesson.progress.coerceIn(0f, 1f)
            val activeW = (barW * frac).coerceIn(0f, barW)
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
            val inactivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accentArgb, if (isDarkTheme) 0.22f else 0.20f)
            }

            when (config.progressStyle) {
                BubbleProgressStyle.SOLID -> {
                    canvas.drawRoundRect(RectF(contentLeft, cy - r, contentRight, cy + r), r, r, inactivePaint)
                    if (activeW > 1.5f) {
                        canvas.drawRoundRect(RectF(contentLeft, cy - r, contentLeft + activeW, cy + r), r, r, activePaint)
                    }
                }

                BubbleProgressStyle.WAVY -> {
                    val gap = dp(4f)
                    val amp = (progressCanvasH * 0.5f - barH * 0.45f).coerceAtLeast(dp(1.6f))
                    val waveLen = dp(14f)
                    if (activeW > 2f) {
                        val wavyPath = Path()
                        var x = contentLeft + r
                        val endX = (contentLeft + activeW - r).coerceAtLeast(x)
                        var first = true
                        val step = dp(1.8f)
                        while (x <= endX) {
                            val y = cy + sin(((x - contentLeft) / waveLen) * 2.0 * PI).toFloat() * amp
                            if (first) {
                                wavyPath.moveTo(x, y)
                                first = false
                            } else {
                                wavyPath.lineTo(x, y)
                            }
                            x += step
                        }
                        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = accentArgb
                            style = Paint.Style.STROKE
                            strokeWidth = (barH * 0.72f).coerceAtLeast(dp(2.2f))
                            strokeCap = Paint.Cap.ROUND
                        }
                        canvas.drawPath(wavyPath, wavePaint)
                    }
                    val inactiveStart = if (activeW > 2f) (contentLeft + activeW + gap).coerceAtMost(contentRight) else contentLeft
                    val inactiveW = (contentRight - inactiveStart).coerceAtLeast(0f)
                    if (inactiveW > 2f) {
                        val trackH = (barH * 0.65f).coerceAtLeast(dp(2.6f))
                        canvas.drawRoundRect(
                            RectF(inactiveStart, cy - trackH * 0.5f, contentRight, cy + trackH * 0.5f),
                            trackH * 0.5f, trackH * 0.5f, inactivePaint
                        )
                        val dotX = contentRight - trackH * 0.5f
                        if (dotX > inactiveStart + trackH * 0.5f) {
                            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accentArgb, 0.68f) }
                            canvas.drawCircle(dotX, cy, (trackH * 0.35f).coerceAtLeast(dp(1.6f)), dotPaint)
                        }
                    }
                }

                BubbleProgressStyle.PILL -> {
                    val gap = dp(3.5f)
                    if (activeW > 1.5f) {
                        canvas.drawRoundRect(RectF(contentLeft, cy - r, contentLeft + activeW, cy + r), r, r, activePaint)
                    }
                    val inactiveStart = if (activeW > 1.5f) (contentLeft + activeW + gap).coerceAtMost(contentRight) else contentLeft
                    val inactiveW = (contentRight - inactiveStart).coerceAtLeast(0f)
                    if (inactiveW > 2f) {
                        canvas.drawRoundRect(RectF(inactiveStart, cy - r, contentRight, cy + r), r, r, inactivePaint)
                        val dotX = contentRight - r
                        if (dotX > inactiveStart + r) {
                            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accentArgb, 0.65f) }
                            canvas.drawCircle(dotX, cy, (barH * 0.30f).coerceAtLeast(dp(1.6f)), dotPaint)
                        }
                    }
                }
            }
        }

        return bitmap
    }

    private fun withAlpha(argb: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (argb and 0x00FFFFFF)
    }
}
