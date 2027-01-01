package com.example.schedule

import android.content.SharedPreferences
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class BubbleCardLayout(val id: String, val label: String) {
    CENTERED("centered", "По центру"),
    CLASSIC("classic", "Классика"),
    COMPACT("compact", "Компакт");

    companion object {
        fun fromId(id: String?): BubbleCardLayout =
            entries.firstOrNull { it.id == id } ?: CENTERED
    }
}

enum class BubbleBgStyle(val id: String, val label: String) {
    SOLID("solid", "Сплошной"),
    GRADIENT("gradient", "Градиент");

    companion object {
        fun fromId(id: String?): BubbleBgStyle =
            entries.firstOrNull { it.id == id } ?: SOLID
    }
}

enum class BubblePaddingPreset(val id: String, val label: String, val horizontalDp: Int, val verticalDp: Int) {
    COMPACT("compact", "Компакт", 12, 9),
    NORMAL("normal", "Обычно", 16, 14),
    SPACIOUS("spacious", "Воздушно", 18, 18);

    companion object {
        fun fromId(id: String?): BubblePaddingPreset =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class BubbleProgressMode(val id: String, val label: String) {
    ALWAYS("always", "Всегда"),
    ACTIVE_ONLY("active", "Текущая"),
    OFF("off", "Выкл");

    companion object {
        fun fromId(id: String?): BubbleProgressMode =
            entries.firstOrNull { it.id == id } ?: ALWAYS
    }
}

enum class BubbleProgressStyle(val id: String, val label: String) {
    PILL("pill", "Капсула M3"),
    WAVY("wavy", "Волна M3"),
    SOLID("solid", "Сплошная");

    companion object {
        fun fromId(id: String?): BubbleProgressStyle =
            entries.firstOrNull { it.id == id } ?: PILL
    }
}

enum class BubbleLessonType(
    val key: String,
    val badge: String,
    val title: String,
    val sampleType: String,
    val sampleSubject: String,
    val sampleAuditory: String,
    val sampleTeacher: String
) {
    LECTURE("lk", "ЛК", "Лекции", "ЛК", "АиСД", "209-4 к.", "Хмелёв А. В."),
    PRACTICE("pz", "ПЗ", "Практики", "ПЗ", "ТВиМС", "305-3 к.", "Иванова Е. С."),
    LAB("lr", "ЛР", "Лабораторные", "ЛР", "ОАиП", "512-5 к.", "Петров Д. Н."),
    EXAM("exam", "ЭКЗ", "Экзамены", "Экзамен", "Мат. анализ", "401-4 к.", "Сидорова О. И."),
    CONSULT("consult", "КОНС", "Консультации", "Консультация", "Физика", "214-2 к.", "Козлов В. М."),
    CREDIT("credit", "ЗАЧ", "Зачёты", "Зачёт", "СЯП", "108-4 к.", "Василькова И. А.")
}

data class BubbleCardConfig(
    val enabled: Boolean = false,
    val bgAlpha: Float = 0.92f,
    val bgStyle: BubbleBgStyle = BubbleBgStyle.SOLID,
    val gradientIntensity: Float = 0.55f,
    val colorVividness: Float = 1.0f,
    val cornerRadiusDp: Int = 26,
    val borderWidthDp: Float = 1.0f,
    val paddingPreset: BubblePaddingPreset = BubblePaddingPreset.NORMAL,
    val patternDensity: Int = 3,
    val patternAlpha: Float = 0.13f,
    val patternSizeSp: Float = 11f,
    val patternAngleDeg: Float = -16f,
    val layout: BubbleCardLayout = BubbleCardLayout.CENTERED,
    val progressMode: BubbleProgressMode = BubbleProgressMode.ALWAYS,
    val progressStyle: BubbleProgressStyle = BubbleProgressStyle.PILL,
    val progressHeightDp: Float = 6f,
    /** 0 = auto (shown in Classic, hidden in Centered/Compact), 1 = always show, 2 = always hide */
    val showTeacherOverride: Int = 0,
    val showAuditory: Boolean = true,
    val showSubgroup: Boolean = true,
    val showLiveStatus: Boolean = true,
    val typeColors: Map<BubbleLessonType, Int> = emptyMap()
) {
    val effectiveShowTeacher: Boolean
        get() = when (showTeacherOverride) {
            1 -> true
            2 -> false
            else -> layout == BubbleCardLayout.CLASSIC
        }

    val hasCustomVisuals: Boolean
        get() = abs(bgAlpha - 0.92f) > 0.01f ||
            bgStyle != BubbleBgStyle.SOLID ||
            abs(gradientIntensity - 0.55f) > 0.02f ||
            abs(colorVividness - 1.0f) > 0.02f ||
            cornerRadiusDp != 26 ||
            abs(borderWidthDp - 1.0f) > 0.05f ||
            paddingPreset != BubblePaddingPreset.NORMAL ||
            patternDensity != 3 ||
            abs(patternAlpha - 0.13f) > 0.01f ||
            abs(patternSizeSp - 11f) > 0.2f ||
            abs(patternAngleDeg - (-16f)) > 0.5f ||
            layout != BubbleCardLayout.CENTERED ||
            progressMode != BubbleProgressMode.ALWAYS ||
            progressStyle != BubbleProgressStyle.PILL ||
            abs(progressHeightDp - 6f) > 0.2f ||
            showTeacherOverride != 0 ||
            !showAuditory ||
            !showSubgroup ||
            !showLiveStatus ||
            typeColors.isNotEmpty()
}

data class BubblePalette(
    val bubbleBg: Color,
    val bubbleBgStart: Color,
    val bubbleBgEnd: Color,
    val accent: Color,
    val primaryInk: Color,
    val secondaryInk: Color
)

object BubbleCardPrefs {
    const val KEY_ENABLED = "bubble_lesson_cards_enabled"
    const val KEY_BG_ALPHA = "bubble_card_bg_alpha"
    const val KEY_BG_STYLE = "bubble_card_bg_style"
    const val KEY_GRADIENT_INTENSITY = "bubble_card_gradient_intensity"
    const val KEY_COLOR_VIVIDNESS = "bubble_card_color_vividness"
    const val KEY_CORNER_RADIUS = "bubble_card_corner_radius"
    const val KEY_BORDER_WIDTH = "bubble_card_border_width"
    const val KEY_PADDING_PRESET = "bubble_card_padding_preset"
    const val KEY_PATTERN_DENSITY = "bubble_card_pattern_density"
    const val KEY_PATTERN_ALPHA = "bubble_card_pattern_alpha"
    const val KEY_PATTERN_SIZE = "bubble_card_pattern_size"
    const val KEY_PATTERN_ANGLE = "bubble_card_pattern_angle"
    const val KEY_LAYOUT = "bubble_card_layout"
    const val KEY_PROGRESS_MODE = "bubble_card_progress_mode"
    const val KEY_PROGRESS_STYLE = "bubble_card_progress_style"
    const val KEY_PROGRESS_HEIGHT = "bubble_card_progress_height"
    const val KEY_SHOW_TEACHER_OVERRIDE = "bubble_card_show_teacher_override"
    const val KEY_SHOW_AUDITORY = "bubble_card_show_auditory"
    const val KEY_SHOW_SUBGROUP = "bubble_card_show_subgroup"
    const val KEY_SHOW_LIVE_STATUS = "bubble_card_show_live_status"
    const val KEY_COLOR_PREFIX = "bubble_card_color_"

    fun isBubblePrefKey(key: String?): Boolean {
        if (key == null) return false
        return key == KEY_ENABLED || key.startsWith("bubble_card_")
    }

    fun read(sp: SharedPreferences): BubbleCardConfig {
        val colors = buildMap {
            BubbleLessonType.entries.forEach { t ->
                val v = sp.getInt("$KEY_COLOR_PREFIX${t.key}", 0)
                if (v != 0) put(t, v)
            }
        }
        return BubbleCardConfig(
            enabled = sp.getBoolean(KEY_ENABLED, false),
            bgAlpha = sp.getFloat(KEY_BG_ALPHA, 0.92f).coerceIn(0.10f, 1.0f),
            bgStyle = BubbleBgStyle.fromId(sp.getString(KEY_BG_STYLE, BubbleBgStyle.SOLID.id)),
            gradientIntensity = sp.getFloat(KEY_GRADIENT_INTENSITY, 0.55f).coerceIn(0.10f, 1.0f),
            colorVividness = sp.getFloat(KEY_COLOR_VIVIDNESS, 1.0f).coerceIn(0.5f, 1.5f),
            cornerRadiusDp = sp.getInt(KEY_CORNER_RADIUS, 26).coerceIn(8, 36),
            borderWidthDp = sp.getFloat(KEY_BORDER_WIDTH, 1.0f).coerceIn(0f, 3.0f),
            paddingPreset = BubblePaddingPreset.fromId(sp.getString(KEY_PADDING_PRESET, BubblePaddingPreset.NORMAL.id)),
            patternDensity = sp.getInt(KEY_PATTERN_DENSITY, 3).coerceIn(0, 5),
            patternAlpha = sp.getFloat(KEY_PATTERN_ALPHA, 0.13f).coerceIn(0.04f, 0.40f),
            patternSizeSp = sp.getFloat(KEY_PATTERN_SIZE, 11f).coerceIn(8f, 20f),
            patternAngleDeg = sp.getFloat(KEY_PATTERN_ANGLE, -16f).coerceIn(-45f, 45f),
            layout = BubbleCardLayout.fromId(sp.getString(KEY_LAYOUT, BubbleCardLayout.CENTERED.id)),
            progressMode = BubbleProgressMode.fromId(sp.getString(KEY_PROGRESS_MODE, BubbleProgressMode.ALWAYS.id)),
            progressStyle = BubbleProgressStyle.fromId(sp.getString(KEY_PROGRESS_STYLE, BubbleProgressStyle.PILL.id)),
            progressHeightDp = sp.getFloat(KEY_PROGRESS_HEIGHT, 6f).coerceIn(3f, 12f),
            showTeacherOverride = sp.getInt(KEY_SHOW_TEACHER_OVERRIDE, 0).coerceIn(0, 2),
            showAuditory = sp.getBoolean(KEY_SHOW_AUDITORY, true),
            showSubgroup = sp.getBoolean(KEY_SHOW_SUBGROUP, true),
            showLiveStatus = sp.getBoolean(KEY_SHOW_LIVE_STATUS, true),
            typeColors = colors
        )
    }

    fun setEnabled(sp: SharedPreferences, enabled: Boolean) = sp.edit().putBoolean(KEY_ENABLED, enabled).apply()
    fun setBgAlpha(sp: SharedPreferences, alpha: Float) = sp.edit().putFloat(KEY_BG_ALPHA, alpha.coerceIn(0.10f, 1.0f)).apply()
    fun setBgStyle(sp: SharedPreferences, style: BubbleBgStyle) = sp.edit().putString(KEY_BG_STYLE, style.id).apply()
    fun setGradientIntensity(sp: SharedPreferences, intensity: Float) = sp.edit().putFloat(KEY_GRADIENT_INTENSITY, intensity.coerceIn(0.10f, 1.0f)).apply()
    fun setColorVividness(sp: SharedPreferences, v: Float) = sp.edit().putFloat(KEY_COLOR_VIVIDNESS, v.coerceIn(0.5f, 1.5f)).apply()
    fun setCornerRadius(sp: SharedPreferences, dp: Int) = sp.edit().putInt(KEY_CORNER_RADIUS, dp.coerceIn(8, 36)).apply()
    fun setBorderWidth(sp: SharedPreferences, dp: Float) = sp.edit().putFloat(KEY_BORDER_WIDTH, dp.coerceIn(0f, 3.0f)).apply()
    fun setPaddingPreset(sp: SharedPreferences, preset: BubblePaddingPreset) = sp.edit().putString(KEY_PADDING_PRESET, preset.id).apply()
    fun setPatternDensity(sp: SharedPreferences, density: Int) = sp.edit().putInt(KEY_PATTERN_DENSITY, density.coerceIn(0, 5)).apply()
    fun setPatternAlpha(sp: SharedPreferences, alpha: Float) = sp.edit().putFloat(KEY_PATTERN_ALPHA, alpha.coerceIn(0.04f, 0.40f)).apply()
    fun setPatternSize(sp: SharedPreferences, sizeSp: Float) = sp.edit().putFloat(KEY_PATTERN_SIZE, sizeSp.coerceIn(8f, 20f)).apply()
    fun setPatternAngle(sp: SharedPreferences, angleDeg: Float) = sp.edit().putFloat(KEY_PATTERN_ANGLE, angleDeg.coerceIn(-45f, 45f)).apply()
    fun setLayout(sp: SharedPreferences, layout: BubbleCardLayout) = sp.edit().putString(KEY_LAYOUT, layout.id).apply()
    fun setProgressMode(sp: SharedPreferences, mode: BubbleProgressMode) = sp.edit().putString(KEY_PROGRESS_MODE, mode.id).apply()
    fun setProgressStyle(sp: SharedPreferences, style: BubbleProgressStyle) = sp.edit().putString(KEY_PROGRESS_STYLE, style.id).apply()
    fun setProgressHeight(sp: SharedPreferences, dp: Float) = sp.edit().putFloat(KEY_PROGRESS_HEIGHT, dp.coerceIn(3f, 12f)).apply()
    fun setShowTeacherOverride(sp: SharedPreferences, mode: Int) = sp.edit().putInt(KEY_SHOW_TEACHER_OVERRIDE, mode.coerceIn(0, 2)).apply()
    fun setShowAuditory(sp: SharedPreferences, show: Boolean) = sp.edit().putBoolean(KEY_SHOW_AUDITORY, show).apply()
    fun setShowSubgroup(sp: SharedPreferences, show: Boolean) = sp.edit().putBoolean(KEY_SHOW_SUBGROUP, show).apply()
    fun setShowLiveStatus(sp: SharedPreferences, show: Boolean) = sp.edit().putBoolean(KEY_SHOW_LIVE_STATUS, show).apply()

    fun setTypeColor(sp: SharedPreferences, type: BubbleLessonType, colorArgb: Int?) {
        sp.edit().apply {
            if (colorArgb == null || colorArgb == 0) remove("$KEY_COLOR_PREFIX${type.key}")
            else putInt("$KEY_COLOR_PREFIX${type.key}", colorArgb)
        }.apply()
    }

    fun resetColors(sp: SharedPreferences) {
        sp.edit().apply {
            BubbleLessonType.entries.forEach { remove("$KEY_COLOR_PREFIX${it.key}") }
        }.apply()
    }

    fun resetVisuals(sp: SharedPreferences) {
        sp.edit().apply {
            putFloat(KEY_BG_ALPHA, 0.92f)
            putString(KEY_BG_STYLE, BubbleBgStyle.SOLID.id)
            putFloat(KEY_GRADIENT_INTENSITY, 0.55f)
            putFloat(KEY_COLOR_VIVIDNESS, 1.0f)
            putInt(KEY_CORNER_RADIUS, 26)
            putFloat(KEY_BORDER_WIDTH, 1.0f)
            putString(KEY_PADDING_PRESET, BubblePaddingPreset.NORMAL.id)
            putInt(KEY_PATTERN_DENSITY, 3)
            putFloat(KEY_PATTERN_ALPHA, 0.13f)
            putFloat(KEY_PATTERN_SIZE, 11f)
            putFloat(KEY_PATTERN_ANGLE, -16f)
            putString(KEY_LAYOUT, BubbleCardLayout.CENTERED.id)
            putString(KEY_PROGRESS_MODE, BubbleProgressMode.ALWAYS.id)
            putString(KEY_PROGRESS_STYLE, BubbleProgressStyle.PILL.id)
            putFloat(KEY_PROGRESS_HEIGHT, 6f)
            putInt(KEY_SHOW_TEACHER_OVERRIDE, 0)
            putBoolean(KEY_SHOW_AUDITORY, true)
            putBoolean(KEY_SHOW_SUBGROUP, true)
            putBoolean(KEY_SHOW_LIVE_STATUS, true)
            BubbleLessonType.entries.forEach { remove("$KEY_COLOR_PREFIX${it.key}") }
        }.apply()
    }

    fun densityLabel(density: Int): String = when (density.coerceIn(0, 5)) {
        0 -> "Выкл"
        1 -> "Минимум"
        2 -> "Мало"
        3 -> "Средне"
        4 -> "Много"
        else -> "Максимум"
    }

    fun defaultAccentColor(type: BubbleLessonType, isDarkTheme: Boolean): Color = when (type) {
        BubbleLessonType.LECTURE -> if (isDarkTheme) Color(0xFF4ADE80) else Color(0xFF15803D)
        BubbleLessonType.PRACTICE -> if (isDarkTheme) Color(0xFFC084FC) else Color(0xFF7E22CE)
        BubbleLessonType.LAB -> if (isDarkTheme) Color(0xFFFB923C) else Color(0xFFC2410C)
        BubbleLessonType.EXAM -> if (isDarkTheme) Color(0xFFFF6961) else Color(0xFFD70015)
        BubbleLessonType.CONSULT -> if (isDarkTheme) Color(0xFF64D2FF) else Color(0xFF0066CC)
        BubbleLessonType.CREDIT -> if (isDarkTheme) Color(0xFFFFB340) else Color(0xFFB45309)
    }

    fun classifyLessonType(rawLessonType: String): BubbleLessonType? {
        val raw = rawLessonType.trim()
        return when {
            raw.contains("ЛК", ignoreCase = true) || raw.contains("Лекц", ignoreCase = true) -> BubbleLessonType.LECTURE
            raw.contains("ПЗ", ignoreCase = true) || raw.contains("Практ", ignoreCase = true) -> BubbleLessonType.PRACTICE
            raw.contains("ЛР", ignoreCase = true) || raw.contains("Лаб", ignoreCase = true) -> BubbleLessonType.LAB
            raw.contains("Экзамен", ignoreCase = true) || raw.equals("Экз", ignoreCase = true) -> BubbleLessonType.EXAM
            raw.contains("Консульт", ignoreCase = true) || raw.equals("Конс", ignoreCase = true) -> BubbleLessonType.CONSULT
            raw.contains("Зачет", ignoreCase = true) ||
                raw.contains("Зачёт", ignoreCase = true) ||
                raw.contains("Дифф", ignoreCase = true) ||
                raw.equals("Зач", ignoreCase = true) -> BubbleLessonType.CREDIT
            else -> null
        }
    }

    private fun adjustVividness(color: Color, vividness: Float, isDarkBg: Boolean): Color {
        if (abs(vividness - 1.0f) < 0.02f) return color
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] = (hsv[1] * vividness).coerceIn(0f, 1f)
        if (isDarkBg) {
            hsv[2] = (hsv[2] * (0.85f + 0.15f * vividness)).coerceIn(0.10f, 0.56f)
        } else {
            hsv[2] = (hsv[2] * (1.04f - 0.04f * vividness)).coerceIn(0.78f, 0.99f)
        }
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun makeGradientStart(base: Color, isDarkTheme: Boolean, intensity: Float): Color {
        val k = intensity.coerceIn(0f, 1f)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(base.toArgb(), hsv)
        hsv[0] = (hsv[0] - 14f * k + 360f) % 360f
        hsv[1] = if (isDarkTheme) (hsv[1] * (1f + 0.14f * k)).coerceIn(0f, 1f) else (hsv[1] * (1f - 0.18f * k)).coerceIn(0f, 1f)
        hsv[2] = if (isDarkTheme) (hsv[2] * (1f + 0.42f * k)).coerceIn(0.12f, 0.62f) else (hsv[2] + 0.04f * k).coerceIn(0.84f, 0.99f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun makeGradientEnd(base: Color, isDarkTheme: Boolean, intensity: Float): Color {
        val k = intensity.coerceIn(0f, 1f)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(base.toArgb(), hsv)
        hsv[0] = (hsv[0] + 34f * k) % 360f
        hsv[1] = (hsv[1] * (1f + 0.28f * k)).coerceIn(0f, 1f)
        hsv[2] = if (isDarkTheme) (hsv[2] * (1f - 0.52f * k)).coerceIn(0.06f, 0.48f) else (hsv[2] * (1f - 0.14f * k)).coerceIn(0.74f, 0.98f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    fun resolvePalette(
        type: BubbleLessonType?,
        customColorArgb: Int?,
        minAccent: Color,
        isDarkTheme: Boolean,
        bgAlpha: Float,
        vividness: Float = 1.0f,
        gradientIntensity: Float = 0.55f
    ): BubblePalette {
        val clampedAlpha = bgAlpha.coerceIn(0.10f, 1.0f)
        val clampedVivid = vividness.coerceIn(0.5f, 1.5f)
        val clampedGrad = gradientIntensity.coerceIn(0.10f, 1.0f)

        if (customColorArgb != null && customColorArgb != 0) {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(customColorArgb, hsv)
            val h = hsv[0]
            val s = hsv[1]
            val v = hsv[2]
            return if (isDarkTheme) {
                val bgBase = adjustVividness(
                    Color(
                        android.graphics.Color.HSVToColor(
                            floatArrayOf(h, (s * 0.78f).coerceIn(0f, 0.85f), (v * 0.40f).coerceIn(0.16f, 0.42f))
                        )
                    ),
                    clampedVivid,
                    isDarkBg = true
                )
                val accent = Color(
                    android.graphics.Color.HSVToColor(
                        floatArrayOf(h, (s * clampedVivid).coerceIn(0f, 0.96f), v.coerceAtLeast(0.72f))
                    )
                )
                val ink1 = Color(
                    android.graphics.Color.HSVToColor(floatArrayOf(h, (s * 0.12f).coerceAtMost(0.16f), 0.98f))
                )
                val ink2 = Color(
                    android.graphics.Color.HSVToColor(floatArrayOf(h, (s * 0.28f).coerceAtMost(0.32f), 0.86f))
                )
                val bgStart = makeGradientStart(bgBase, true, clampedGrad)
                val bgEnd = makeGradientEnd(bgBase, true, clampedGrad)
                BubblePalette(bgBase.copy(alpha = clampedAlpha), bgStart.copy(alpha = clampedAlpha), bgEnd.copy(alpha = clampedAlpha), accent, ink1, ink2)
            } else {
                val bgBase = adjustVividness(
                    Color(
                        android.graphics.Color.HSVToColor(
                            floatArrayOf(h, (s * 0.24f).coerceIn(0f, 0.34f), 0.96f)
                        )
                    ),
                    clampedVivid,
                    isDarkBg = false
                )
                val accent = Color(
                    android.graphics.Color.HSVToColor(
                        floatArrayOf(h, (s * clampedVivid).coerceIn(if (s > 0.05f) 0.45f else 0f, 0.96f), v.coerceAtMost(0.62f))
                    )
                )
                val ink1 = Color(
                    android.graphics.Color.HSVToColor(floatArrayOf(h, (s * 0.72f).coerceAtMost(0.76f), 0.18f))
                )
                val ink2 = Color(
                    android.graphics.Color.HSVToColor(floatArrayOf(h, (s * 0.55f).coerceAtMost(0.60f), 0.38f))
                )
                val bgStart = makeGradientStart(bgBase, false, clampedGrad)
                val bgEnd = makeGradientEnd(bgBase, false, clampedGrad)
                BubblePalette(bgBase.copy(alpha = clampedAlpha), bgStart.copy(alpha = clampedAlpha), bgEnd.copy(alpha = clampedAlpha), accent, ink1, ink2)
            }
        }

        val (rawBgBase, accent, ink1, ink2) = when (type) {
            BubbleLessonType.LECTURE -> if (isDarkTheme) {
                listOf(Color(0xFF173524), Color(0xFF4ADE80), Color(0xFFEDFFF3), Color(0xFFA7E3BC))
            } else {
                listOf(Color(0xFFD9F7E4), Color(0xFF15803D), Color(0xFF0A2E19), Color(0xFF285E3B))
            }
            BubbleLessonType.PRACTICE -> if (isDarkTheme) {
                listOf(Color(0xFF2D1C46), Color(0xFFC084FC), Color(0xFFF8EEFF), Color(0xFFD6B4F8))
            } else {
                listOf(Color(0xFFF1E3FF), Color(0xFF7E22CE), Color(0xFF270B42), Color(0xFF5B3185))
            }
            BubbleLessonType.LAB -> if (isDarkTheme) {
                listOf(Color(0xFF3E220F), Color(0xFFFB923C), Color(0xFFFFF4EA), Color(0xFFF6C296))
            } else {
                listOf(Color(0xFFFFEAD6), Color(0xFFC2410C), Color(0xFF3A1705), Color(0xFF7C3B1A))
            }
            BubbleLessonType.EXAM -> if (isDarkTheme) {
                listOf(Color(0xFF42181D), Color(0xFFFF6961), Color(0xFFFFF0F1), Color(0xFFF7B5B8))
            } else {
                listOf(Color(0xFFFFE2E5), Color(0xFFD70015), Color(0xFF3E0A10), Color(0xFF83222C))
            }
            BubbleLessonType.CONSULT -> if (isDarkTheme) {
                listOf(Color(0xFF142D47), Color(0xFF64D2FF), Color(0xFFEDF8FF), Color(0xFFA7D9F5))
            } else {
                listOf(Color(0xFFDDF1FF), Color(0xFF0066CC), Color(0xFF08233D), Color(0xFF245482))
            }
            BubbleLessonType.CREDIT -> if (isDarkTheme) {
                listOf(Color(0xFF3D2C0F), Color(0xFFFFB340), Color(0xFFFFF9EA), Color(0xFFF3D094))
            } else {
                listOf(Color(0xFFFEF1C7), Color(0xFFB45309), Color(0xFF381F05), Color(0xFF7A4B14))
            }
            null -> if (isDarkTheme) {
                listOf(Color(0xFF1F2430), minAccent, Color(0xFFF4F6FB), Color(0xFFB5BCD0))
            } else {
                listOf(Color(0xFFEAEFF8), minAccent, Color(0xFF171C26), Color(0xFF4A5366))
            }
        }
        val bgBase = adjustVividness(rawBgBase, clampedVivid, isDarkBg = isDarkTheme)
        val bgStart = makeGradientStart(bgBase, isDarkTheme, clampedGrad)
        val bgEnd = makeGradientEnd(bgBase, isDarkTheme, clampedGrad)
        return BubblePalette(bgBase.copy(alpha = clampedAlpha), bgStart.copy(alpha = clampedAlpha), bgEnd.copy(alpha = clampedAlpha), accent, ink1, ink2)
    }
}

/**
 * Fully customizable Android 16 Material Kit 3 Expressive Bubble Lesson Card (Schedule + Session).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MaterialKitBubbleLessonCard(
    lesson: Lesson,
    minAccent: Color,
    isDarkTheme: Boolean,
    currentTimeMillis: Long,
    hasNotes: Boolean = false,
    notePreview: String? = null,
    config: BubbleCardConfig = BubbleCardConfig(enabled = true),
    isEnded: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val effectiveIsActive = lesson.isActive && !isEnded
    val rawType = lesson.lessonType.trim()
    val classifiedType = BubbleCardPrefs.classifyLessonType(rawType)
    val isExam = classifiedType == BubbleLessonType.EXAM
    val isConsult = classifiedType == BubbleLessonType.CONSULT
    val isCredit = classifiedType == BubbleLessonType.CREDIT

    val patternLabel = classifiedType?.badge ?: if (rawType.isNotBlank()) rawType.take(4).uppercase() else "ПАРА"

    val topSessionLabel = when {
        isExam -> "Экзамен"
        isConsult -> "Консультация"
        isCredit -> if (rawType.contains("Дифф", ignoreCase = true)) "Дифф. зачет" else "Зачет"
        else -> null
    }

    val isMaterialKit3 = LocalMaterialKit3Enabled.current
    val classicTypeBadge = when {
        isMaterialKit3 -> ""
        topSessionLabel != null -> ""
        classifiedType != null -> classifiedType.badge
        else -> rawType.take(3)
    }

    val customColorArgb = classifiedType?.let { config.typeColors[it] }
    val palette = remember(classifiedType, customColorArgb, minAccent, isDarkTheme, config.bgAlpha, config.colorVividness, config.gradientIntensity) {
        BubbleCardPrefs.resolvePalette(
            type = classifiedType,
            customColorArgb = customColorArgb,
            minAccent = minAccent,
            isDarkTheme = isDarkTheme,
            bgAlpha = config.bgAlpha,
            vividness = config.colorVividness,
            gradientIntensity = config.gradientIntensity
        )
    }
    val bubbleBg = palette.bubbleBg
    val bubbleBgStart = palette.bubbleBgStart
    val bubbleBgEnd = palette.bubbleBgEnd
    val accentCol = palette.accent
    val primaryInk = palette.primaryInk
    val secondaryInk = palette.secondaryInk

    val cleanAuditory = remember(lesson.auditory, lesson.title, lesson.lessonType) {
        val raw = lesson.auditory.trim()
        when {
            raw.isNotBlank() -> raw.replace(Regex("^(ауд\\.?\\s*|aud\\.?\\s*)", RegexOption.IGNORE_CASE), "").trim()
            lesson.title.contains("Физ", ignoreCase = true) || lesson.lessonType.contains("Физ", ignoreCase = true) -> "спортзал"
            else -> "—"
        }
    }
    val shortTitle = remember(lesson.title, lesson.subgroup, config.showSubgroup) {
        if (config.showSubgroup && lesson.subgroup != 0) "${lesson.title} (${lesson.subgroup} п.)" else lesson.title
    }
    val teacherDisplayName = remember(lesson.teacherName, lesson.teacherFullName) {
        val src = if (lesson.teacherFullName.isNotBlank()) lesson.teacherFullName else lesson.teacherName
        val parts = src.split(" ").filter { it.isNotBlank() }
        if (parts.size >= 3) {
            val fInit = parts[1].firstOrNull()?.let { "$it." } ?: ""
            val mInit = parts[2].firstOrNull()?.let { "$it." } ?: ""
            "${parts[0]} $fInit $mInit".trim()
        } else if (parts.size == 2) {
            val fInit = parts[1].firstOrNull()?.let { "$it." } ?: ""
            "${parts[0]} $fInit".trim()
        } else {
            src
        }
    }

    val (rawProgress, remainingMin) = remember(currentTimeMillis, effectiveIsActive, lesson.progress, lesson.startTime, lesson.endTime) {
        val baseProg = (lesson.progress ?: 0f).coerceIn(0f, 1f)
        if (effectiveIsActive) {
            fun parseMins(t: String): Int {
                val p = t.trim().split(":")
                val h = p.getOrNull(0)?.trim()?.toIntOrNull() ?: return -1
                val m = p.getOrNull(1)?.trim()?.toIntOrNull() ?: return -1
                return h * 60 + m
            }
            val sMin = parseMins(lesson.startTime)
            val eMin = parseMins(lesson.endTime)
            if (sMin >= 0 && eMin > sMin && currentTimeMillis > 0L) {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
                val nowSec = cal.get(java.util.Calendar.HOUR_OF_DAY) * 3600 +
                    cal.get(java.util.Calendar.MINUTE) * 60 +
                    cal.get(java.util.Calendar.SECOND)
                val startSec = sMin * 60
                val endSec = eMin * 60
                if (nowSec in startSec..endSec) {
                    val frac = ((nowSec - startSec).toFloat() / (endSec - startSec).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val remMin = ((endSec - nowSec).coerceAtLeast(0) + 59) / 60
                    frac to remMin
                } else {
                    baseProg to null
                }
            } else {
                baseProg to null
            }
        } else {
            baseProg to null
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = 260f),
        label = "bubbleLessonProgress"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f),
        label = "bubbleCardScale"
    )
    val baseCornerDp = config.cornerRadiusDp.coerceIn(8, 36).dp
    val pressedCornerDp = (config.cornerRadiusDp - 6).coerceAtLeast(6).dp
    val cardCorner by animateDpAsState(
        targetValue = if (isPressed) pressedCornerDp else baseCornerDp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "bubbleCardCorner"
    )

    val isLargeFont = LocalDensity.current.fontScale >= 1.35f
    val showTeacher = config.effectiveShowTeacher && teacherDisplayName.isNotBlank()
    val shouldShowProgress = if (isEnded) false else when (config.progressMode) {
        BubbleProgressMode.ALWAYS -> true
        BubbleProgressMode.ACTIVE_ONLY -> effectiveIsActive
        BubbleProgressMode.OFF -> false
    }

    val patternPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val wavyPath = remember { Path() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
        val bgModifier = when (config.bgStyle) {
            BubbleBgStyle.SOLID -> Modifier.background(bubbleBg)
            BubbleBgStyle.GRADIENT -> Modifier.background(
                Brush.linearGradient(colors = listOf(bubbleBgStart, bubbleBg, bubbleBgEnd))
            )
        }
        val effectiveBorderWidth = if (config.borderWidthDp <= 0.05f) 0.dp else {
            if (effectiveIsActive) (config.borderWidthDp + 0.5f).dp else config.borderWidthDp.dp
        }
        val borderModifier = if (effectiveBorderWidth > 0.dp) {
            Modifier.border(
                width = effectiveBorderWidth,
                color = accentCol.copy(alpha = if (effectiveIsActive) 0.72f else if (isDarkTheme) 0.30f else 0.25f),
                shape = bubbleShape
            )
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .scale(cardScale)
                .graphicsLayer { alpha = if (isEnded) 0.45f else 1f }
                .clip(bubbleShape)
                .then(bgModifier)
                .drawBehind {
                    val densityLevel = config.patternDensity.coerceIn(0, 5)
                    val w = size.width
                    val h = size.height
                    if (densityLevel > 0 && w > 10f && h > 10f) {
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
                        val nc = drawContext.canvas.nativeCanvas
                        patternPaint.color = accentCol.copy(alpha = scaledAlpha).toArgb()
                        patternPaint.textSize = config.patternSizeSp.sp.toPx()
                        val tileText = "$patternLabel  ·"
                        val stepX = (patternPaint.measureText(tileText) + (extraGapDp * sizeRatio).dp.toPx())
                            .coerceAtLeast((minStepXDp * sizeRatio).dp.toPx())
                        val stepY = (stepYDp * sizeRatio).dp.toPx().coerceAtLeast(10.dp.toPx())
                        val diag = kotlin.math.hypot(w, h)
                        nc.save()
                        nc.translate(w * 0.5f, h * 0.5f)
                        nc.rotate(config.patternAngleDeg)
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
                .then(borderModifier)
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
                .padding(
                    horizontal = config.paddingPreset.horizontalDp.dp,
                    vertical = config.paddingPreset.verticalDp.dp
                )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (config.paddingPreset == BubblePaddingPreset.COMPACT) 6.dp else 9.dp)
            ) {
                when (config.layout) {
                    BubbleCardLayout.CLASSIC -> {
                        if (isLargeFont) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val timeLabel = if (lesson.endTime.isNotBlank()) "${lesson.startTime.ifBlank { "—" }}–${lesson.endTime}" else lesson.startTime.ifBlank { "—" }
                                    Text(
                                        text = timeLabel,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (effectiveIsActive) accentCol else primaryInk,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    if (classicTypeBadge.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(accentCol.copy(alpha = if (isDarkTheme) 0.24f else 0.16f))
                                                .border(1.dp, accentCol.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = classicTypeBadge,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentCol,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    if (config.showAuditory && cleanAuditory.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(accentCol.copy(alpha = if (isDarkTheme) 0.18f else 0.14f))
                                                .border(1.dp, accentCol.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cleanAuditory,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primaryInk,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = shortTitle,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (showTeacher) {
                                    Text(
                                        text = teacherDisplayName,
                                        fontSize = 13.sp,
                                        color = secondaryInk,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.widthIn(min = 52.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = lesson.startTime.ifBlank { "—" },
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (effectiveIsActive) accentCol else primaryInk,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (lesson.endTime.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = lesson.endTime,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = secondaryInk,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                if (classicTypeBadge.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(accentCol.copy(alpha = if (isDarkTheme) 0.24f else 0.16f))
                                            .border(1.dp, accentCol.copy(alpha = 0.42f), RoundedCornerShape(7.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = classicTypeBadge,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentCol,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = shortTitle,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (showTeacher) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = teacherDisplayName,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = secondaryInk,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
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
                                    if (config.showAuditory && cleanAuditory.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(accentCol.copy(alpha = if (isDarkTheme) 0.18f else 0.15f))
                                                .border(1.dp, accentCol.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                                                .padding(horizontal = 9.dp, vertical = 5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cleanAuditory,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primaryInk,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BubbleCardLayout.COMPACT -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val timeStr = if (lesson.endTime.isNotBlank()) "${lesson.startTime}–${lesson.endTime}" else lesson.startTime.ifBlank { "—" }
                            Text(
                                text = timeStr,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryInk,
                                maxLines = 1,
                                softWrap = false
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shortTitle,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (showTeacher) {
                                    Text(
                                        text = teacherDisplayName,
                                        fontSize = 11.5.sp,
                                        color = secondaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (hasNotes) {
                                Icon(
                                    imageVector = Icons.Outlined.StickyNote2,
                                    contentDescription = "Есть заметка",
                                    tint = accentCol,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (config.showAuditory && cleanAuditory.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accentCol.copy(alpha = if (isDarkTheme) 0.20f else 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = cleanAuditory,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryInk,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    BubbleCardLayout.CENTERED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lesson.startTime.ifBlank { "—" },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryInk,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(end = 8.dp)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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

                                if (config.showAuditory || hasNotes) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (config.showAuditory) {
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

                                if (showTeacher) {
                                    Text(
                                        text = teacherDisplayName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = secondaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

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
                    }
                }

                if (!notePreview.isNullOrBlank()) {
                    Text(
                        text = notePreview,
                        fontSize = 12.sp,
                        color = secondaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (config.layout == BubbleCardLayout.CENTERED) TextAlign.Center else TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (shouldShowProgress) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (config.showLiveStatus && effectiveIsActive && remainingMin != null) {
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
                                    text = "ост. $remainingMin мин · ${(animatedProgress.coerceIn(0f, 1f) * 100).toInt()}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryInk
                                )
                            }
                        }

                        val barHeight = config.progressHeightDp.coerceIn(3f, 12f).dp
                        val canvasHeight = if (config.progressStyle == BubbleProgressStyle.WAVY) {
                            (config.progressHeightDp + 4f).coerceIn(7f, 16f).dp
                        } else {
                            barHeight
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(canvasHeight)
                        ) {
                            val w = size.width
                            val ch = size.height
                            val cy = ch * 0.5f
                            val strokePx = barHeight.toPx()
                            val r = strokePx * 0.5f
                            val frac = animatedProgress.coerceIn(0f, 1f)
                            val activeW = (w * frac).coerceIn(0f, w)
                            val inactiveColor = accentCol.copy(alpha = if (isDarkTheme) 0.22f else 0.20f)

                            when (config.progressStyle) {
                                BubbleProgressStyle.SOLID -> {
                                    drawRoundRect(
                                        color = inactiveColor,
                                        topLeft = Offset(0f, cy - r),
                                        size = Size(w, strokePx),
                                        cornerRadius = CornerRadius(r, r)
                                    )
                                    if (activeW > 1.5f) {
                                        drawRoundRect(
                                            color = accentCol,
                                            topLeft = Offset(0f, cy - r),
                                            size = Size(activeW, strokePx),
                                            cornerRadius = CornerRadius(r, r)
                                        )
                                    }
                                }

                                BubbleProgressStyle.WAVY -> {
                                    val gap = 5.dp.toPx()
                                    val amp = (ch * 0.5f - strokePx * 0.45f).coerceAtLeast(1.8.dp.toPx())
                                    val waveLen = 16.dp.toPx()
                                    if (activeW > 2f) {
                                        wavyPath.reset()
                                        var x = r
                                        val endX = (activeW - r).coerceAtLeast(r)
                                        var first = true
                                        val step = 2.dp.toPx()
                                        while (x <= endX) {
                                            val y = cy + sin((x / waveLen) * 2.0 * PI).toFloat() * amp
                                            if (first) {
                                                wavyPath.moveTo(x, y)
                                                first = false
                                            } else {
                                                wavyPath.lineTo(x, y)
                                            }
                                            x += step
                                        }
                                        drawPath(
                                            path = wavyPath,
                                            color = accentCol,
                                            style = Stroke(width = (strokePx * 0.72f).coerceAtLeast(2.5.dp.toPx()), cap = StrokeCap.Round)
                                        )
                                    }
                                    val inactiveStart = if (activeW > 2f) (activeW + gap).coerceAtMost(w) else 0f
                                    val inactiveW = (w - inactiveStart).coerceAtLeast(0f)
                                    if (inactiveW > 2f) {
                                        val trackH = (strokePx * 0.65f).coerceAtLeast(3.dp.toPx())
                                        drawRoundRect(
                                            color = inactiveColor,
                                            topLeft = Offset(inactiveStart, cy - trackH * 0.5f),
                                            size = Size(inactiveW, trackH),
                                            cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                                        )
                                        val dotX = w - trackH * 0.5f
                                        if (dotX > inactiveStart + trackH * 0.5f) {
                                            drawCircle(
                                                color = accentCol.copy(alpha = 0.68f),
                                                radius = (trackH * 0.35f).coerceAtLeast(1.8.dp.toPx()),
                                                center = Offset(dotX, cy)
                                            )
                                        }
                                    }
                                }

                                BubbleProgressStyle.PILL -> {
                                    val gap = 4.dp.toPx()
                                    if (activeW > 1.5f) {
                                        drawRoundRect(
                                            color = accentCol,
                                            topLeft = Offset(0f, cy - r),
                                            size = Size(activeW, strokePx),
                                            cornerRadius = CornerRadius(r, r)
                                        )
                                    }
                                    val inactiveStart = if (activeW > 1.5f) (activeW + gap).coerceAtMost(w) else 0f
                                    val inactiveW = (w - inactiveStart).coerceAtLeast(0f)
                                    if (inactiveW > 2f) {
                                        drawRoundRect(
                                            color = inactiveColor,
                                            topLeft = Offset(inactiveStart, cy - r),
                                            size = Size(inactiveW, strokePx),
                                            cornerRadius = CornerRadius(r, r)
                                        )
                                        val dotX = w - r
                                        if (dotX > inactiveStart + r) {
                                            drawCircle(
                                                color = accentCol.copy(alpha = 0.65f),
                                                radius = (strokePx * 0.30f).coerceAtLeast(1.8.dp.toPx()),
                                                center = Offset(dotX, cy)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (isEnded) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Занятия закончены",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (isDarkTheme) Color.White.copy(alpha = 0.65f) else Color(0xFF1C1C1E).copy(alpha = 0.60f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                textAlign = if (config.layout == BubbleCardLayout.CENTERED) TextAlign.Center else TextAlign.Start
            )
        }
    }
}
