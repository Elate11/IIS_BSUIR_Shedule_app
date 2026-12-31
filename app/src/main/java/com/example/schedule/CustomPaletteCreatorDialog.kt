package com.example.schedule

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Collects colors already used or saved in the app (current theme primary/bg,
 * button/input overrides, particle color, saved custom palettes, and custom bubble lesson colors)
 * deduplicated by RGB so any color picker offers 1-tap reuse of existing colors.
 */
fun collectExistingAppColors(
    context: Context,
    extraColors: List<Color> = emptyList()
): List<Color> {
    val sp = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    val seen = LinkedHashSet<Int>()
    val result = ArrayList<Color>()

    fun addIfValid(c: Color?) {
        if (c == null || c == Color.Unspecified || c.alpha < 0.05f) return
        val rgb = c.toArgb() and 0xFFFFFF
        if (seen.add(rgb)) {
            result.add(Color(rgb or (0xFF shl 24)))
        }
    }

    fun addPrefInt(key: String) {
        val v = sp.getInt(key, -1)
        if (v != -1 && v != 0) addIfValid(Color(v))
    }

    extraColors.forEach { addIfValid(it) }
    addPrefInt("customPrimaryColor")
    addPrefInt("customBackgroundColor")
    addPrefInt("custom_button_bg_color")
    addPrefInt("custom_button_text_color")
    addPrefInt("custom_input_bg_color")
    addPrefInt("custom_input_text_color")
    addPrefInt("customParticleColor")

    // Colors from all saved custom palettes
    val savedPalettes = sp.getString("saved_palettes", "") ?: ""
    savedPalettes.split(";").filter { it.isNotBlank() }.forEach { pairStr ->
        val parts = pairStr.split(",")
        parts.forEach { raw ->
            runCatching { addIfValid(Color(raw.toULong())) }
        }
    }

    // Custom lesson-type bubble colors
    BubbleCardPrefs.read(sp).typeColors.values.forEach { argb ->
        if (argb != 0) addIfValid(Color(argb))
    }

    // Built-in palette & lesson-type colors already present in the app
    val builtInExisting = listOf(
        Color(0xFF4ADE80), Color(0xFFC084FC), Color(0xFFFB923C),
        Color(0xFFFF6961), Color(0xFF64D2FF), Color(0xFFFFB340),
        Color(0xFFE53935), Color(0xFFFFEBEE), Color(0xFF43A047), Color(0xFFE8F5E9),
        Color(0xFF1E88E5), Color(0xFFE3F2FD), Color(0xFFFFB300), Color(0xFF333333),
        Color(0xFF00E5FF), Color(0xFF111111), Color(0xFFE0E0E0), Color(0xFF000000),
        Color(0xFF00FF41), Color(0xFF0D0D0D), Color(0xFF00FFFF), Color(0xFF001020),
        Color(0xFFFF6600), Color(0xFF120800), Color(0xFFBD93F9), Color(0xFF1E1535),
        Color(0xFF50FA7B), Color(0xFF0A1628)
    )
    builtInExisting.forEach { addIfValid(it) }

    return result
}

/**
 * Interactive Custom Palette Creator opened by tapping "+" in "Сочетания цветов":
 * lets the user pick both Accent/Text and Background colors using the 2D HSV square,
 * rainbow Hue bar, and HEX input with a live preview, then tap "Сохранить".
 */
@Composable
fun CustomPaletteCreatorDialog(
    initialAccent: Color,
    initialBackground: Color,
    onDismiss: () -> Unit,
    onSave: (accent: Color, background: Color) -> Unit
) {
    val context = LocalContext.current
    val currentBtnColors = LocalAppButtonColors.current
    val currentInputColors = LocalAppInputColors.current
    val existingAppColors = remember(initialAccent, initialBackground, currentBtnColors, currentInputColors) {
        collectExistingAppColors(
            context = context,
            extraColors = listOf(
                initialAccent,
                initialBackground,
                currentBtnColors.containerColor,
                currentBtnColors.contentColor,
                currentInputColors.containerColor,
                currentInputColors.textColor
            )
        )
    }
    // 0 = Акцент / текст, 1 = Фон
    var activeTarget by remember { mutableIntStateOf(0) }

    val accentInitHsv = remember(initialAccent) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialAccent.toArgb(), it) }
    }
    val bgInitHsv = remember(initialBackground) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialBackground.toArgb(), it) }
    }

    var accentH by remember { mutableFloatStateOf(accentInitHsv[0]) }
    var accentS by remember { mutableFloatStateOf(accentInitHsv[1]) }
    var accentV by remember { mutableFloatStateOf(accentInitHsv[2]) }

    var bgH by remember { mutableFloatStateOf(bgInitHsv[0]) }
    var bgS by remember { mutableFloatStateOf(bgInitHsv[1]) }
    var bgV by remember { mutableFloatStateOf(bgInitHsv[2]) }

    val accentColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(accentH, accentS, accentV)))
    val bgColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(bgH, bgS, bgV)))

    val curH = if (activeTarget == 0) accentH else bgH
    val curS = if (activeTarget == 0) accentS else bgS
    val curV = if (activeTarget == 0) accentV else bgV
    val curColor = if (activeTarget == 0) accentColor else bgColor

    fun setCurHsv(h: Float, s: Float, v: Float) {
        val ch = h.coerceIn(0f, 360f)
        val cs = s.coerceIn(0f, 1f)
        val cv = v.coerceIn(0f, 1f)
        if (activeTarget == 0) {
            accentH = ch; accentS = cs; accentV = cv
        } else {
            bgH = ch; bgS = cs; bgV = cv
        }
    }

    var hexInput by remember { mutableStateOf(String.format("%06X", curColor.toArgb() and 0xFFFFFF)) }
    var isEditingHex by remember { mutableStateOf(false) }

    LaunchedEffect(activeTarget, curH, curS, curV) {
        if (!isEditingHex) {
            hexInput = String.format("%06X", curColor.toArgb() and 0xFFFFFF)
        }
    }

    val previewTextOnBg = if (bgColor.luminance() > 0.55f) Color(0xFF151820) else Color(0xFFF4F6FA)
    val previewPillText = if (accentColor.luminance() > 0.56f) Color(0xFF151820) else Color.White

    val quickSwatches = remember(activeTarget) {
        if (activeTarget == 0) {
            listOf(
                Color(0xFF2997FF), Color(0xFF00E5FF), Color(0xFF30D158), Color(0xFFFFB300),
                Color(0xFFFF453A), Color(0xFFBD93F9), Color(0xFFFF6600), Color(0xFFFFFFFF)
            )
        } else {
            listOf(
                Color(0xFF0E0F14), Color(0xFF141720), Color(0xFF0A1628), Color(0xFF1E1535),
                Color(0xFF121814), Color(0xFF1A1212), Color(0xFFF5F6FA), Color(0xFFFFFFFF)
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF1A1D25))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Новое сочетание цветов",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            // Live Palette Preview Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(bgColor)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Расписание",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = previewTextOnBg
                    )
                    Text(
                        text = "Акцент #${String.format("%06X", accentColor.toArgb() and 0xFFFFFF)}",
                        fontSize = 12.sp,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Кнопка",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = previewPillText
                    )
                }
            }

            // Target selector: Accent/Text vs Background
            MaterialKitSegmentedButtonGroup(
                items = listOf("Акцент / текст", "Фон"),
                selectedIndex = activeTarget,
                onSelectIndex = {
                    isEditingHex = false
                    activeTarget = it
                },
                isDarkTheme = true,
                accentColor = accentColor,
                containerColor = Color(0xFF252934),
                borderColor = Color.White.copy(alpha = 0.14f),
                showCheckmark = false
            )

            // 2D Saturation / Value Color Square
            var svBoxSize by remember { mutableStateOf(IntSize.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                    .onSizeChanged { svBoxSize = it }
                    .pointerInput(activeTarget, curH) {
                        detectTapGestures { offset ->
                            val w = svBoxSize.width.toFloat().coerceAtLeast(1f)
                            val h = svBoxSize.height.toFloat().coerceAtLeast(1f)
                            isEditingHex = false
                            setCurHsv(curH, offset.x / w, 1f - (offset.y / h))
                        }
                    }
                    .pointerInput(activeTarget, curH) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = svBoxSize.width.toFloat().coerceAtLeast(1f)
                            val h = svBoxSize.height.toFloat().coerceAtLeast(1f)
                            isEditingHex = false
                            setCurHsv(curH, change.position.x / w, 1f - (change.position.y / h))
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(curH, 1f, 1f)))
                    drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHue)))
                    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))

                    val cx = (curS * size.width).coerceIn(0f, size.width)
                    val cy = ((1f - curV) * size.height).coerceIn(0f, size.height)
                    drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = 11.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
                    drawCircle(color = Color.White, radius = 9.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                }
            }

            // Rainbow Hue Strip
            var hueBarSize by remember { mutableStateOf(IntSize.Zero) }
            val hueSpectrum = remember {
                listOf(
                    Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
                    Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                    .onSizeChanged { hueBarSize = it }
                    .pointerInput(activeTarget, curS, curV) {
                        detectTapGestures { offset ->
                            val w = hueBarSize.width.toFloat().coerceAtLeast(1f)
                            isEditingHex = false
                            setCurHsv((offset.x / w) * 360f, curS, curV)
                        }
                    }
                    .pointerInput(activeTarget, curS, curV) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = hueBarSize.width.toFloat().coerceAtLeast(1f)
                            isEditingHex = false
                            setCurHsv((change.position.x / w) * 360f, curS, curV)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = Brush.horizontalGradient(hueSpectrum))
                    val hx = ((curH / 360f) * size.width).coerceIn(10.dp.toPx(), size.width - 10.dp.toPx())
                    drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = 11.dp.toPx(), center = Offset(hx, size.height / 2f))
                    drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(hx, size.height / 2f))
                    drawCircle(
                        color = Color(android.graphics.Color.HSVToColor(floatArrayOf(curH, 1f, 1f))),
                        radius = 6.dp.toPx(),
                        center = Offset(hx, size.height / 2f)
                    )
                }
            }

            // HEX Input Field (#RRGGBB)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF252934))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HEX  #", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF9EA2B0))
                Spacer(modifier = Modifier.width(4.dp))
                BasicTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                        hexInput = cleaned
                        isEditingHex = true
                        if (cleaned.length == 6) {
                            runCatching {
                                val parsed = android.graphics.Color.parseColor("#$cleaned")
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(parsed, hsv)
                                setCurHsv(hsv[0], hsv[1], hsv[2])
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.weight(1f)
                )
            }

            // Existing App Colors (1-tap reuse of colors already used/saved in theme & palettes)
            if (existingAppColors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Уже есть в приложении",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF9EA2B0)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        existingAppColors.forEach { sw ->
                            val isSelected = (sw.toArgb() and 0xFFFFFF) == (curColor.toArgb() and 0xFFFFFF)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(sw)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        AppHapticManager.playTick()
                                        isEditingHex = false
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(sw.toArgb(), hsv)
                                        setCurHsv(hsv[0], hsv[1], hsv[2])
                                    }
                            )
                        }
                    }
                }
            }

            // Quick Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                quickSwatches.forEach { sw ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(sw)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable {
                                AppHapticManager.playTick()
                                isEditingHex = false
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(sw.toArgb(), hsv)
                                setCurHsv(hsv[0], hsv[1], hsv[2])
                            }
                    )
                }
            }

            // Action Buttons: Отмена / Сохранить
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable {
                            AppHapticManager.playClick()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AutoResizedText("Отмена", fontSize = 14.sp, minFontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFD0D4E0), maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 46.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .clickable {
                            AppHapticManager.playClick()
                            onSave(accentColor, bgColor)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AutoResizedText("Сохранить", fontSize = 14.sp, minFontSize = 10.sp, fontWeight = FontWeight.Bold, color = previewPillText, maxLines = 1)
                }
            }
        }
    }
}
