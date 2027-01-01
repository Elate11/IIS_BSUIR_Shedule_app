@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.schedule

import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Request

import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.padding
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import androidx.compose.foundation.horizontalScroll
import dev.chrisbanes.haze.haze
import androidx.compose.ui.window.Dialog
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateColor
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.animateColor
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import java.io.IOException

import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.ImageRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.content.Intent
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.combinedClickable


@Composable
fun MinCustomizationView(
    MinBg: androidx.compose.ui.graphics.Color, MinBorder: androidx.compose.ui.graphics.Color, MinTextPrimary: androidx.compose.ui.graphics.Color, MinTextSecondary: androidx.compose.ui.graphics.Color, isDarkTheme: Boolean, currentAccent: androidx.compose.ui.graphics.Color, particlesEnabled: Boolean, particleSizeMultiplier: Float, transitionsEnabled: Boolean, transitionType: TransitionType, transitionSpeedMultiplier: Float, fontFamily: androidx.compose.ui.text.font.FontFamily, textSizeMultiplier: Float, bgMode: String, bgImageUri: String?, bgBlur: Float, bgDim: Float, bgEmoji: String, customParticleColor: androidx.compose.ui.graphics.Color?, onThemeToggle: () -> Unit, onAccentChange: (androidx.compose.ui.graphics.Color) -> Unit, onParticlesToggle: (Boolean) -> Unit, onParticleSizeChange: (Float) -> Unit, onTransitionsToggle: (Boolean) -> Unit, onTransitionTypeChange: (TransitionType) -> Unit, onTransitionSpeedChange: (Float) -> Unit, onFontChange: (androidx.compose.ui.text.font.FontFamily) -> Unit, onTextSizeChange: (Float) -> Unit, onPrimaryColorChange: (androidx.compose.ui.graphics.Color?) -> Unit, onBackgroundColorChange: (androidx.compose.ui.graphics.Color?) -> Unit, onBgModeChange: (String) -> Unit, onBgImageUriChange: (String?) -> Unit, onBgBlurChange: (Float) -> Unit, onBgDimChange: (Float) -> Unit, onBgEmojiChange: (String) -> Unit, onParticleColorChange: (androidx.compose.ui.graphics.Color?) -> Unit, onStyleChange: (StyleType) -> Unit, navMode: NavigationMode = NavigationMode.Buttons, onNavModeChange: (NavigationMode) -> Unit = {}, systemDynamicThemeEnabled: Boolean = false, onSystemDynamicThemeChange: (Boolean) -> Unit = {}, onBack: () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val customPrefs = androidx.compose.runtime.remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var savedCustomPalettesStr by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(customPrefs.getString("saved_palettes", "") ?: "") }
    val savedCustomPalettes = androidx.compose.runtime.remember(savedCustomPalettesStr) {
        savedCustomPalettesStr.split(";").filter { it.isNotEmpty() }.mapNotNull {
            try {
                val parts = it.split(",")
                Pair(Color(parts[0].toULong()), Color(parts[1].toULong()))
            } catch (e: Exception) { null }
        }
    }
    var paletteIndexToDelete by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    var showPrimaryStrip by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showBackgroundStrip by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showAccentStrip by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    androidx.activity.compose.BackHandler(enabled = paletteIndexToDelete != null) {
        paletteIndexToDelete = null
    }

    paletteIndexToDelete?.let { targetIndex ->
        val deleteDialogBg = if (MinTextPrimary.luminance() > 0.5f) AppleTokens.Tile2 else AppleTokens.CanvasWhite

        Dialog(onDismissRequest = { paletteIndexToDelete = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(deleteDialogBg)
                    .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Удалить сочетание цветов?",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MinTextPrimary
                        )
                        Text(
                            "Вы уверены, что хотите удалить это сохранённое сочетание цветов?",
                            fontSize = 14.sp,
                            color = MinTextSecondary,
                            lineHeight = 1.32.em
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                AppHapticManager.playClick()
                                paletteIndexToDelete = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MinTextPrimary.copy(alpha = 0.08f),
                                contentColor = MinTextPrimary
                            )
                        ) {
                            AutoResizedText("Отмена", fontWeight = FontWeight.Bold, minFontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                AppHapticManager.playClick()
                                val updatedStr = savedCustomPalettes
                                    .filterIndexed { idx, _ -> idx != targetIndex }
                                    .joinToString(";") { "${it.first.value},${it.second.value}" }
                                customPrefs.edit().putString("saved_palettes", updatedStr).apply()
                                savedCustomPalettesStr = updatedStr
                                paletteIndexToDelete = null
                            },
                            modifier = Modifier.weight(1.1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF3B30),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Удалить", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showPrimaryStrip) {
        ColorPickerDialog(
            initialColor = MinTextPrimary,
            onColorSelected = { onPrimaryColorChange(it) },
            onDismiss = { showPrimaryStrip = false }
        )
    }
    if (showBackgroundStrip) {
        ColorPickerDialog(
            initialColor = MinBg,
            onColorSelected = { onBackgroundColorChange(it) },
            onDismiss = { showBackgroundStrip = false }
        )
    }
    if (showAccentStrip) {
        ColorPickerDialog(
            initialColor = currentAccent,
            onColorSelected = { onAccentChange(it) },
            onDismiss = { showAccentStrip = false }
        )
    }

    val displayPrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    val expandedClusters = remember {
        mutableStateMapOf(
            "winter" to false,
            "theme" to false,
            "wallpaper" to false,
            "schedule" to false,
            "lesson_cards" to false,
            "notifications" to false,
            "navigation" to false,
            "animations" to false,
            "beer" to false
        )
    }
    var winterSnowBadge by remember { mutableStateOf(displayPrefs.getBoolean("snowfall_enabled", false)) }
    var winterGarlandBadge by remember { mutableStateOf(displayPrefs.getBoolean("garland_enabled", false)) }
    var bubbleCardConfig by remember { mutableStateOf(BubbleCardPrefs.read(displayPrefs)) }
    var widgetBubbleSyncEnabled by remember {
        mutableStateOf(displayPrefs.getBoolean("widget_bubble_cards_enabled", true))
    }
    var didInitBubbleWidgetSync by remember { mutableStateOf(false) }
    LaunchedEffect(bubbleCardConfig, widgetBubbleSyncEnabled) {
        if (!didInitBubbleWidgetSync) {
            didInitBubbleWidgetSync = true
        } else {
            delay(350L)
            ScheduleWidgetProvider.updateAllWidgets(context)
        }
    }
    var editingBubbleLessonType by remember { mutableStateOf<BubbleLessonType?>(null) }
    var previewBubbleLessonType by remember { mutableStateOf(BubbleLessonType.LECTURE) }

    // Floating live visual preview tooltip triggered whenever any slider/button/toggle changes
    var livePreviewKind by remember { mutableStateOf("bubble") } // "bubble" | "text" | "button" | "input"
    var livePreviewTitle by remember { mutableStateOf("") }
    var livePreviewValue by remember { mutableStateOf("") }
    var livePreviewTextScale by remember { mutableFloatStateOf(textSizeMultiplier) }
    var livePreviewNonce by remember { mutableLongStateOf(0L) }
    var showLivePreviewTooltip by remember { mutableStateOf(false) }

    fun showLivePreview(title: String, valueText: String, kind: String = "bubble") {
        livePreviewKind = kind
        livePreviewTitle = title
        livePreviewValue = valueText
        livePreviewNonce = System.nanoTime()
        showLivePreviewTooltip = true
    }

    LaunchedEffect(livePreviewNonce) {
        if (livePreviewNonce > 0L) {
            delay(2000L)
            showLivePreviewTooltip = false
        }
    }

    var beerUnlocked by remember { mutableStateOf(displayPrefs.getBoolean("beer_mode_unlocked", false)) }
    var beerActiveBadge by remember { mutableStateOf(displayPrefs.getBoolean("beer_enabled", false)) }
    var fishActiveBadge by remember { mutableStateOf(displayPrefs.getBoolean("dried_fish_enabled", false)) }
    var winterTitleTapCount by remember { mutableIntStateOf(0) }
    var lastWinterTitleTapMs by remember { mutableLongStateOf(0L) }
    androidx.compose.runtime.DisposableEffect(displayPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            when (key) {
                "snowfall_enabled" -> winterSnowBadge = sp.getBoolean("snowfall_enabled", false)
                "garland_enabled" -> winterGarlandBadge = sp.getBoolean("garland_enabled", false)
                "beer_mode_unlocked" -> beerUnlocked = sp.getBoolean("beer_mode_unlocked", false)
                "beer_enabled" -> beerActiveBadge = sp.getBoolean("beer_enabled", false)
                "dried_fish_enabled" -> fishActiveBadge = sp.getBoolean("dried_fish_enabled", false)
                else -> {
                    if (BubbleCardPrefs.isBubblePrefKey(key)) {
                        bubbleCardConfig = BubbleCardPrefs.read(sp)
                    }
                }
            }
        }
        displayPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { displayPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val beerBadgeText = when {
        beerActiveBadge && fishActiveBadge -> "Пиво · Рыба"
        beerActiveBadge -> "Пиво"
        fishActiveBadge -> "Рыба"
        else -> null
    }

    val winterBadgeText = when {
        winterSnowBadge && winterGarlandBadge -> "Снег · Гирлянда"
        winterSnowBadge -> "Снег"
        winterGarlandBadge -> "Гирлянда"
        else -> null
    }
    val themeSubtitle = when {
        systemDynamicThemeEnabled -> "Авто (Android) · палитры"
        isDarkTheme -> "Тёмная тема · палитры"
        else -> "Светлая тема · палитры"
    }
    val bgSubtitle = when (bgMode) {
        "Gallery" -> "Фото и цветокор"
        "Video" -> "Видео и цветокор"
        "Gradient" -> "Динамический градиент"
        else -> "Сплошной · обои и виджет"
    }
    val bubbleCardSubtitle = if (bubbleCardConfig.enabled) {
        val alphaPct = (bubbleCardConfig.bgAlpha * 100).toInt()
        "${bubbleCardConfig.layout.label} · фон $alphaPct% · надписи: ${BubbleCardPrefs.densityLabel(bubbleCardConfig.patternDensity).lowercase()}"
    } else {
        "Классический стиль · прозрачность, цвета и макет пузырей M3"
    }
    val bubbleCardBadge = if (bubbleCardConfig.enabled) "Пузыри M3" else null

    editingBubbleLessonType?.let { targetType ->
        val initialCol = bubbleCardConfig.typeColors[targetType]?.let { Color(it) }
            ?: BubbleCardPrefs.defaultAccentColor(targetType, isDarkTheme)
        ColorPickerDialog(
            initialColor = initialCol,
            onColorSelected = { picked ->
                BubbleCardPrefs.setTypeColor(displayPrefs, targetType, picked.toArgb())
                bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                previewBubbleLessonType = targetType
                editingBubbleLessonType = null
                showLivePreview("Цвет · ${targetType.title}", "#${String.format("%06X", picked.toArgb() and 0xFFFFFF)}", "bubble")
            },
            onDismiss = { editingBubbleLessonType = null }
        )
    }

    val navSubtitle = "${navMode.title} · акселерометр · вибро"
    androidx.compose.runtime.DisposableEffect(Unit) {
        CustomizationBackdropState.isOpen = true
        onDispose { CustomizationBackdropState.isOpen = false }
    }
    val customMenuScrim = if (MinBg == Color.Transparent) {
        if (isDarkTheme) Color(0xFF0E0F14) else Color(0xFFF6F6F9)
    } else MinBg

    Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .background(customMenuScrim)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
    ) {
        item {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.KeyboardArrowLeft, contentDescription = "Назад", tint = MinTextPrimary, modifier = androidx.compose.ui.Modifier.size(32.dp).clickable { onBack() })
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                AutoResizedText(
                    text = "Кастомизация",
                    fontSize = 33.sp,
                    minFontSize = 18.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = MinTextPrimary,
                    maxLines = 1,
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(24.dp))
        }

        // ============================================================
        // 2. ТЕМА И ПАЛИТРА
        // ============================================================
        item(key = "cluster_theme") {
            CustomizationClusterCard(
                title = "Тема и палитра",
                subtitle = themeSubtitle,
                icon = Icons.Outlined.Palette,
                expanded = expandedClusters["theme"] == true,
                onToggle = { expandedClusters["theme"] = !(expandedClusters["theme"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent,
                badgeText = if (systemDynamicThemeEnabled) "Авто" else null
            ) {
            androidx.compose.foundation.layout.Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    AutoResizedText("Тема", fontSize = 19.sp, minFontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.size(48.dp).border(1.dp, MinTextSecondary.copy(alpha=0.5f), androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).background(if (isDarkTheme) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White).clickable {
                        AppHapticManager.playClick()
                        AppHapticManager.playClick()
                        onThemeToggle()
                    })
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    AutoResizedText(if (systemDynamicThemeEnabled) "Авто" else if (isDarkTheme) "Темная" else "Светлая", fontSize = 17.sp, minFontSize = 10.sp, color = MinTextSecondary, maxLines = 1)
                }

                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    AutoResizedText("Основной", fontSize = 19.sp, minFontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.size(48.dp).border(1.dp, MinTextSecondary.copy(alpha=0.5f), androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).background(MinTextPrimary).clickable {
                        AppHapticManager.playClick()
                        showPrimaryStrip = true
                    })
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    AutoResizedText("Сброс", fontSize = 17.sp, minFontSize = 10.sp, color = MinTextSecondary, maxLines = 1, modifier = androidx.compose.ui.Modifier.clickable {
                        AppHapticManager.playClick()
                        onPrimaryColorChange(null)
                    })
                }
    
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    AutoResizedText("Фон", fontSize = 19.sp, minFontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.size(48.dp).border(1.dp, MinTextSecondary.copy(alpha=0.5f), androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).background(MinBg).clickable {
                        AppHapticManager.playClick()
                        showBackgroundStrip = true
                    })
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    AutoResizedText("Сброс", fontSize = 17.sp, minFontSize = 10.sp, color = MinTextSecondary, maxLines = 1, modifier = androidx.compose.ui.Modifier.clickable {
                        AppHapticManager.playClick()
                        onBackgroundColorChange(null)
                    })
                }
            }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Тема и цвета Android",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (systemDynamicThemeEnabled) "Системная тема и динамическая палитра устройства" else "Повторять тему и палитру устройства",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = systemDynamicThemeEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        onSystemDynamicThemeChange(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                var materialKit3Local by remember { mutableStateOf(displayPrefs.getBoolean("material_kit_3_enabled", true)) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            "Стиль Material Kit 3",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary,
                            style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                        )
                        Text(
                            if (materialKit3Local) "Док навигации, сегменты, кнопки, шторки и карточки M3" else "Классический интерфейс (ползунки и свичи M3 остаются)",
                            fontSize = 13.sp,
                            color = MinTextSecondary
                        )
                    }
                    Switch(
                        checked = materialKit3Local,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            materialKit3Local = enabled
                            displayPrefs.edit().putBoolean("material_kit_3_enabled", enabled).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                // Custom Button & Button Text Colors (defaults to theme color when toggled off)
                var btnColorsEnabled by remember { mutableStateOf(displayPrefs.getBoolean("custom_button_colors_enabled", false)) }
                var btnBgOverride by remember {
                    mutableStateOf(displayPrefs.getInt("custom_button_bg_color", -1).let { if (it == -1) null else Color(it) })
                }
                var btnTextOverride by remember {
                    mutableStateOf(displayPrefs.getInt("custom_button_text_color", -1).let { if (it == -1) null else Color(it) })
                }
                var showBtnBgPicker by remember { mutableStateOf(false) }
                var showBtnTextPicker by remember { mutableStateOf(false) }

                // Smart Wallpaper Palette Auto-Picker (Photo + 3-frame Video + Color Grading + WCAG contrast)
                val paletteScope = rememberCoroutineScope()
                var extractedPresets by remember { mutableStateOf<List<WallpaperPalettePreset>>(emptyList()) }
                var isExtractingPalette by remember { mutableStateOf(false) }
                var selectedPresetId by remember { mutableStateOf<String?>(null) }
                var paletteStatusMessage by remember { mutableStateOf<String?>(null) }

                data class PaletteUndoSnapshot(
                    val wasDark: Boolean,
                    val primaryInt: Int,
                    val bgInt: Int,
                    val btnEnabled: Boolean,
                    val btnBgInt: Int,
                    val btnTextInt: Int,
                    val inputEnabled: Boolean,
                    val inputBgInt: Int,
                    val inputTextInt: Int
                )
                var undoSnapshot by remember { mutableStateOf<PaletteUndoSnapshot?>(null) }

                val hasWallpaperMedia = (bgMode == "Gallery" && !bgImageUri.isNullOrBlank()) ||
                    (bgMode == "Video" && !displayPrefs.getString("bgVideoUri", null).isNullOrBlank())

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MinTextPrimary.copy(alpha = 0.04f))
                        .border(1.dp, MinBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(currentAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = currentAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (hasWallpaperMedia) "Лучшие цвета под обои" else "Лучшие цвета под фон",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MinTextPrimary
                            )
                            Text(
                                if (hasWallpaperMedia) "Подбирает цвета текста, кнопок и полей под обои"
                                else "Подбирает цвета текста, кнопок и полей под текущий фон",
                                fontSize = 12.5.sp,
                                color = MinTextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                AppHapticManager.playClick()
                                val vPath = displayPrefs.getString("bgVideoUri", null)
                                isExtractingPalette = true
                                paletteStatusMessage = null
                                paletteScope.launch {
                                    val presets = if (hasWallpaperMedia) {
                                        WallpaperPaletteExtractor.extractPresets(
                                            context = context,
                                            bgMode = bgMode,
                                            bgImageUri = bgImageUri,
                                            bgVideoUri = vPath,
                                            brightness = displayPrefs.getFloat("bgBrightness", 0f),
                                            contrast = displayPrefs.getFloat("bgContrast", 1f),
                                            saturation = displayPrefs.getFloat("bgSaturation", 1f),
                                            warmth = displayPrefs.getFloat("bgWarmth", 0f),
                                            dim = bgDim
                                        )
                                    } else {
                                        val savedBgInt = displayPrefs.getInt("customBackgroundColor", -1)
                                        val resolvedPlainBg = when {
                                            savedBgInt != -1 -> Color(savedBgInt)
                                            MinBg != Color.Transparent -> MinBg
                                            isDarkTheme -> Color(0xFF0E0F14)
                                            else -> Color(0xFFF6F6F9)
                                        }
                                        WallpaperPaletteExtractor.buildPresetsForPlainBackground(
                                            backgroundColor = resolvedPlainBg,
                                            currentAccent = currentAccent,
                                            isDarkTheme = isDarkTheme,
                                            bgMode = bgMode
                                        )
                                    }
                                    isExtractingPalette = false
                                    if (presets.isNotEmpty()) {
                                        extractedPresets = presets
                                        selectedPresetId = null
                                    } else {
                                        paletteStatusMessage = "Не удалось проанализировать фон — попробуйте ещё раз"
                                    }
                                }
                            },
                            enabled = !isExtractingPalette,
                            modifier = Modifier.heightIn(min = 42.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = currentAccent,
                                contentColor = if (currentAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                            )
                        ) {
                            if (isExtractingPalette) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = if (currentAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            AutoResizedText(
                                if (isExtractingPalette) "Анализ..." else if (extractedPresets.isEmpty()) "Подобрать цвета" else "Обновить подбор",
                                fontSize = 14.sp,
                                minFontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        if (undoSnapshot != null) {
                            OutlinedButton(
                                onClick = {
                                    AppHapticManager.playClick()
                                    val snap = undoSnapshot ?: return@OutlinedButton
                                    if (isDarkTheme != snap.wasDark) {
                                        onThemeToggle()
                                    }
                                    onPrimaryColorChange(if (snap.primaryInt == -1) null else Color(snap.primaryInt))
                                    onBackgroundColorChange(if (snap.bgInt == -1) null else Color(snap.bgInt))
                                    btnColorsEnabled = snap.btnEnabled
                                    btnBgOverride = if (snap.btnBgInt == -1) null else Color(snap.btnBgInt)
                                    btnTextOverride = if (snap.btnTextInt == -1) null else Color(snap.btnTextInt)
                                    displayPrefs.edit()
                                        .putBoolean("custom_button_colors_enabled", snap.btnEnabled)
                                        .putInt("custom_button_bg_color", snap.btnBgInt)
                                        .putInt("custom_button_text_color", snap.btnTextInt)
                                        .putBoolean("custom_input_colors_enabled", snap.inputEnabled)
                                        .putInt("custom_input_bg_color", snap.inputBgInt)
                                        .putInt("custom_input_text_color", snap.inputTextInt)
                                        .apply()
                                    selectedPresetId = null
                                    undoSnapshot = null
                                    paletteStatusMessage = "Прежние цвета восстановлены"
                                },
                                modifier = Modifier.heightIn(min = 42.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MinTextPrimary)
                            ) {
                                Text("Сбросить", fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                        }
                    }

                    paletteStatusMessage?.let { msg ->
                        Text(
                            msg,
                            fontSize = 12.5.sp,
                            color = MinTextSecondary
                        )
                    }

                    if (extractedPresets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            extractedPresets.forEach { preset ->
                                val isSel = selectedPresetId == preset.id
                                Column(
                                    modifier = Modifier
                                        .widthIn(min = 144.dp, max = 188.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSel) preset.accentColor.copy(alpha = 0.16f)
                                            else MinTextPrimary.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            if (isSel) 2.dp else 1.dp,
                                            if (isSel) preset.accentColor else MinBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            AppHapticManager.playClick()
                                            if (undoSnapshot == null) {
                                                undoSnapshot = PaletteUndoSnapshot(
                                                    wasDark = isDarkTheme,
                                                    primaryInt = displayPrefs.getInt("customPrimaryColor", -1),
                                                    bgInt = displayPrefs.getInt("customBackgroundColor", -1),
                                                    btnEnabled = displayPrefs.getBoolean("custom_button_colors_enabled", false),
                                                    btnBgInt = displayPrefs.getInt("custom_button_bg_color", -1),
                                                    btnTextInt = displayPrefs.getInt("custom_button_text_color", -1),
                                                    inputEnabled = displayPrefs.getBoolean("custom_input_colors_enabled", false),
                                                    inputBgInt = displayPrefs.getInt("custom_input_bg_color", -1),
                                                    inputTextInt = displayPrefs.getInt("custom_input_text_color", -1)
                                                )
                                            }
                                            if (systemDynamicThemeEnabled) {
                                                onSystemDynamicThemeChange(false)
                                            }
                                            if (isDarkTheme != preset.recommendedDarkTheme) {
                                                onThemeToggle()
                                            }
                                            onPrimaryColorChange(preset.accentColor)
                                            onBackgroundColorChange(preset.backgroundColor)
                                            onAccentChange(preset.accentColor)
                                            btnColorsEnabled = true
                                            btnBgOverride = preset.buttonBgColor
                                            btnTextOverride = preset.buttonTextColor
                                            displayPrefs.edit()
                                                .putBoolean("custom_button_colors_enabled", true)
                                                .putInt("custom_button_bg_color", preset.buttonBgColor.toArgb())
                                                .putInt("custom_button_text_color", preset.buttonTextColor.toArgb())
                                                .putBoolean("custom_input_colors_enabled", true)
                                                .putInt("custom_input_bg_color", preset.inputBgColor.toArgb())
                                                .putInt("custom_input_text_color", preset.inputTextColor.toArgb())
                                                .apply()
                                            selectedPresetId = preset.id
                                            paletteStatusMessage = "Применён пресет «${preset.name}»"
                                        }
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        preset.previewSwatches.forEach { swatch ->
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch)
                                                    .border(0.75.dp, MinTextPrimary.copy(alpha = 0.25f), CircleShape)
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            preset.name,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MinTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            preset.subtitle,
                                            fontSize = 11.5.sp,
                                            color = MinTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                val previewBtnBg = if (btnColorsEnabled) (btnBgOverride ?: currentAccent) else currentAccent
                val previewBtnText = if (btnColorsEnabled) {
                    btnTextOverride ?: if (previewBtnBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                } else {
                    if (previewBtnBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                }

                if (showBtnBgPicker) {
                    ColorPickerDialog(
                        initialColor = previewBtnBg,
                        onColorSelected = { col ->
                            btnBgOverride = col
                            displayPrefs.edit().putInt("custom_button_bg_color", col.toArgb()).apply()
                            showLivePreview("Фон кнопок", "#${String.format("%06X", col.toArgb() and 0xFFFFFF)}", "button")
                        },
                        onDismiss = { showBtnBgPicker = false }
                    )
                }
                if (showBtnTextPicker) {
                    ColorPickerDialog(
                        initialColor = previewBtnText,
                        onColorSelected = { col ->
                            btnTextOverride = col
                            displayPrefs.edit().putInt("custom_button_text_color", col.toArgb()).apply()
                            showLivePreview("Текст кнопок", "#${String.format("%06X", col.toArgb() and 0xFFFFFF)}", "button")
                        },
                        onDismiss = { showBtnTextPicker = false }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            "Свой цвет кнопок и текста",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary,
                            style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                        )
                        Text(
                            if (btnColorsEnabled) "Настроены вручную для кнопок (Сессия и др.)" else "Подтягивается автоматически из темы",
                            fontSize = 13.sp,
                            color = MinTextSecondary
                        )
                    }
                    Switch(
                        checked = btnColorsEnabled,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            btnColorsEnabled = enabled
                            displayPrefs.edit().putBoolean("custom_button_colors_enabled", enabled).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                AnimatedVisibility(visible = btnColorsEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Live button preview pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                .background(previewBtnBg)
                                .padding(horizontal = 20.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Пример кнопки",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = previewBtnText
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                AutoResizedText("Фон кнопок", fontSize = 16.sp, minFontSize = 10.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .border(1.dp, MinTextSecondary.copy(alpha = 0.5f), CircleShape)
                                        .clip(CircleShape)
                                        .background(previewBtnBg)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            showBtnBgPicker = true
                                        }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                AutoResizedText(
                                    "Сброс",
                                    fontSize = 14.sp,
                                    minFontSize = 10.sp,
                                    color = MinTextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.clickable {
                                        AppHapticManager.playClick()
                                        btnBgOverride = null
                                        displayPrefs.edit().putInt("custom_button_bg_color", -1).apply()
                                    }
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                AutoResizedText("Текст кнопок", fontSize = 16.sp, minFontSize = 10.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .border(1.dp, MinTextSecondary.copy(alpha = 0.5f), CircleShape)
                                        .clip(CircleShape)
                                        .background(previewBtnText)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            showBtnTextPicker = true
                                        }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                AutoResizedText(
                                    "Сброс",
                                    fontSize = 14.sp,
                                    minFontSize = 10.sp,
                                    color = MinTextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.clickable {
                                        AppHapticManager.playClick()
                                        btnTextOverride = null
                                        displayPrefs.edit().putInt("custom_button_text_color", -1).apply()
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Custom Input Field & Input Text Colors (replaces default dark gray field background)
                var inputColorsEnabled by remember { mutableStateOf(displayPrefs.getBoolean("custom_input_colors_enabled", false)) }
                var inputBgOverride by remember {
                    mutableStateOf(displayPrefs.getInt("custom_input_bg_color", -1).let { if (it == -1) null else Color(it) })
                }
                var inputTextOverride by remember {
                    mutableStateOf(displayPrefs.getInt("custom_input_text_color", -1).let { if (it == -1) null else Color(it) })
                }
                LaunchedEffect(selectedPresetId, undoSnapshot) {
                    inputColorsEnabled = displayPrefs.getBoolean("custom_input_colors_enabled", false)
                    inputBgOverride = displayPrefs.getInt("custom_input_bg_color", -1).let { if (it == -1) null else Color(it) }
                    inputTextOverride = displayPrefs.getInt("custom_input_text_color", -1).let { if (it == -1) null else Color(it) }
                }
                var showInputBgPicker by remember { mutableStateOf(false) }
                var showInputTextPicker by remember { mutableStateOf(false) }

                val defaultInputBg = if (isDarkTheme) Color(0xFF1C1D24) else Color(0xFFFFFFFF)
                val previewInputBg = if (inputColorsEnabled) (inputBgOverride ?: defaultInputBg) else defaultInputBg
                val previewInputText = if (inputColorsEnabled) {
                    inputTextOverride ?: if (previewInputBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                } else {
                    if (previewInputBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                }

                if (showInputBgPicker) {
                    ColorPickerDialog(
                        initialColor = previewInputBg,
                        onColorSelected = { col ->
                            inputBgOverride = col
                            displayPrefs.edit().putInt("custom_input_bg_color", col.toArgb()).apply()
                            showLivePreview("Фон полей ввода", "#${String.format("%06X", col.toArgb() and 0xFFFFFF)}", "input")
                        },
                        onDismiss = { showInputBgPicker = false }
                    )
                }
                if (showInputTextPicker) {
                    ColorPickerDialog(
                        initialColor = previewInputText,
                        onColorSelected = { col ->
                            inputTextOverride = col
                            displayPrefs.edit().putInt("custom_input_text_color", col.toArgb()).apply()
                            showLivePreview("Текст полей ввода", "#${String.format("%06X", col.toArgb() and 0xFFFFFF)}", "input")
                        },
                        onDismiss = { showInputTextPicker = false }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            "Свой цвет полей ввода",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary,
                            style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                        )
                        Text(
                            if (inputColorsEnabled) "Фон и текст поиска, заметок и ввода группы" else "Стандартный фон полей из темы",
                            fontSize = 13.sp,
                            color = MinTextSecondary
                        )
                    }
                    Switch(
                        checked = inputColorsEnabled,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            inputColorsEnabled = enabled
                            displayPrefs.edit().putBoolean("custom_input_colors_enabled", enabled).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                AnimatedVisibility(visible = inputColorsEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppHapticManager.playClick()
                                val vPath = displayPrefs.getString("bgVideoUri", null)
                                paletteScope.launch {
                                    val presets = if (hasWallpaperMedia) {
                                        WallpaperPaletteExtractor.extractPresets(
                                            context = context,
                                            bgMode = bgMode,
                                            bgImageUri = bgImageUri,
                                            bgVideoUri = vPath,
                                            brightness = displayPrefs.getFloat("bgBrightness", 0f),
                                            contrast = displayPrefs.getFloat("bgContrast", 1f),
                                            saturation = displayPrefs.getFloat("bgSaturation", 1f),
                                            warmth = displayPrefs.getFloat("bgWarmth", 0f),
                                            dim = bgDim
                                        )
                                    } else {
                                        val savedBgInt = displayPrefs.getInt("customBackgroundColor", -1)
                                        val resolvedPlainBg = when {
                                            savedBgInt != -1 -> Color(savedBgInt)
                                            MinBg != Color.Transparent -> MinBg
                                            isDarkTheme -> Color(0xFF0E0F14)
                                            else -> Color(0xFFF6F6F9)
                                        }
                                        WallpaperPaletteExtractor.buildPresetsForPlainBackground(
                                            backgroundColor = resolvedPlainBg,
                                            currentAccent = currentAccent,
                                            isDarkTheme = isDarkTheme,
                                            bgMode = bgMode
                                        )
                                    }
                                    val best = presets.firstOrNull()
                                    if (best != null) {
                                        inputBgOverride = best.inputBgColor
                                        inputTextOverride = best.inputTextColor
                                        displayPrefs.edit()
                                            .putBoolean("custom_input_colors_enabled", true)
                                            .putInt("custom_input_bg_color", best.inputBgColor.toArgb())
                                            .putInt("custom_input_text_color", best.inputTextColor.toArgb())
                                            .apply()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, currentAccent.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = currentAccent)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoResizedText(
                                if (hasWallpaperMedia) "Подобрать цвет полей под обои" else "Подобрать цвет полей под фон",
                                fontSize = 13.5.sp,
                                minFontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(previewInputBg)
                                .border(1.dp, currentAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = previewInputText.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Пример поля ввода...", fontSize = 14.sp, color = previewInputText)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                AutoResizedText("Фон поля", fontSize = 16.sp, minFontSize = 10.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .border(1.dp, MinTextSecondary.copy(alpha = 0.5f), CircleShape)
                                        .clip(CircleShape)
                                        .background(previewInputBg)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            showInputBgPicker = true
                                        }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                AutoResizedText(
                                    "Сброс",
                                    fontSize = 14.sp,
                                    minFontSize = 10.sp,
                                    color = MinTextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.clickable {
                                        AppHapticManager.playClick()
                                        inputBgOverride = null
                                        displayPrefs.edit().putInt("custom_input_bg_color", -1).apply()
                                    }
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                AutoResizedText("Текст поля", fontSize = 16.sp, minFontSize = 10.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary, maxLines = 1)
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .border(1.dp, MinTextSecondary.copy(alpha = 0.5f), CircleShape)
                                        .clip(CircleShape)
                                        .background(previewInputText)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            showInputTextPicker = true
                                        }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                AutoResizedText(
                                    "Сброс",
                                    fontSize = 14.sp,
                                    minFontSize = 10.sp,
                                    color = MinTextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.clickable {
                                        AppHapticManager.playClick()
                                        inputTextOverride = null
                                        displayPrefs.edit().putInt("custom_input_text_color", -1).apply()
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))
            Text("Сочетания цветов", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val baseViewConfig = androidx.compose.ui.platform.LocalViewConfiguration.current
                val veryLongPressViewConfig = androidx.compose.runtime.remember(baseViewConfig) {
                    object : androidx.compose.ui.platform.ViewConfiguration by baseViewConfig {
                        override val longPressTimeoutMillis: Long get() = 1100L
                    }
                }

                var showAddPaletteDialog by remember { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MinTextSecondary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable {
                            AppHapticManager.playClick()
                            showAddPaletteDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Создать палитру", tint = MinTextPrimary)
                }

                if (showAddPaletteDialog) {
                    CustomPaletteCreatorDialog(
                        initialAccent = currentAccent,
                        initialBackground = if (MinBg != Color.Transparent) MinBg else if (isDarkTheme) Color(0xFF101116) else Color(0xFFF5F5F7),
                        onDismiss = { showAddPaletteDialog = false },
                        onSave = { pickedAccent, pickedBg ->
                            val newStr = if (savedCustomPalettesStr.isEmpty()) {
                                "${pickedAccent.value},${pickedBg.value}"
                            } else {
                                "$savedCustomPalettesStr;${pickedAccent.value},${pickedBg.value}"
                            }
                            customPrefs.edit().putString("saved_palettes", newStr).apply()
                            savedCustomPalettesStr = newStr
                            onPrimaryColorChange(pickedAccent)
                            onBackgroundColorChange(pickedBg)
                            showAddPaletteDialog = false
                        }
                    )
                }

                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalViewConfiguration provides veryLongPressViewConfig
                ) {
                    savedCustomPalettes.forEachIndexed { index, palette ->
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.second)
                                .border(1.dp, MinTextSecondary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        AppHapticManager.playClick()
                                        onPrimaryColorChange(palette.first)
                                        onBackgroundColorChange(palette.second)
                                    },
                                    onLongClick = {
                                        AppHapticManager.playClick()
                                        paletteIndexToDelete = index
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(palette.first))
                        }
                    }
                }

                val recommendedPalettes = listOf(
                    // Минималистичный
                    Pair(Color(0xFFE53935), Color(0xFFFFEBEE)),
                    Pair(Color(0xFF43A047), Color(0xFFE8F5E9)),
                    Pair(Color(0xFF1E88E5), Color(0xFFE3F2FD)),
                    Pair(Color(0xFFFFB300), Color(0xFF333333)),
                    Pair(Color(0xFF00E5FF), Color(0xFF111111)),
                    Pair(Color(0xFFE0E0E0), Color(0xFF000000)),
                    // Техно / Linux
                    Pair(Color(0xFF00FF41), Color(0xFF0D0D0D)),   // классик терминал
                    Pair(Color(0xFF00FFFF), Color(0xFF001020)),   // циан киберпанк
                    Pair(Color(0xFFFF6600), Color(0xFF120800)),   // amber терминал
                    Pair(Color(0xFFBD93F9), Color(0xFF1E1535)),   // dracula purple
                    Pair(Color(0xFF50FA7B), Color(0xFF0A1628))    // dracula green
                )
                recommendedPalettes.forEach { palette ->
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.second)
                            .border(1.dp, MinBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                AppHapticManager.playClick()
                                onPrimaryColorChange(palette.first)
                                onBackgroundColorChange(palette.second)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(palette.first))
                    }
                }
            }

            }
        }

        // ============================================================
        // 3. ФОН, ВИДЕО И 3D-ОБОИ
        // ============================================================
        item(key = "cluster_wallpaper") {
            CustomizationClusterCard(
                title = "Фон, видео и виджет",
                subtitle = bgSubtitle,
                icon = Icons.Outlined.Wallpaper,
                expanded = expandedClusters["wallpaper"] == true,
                onToggle = { expandedClusters["wallpaper"] = !(expandedClusters["wallpaper"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent
            ) {
            Text("Пользовательский фон", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Solid" to "Сплошной", "Gallery" to "Фото", "Video" to "Видео", "Gradient" to "Градиент").forEach { (mode, name) ->
                    androidx.compose.material3.TextButton(
                        onClick = {
                            AppHapticManager.playClick()
                            onBgModeChange(mode)
                        },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = if (bgMode == mode) MinTextPrimary else MinTextSecondary
                        )
                    ) {
                        Text(name, fontWeight = if (bgMode == mode) FontWeight.SemiBold else FontWeight.Bold)
                    }
                }
            }
            
            if (bgMode == "Gallery" || bgMode == "Video" || bgMode == "Gradient") {
                Spacer(modifier = Modifier.height(16.dp))
                if (bgMode == "Video") {
                    val vContext = androidx.compose.ui.platform.LocalContext.current
                    val vScope = androidx.compose.runtime.rememberCoroutineScope()
                    val vPrefs = remember { vContext.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
                    var curVideoPath by remember { mutableStateOf(vPrefs.getString("bgVideoUri", null)) }
                    var pendingVideoPath by remember { mutableStateOf<String?>(null) }
                    var showVideoEditor by remember { mutableStateOf(false) }
                    var isApplyingVideo by remember { mutableStateOf(false) }
                    var vBrightness by remember { mutableFloatStateOf(vPrefs.getFloat("bgBrightness", 0f)) }
                    var vContrast by remember { mutableFloatStateOf(vPrefs.getFloat("bgContrast", 1f)) }
                    var vSaturation by remember { mutableFloatStateOf(vPrefs.getFloat("bgSaturation", 1f)) }
                    var vWarmth by remember { mutableFloatStateOf(vPrefs.getFloat("bgWarmth", 0f)) }
                    var vSpeed by remember { mutableFloatStateOf(vPrefs.getFloat("bgVideoSpeed", 1.0f)) }
                    var vMuted by remember { mutableStateOf(vPrefs.getBoolean("bgVideoMuted", true)) }
                    var vZoom by remember { mutableFloatStateOf(vPrefs.getFloat("bgVideoZoom", 1.0f)) }
                    var vOffX by remember { mutableFloatStateOf(vPrefs.getFloat("bgVideoOffsetX", 0.0f)) }
                    var vOffY by remember { mutableFloatStateOf(vPrefs.getFloat("bgVideoOffsetY", 0.0f)) }
                    var vRot by remember { mutableIntStateOf(vPrefs.getInt("bgVideoRotation", 0)) }

                    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) {
                            isApplyingVideo = true
                            vScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val savedPath = copyVideoToInternalStorage(
                                    context = vContext,
                                    uri = uri,
                                    filenamePrefix = "custom_background_video",
                                    cleanupPrevious = false
                                )
                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    isApplyingVideo = false
                                    if (savedPath != null) {
                                        // Open framing & color grading editor immediately, just like photo wallpaper
                                        pendingVideoPath = savedPath
                                        showVideoEditor = true
                                    } else {
                                        android.widget.Toast.makeText(
                                            vContext,
                                            "Не удалось загрузить видео",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppHapticManager.playClick()
                                videoLauncher.launch("video/*")
                            },
                            enabled = !isApplyingVideo,
                            border = androidx.compose.foundation.BorderStroke(2.dp, MinTextPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MinTextPrimary)
                        ) {
                            AutoResizedText(
                                if (isApplyingVideo) "Загрузка..." else if (curVideoPath == null) "Поставить видео" else "Сменить видео",
                                fontSize = 14.sp,
                                minFontSize = 10.sp,
                                color = MinTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (curVideoPath != null && !isApplyingVideo) {
                            OutlinedButton(
                                onClick = {
                                    AppHapticManager.playClick()
                                    pendingVideoPath = null
                                    showVideoEditor = true
                                },
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, currentAccent),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = currentAccent)
                            ) {
                                AutoResizedText(
                                    "Кадр и цветокор",
                                    fontSize = 14.sp,
                                    minFontSize = 10.sp,
                                    color = currentAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    val isNewPendingVideo = pendingVideoPath != null
                    val videoPathForEditor = pendingVideoPath ?: curVideoPath
                    if (showVideoEditor && videoPathForEditor != null) {
                        BgVideoEditorDialog(
                            sourcePath = videoPathForEditor,
                            initialBrightness = vBrightness,
                            initialContrast = vContrast,
                            initialSaturation = vSaturation,
                            initialWarmth = vWarmth,
                            initialBlur = bgBlur,
                            initialDim = bgDim,
                            initialSpeed = vSpeed,
                            initialMuted = vMuted,
                            initialZoom = if (isNewPendingVideo) 1f else vZoom,
                            initialOffsetXNorm = if (isNewPendingVideo) 0f else vOffX,
                            initialOffsetYNorm = if (isNewPendingVideo) 0f else vOffY,
                            initialRotationDeg = if (isNewPendingVideo) 0 else vRot,
                            isDarkTheme = isDarkTheme,
                            MinBorder = MinBorder,
                            MinTextPrimary = MinTextPrimary,
                            MinTextSecondary = MinTextSecondary,
                            MinAccent = currentAccent,
                            onDismiss = {
                                val tempToRemove = pendingVideoPath
                                if (tempToRemove != null && tempToRemove != curVideoPath) {
                                    vScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        runCatching { java.io.File(tempToRemove).delete() }
                                    }
                                }
                                pendingVideoPath = null
                                showVideoEditor = false
                            },
                            onApply = { b, c, s, w, bl, dm, sp, m, zm, ox, oy, rot ->
                                val appliedPath = videoPathForEditor
                                curVideoPath = appliedPath
                                pendingVideoPath = null
                                vBrightness = b; vContrast = c; vSaturation = s; vWarmth = w
                                vSpeed = sp; vMuted = m; vZoom = zm; vOffX = ox; vOffY = oy; vRot = rot
                                vPrefs.edit()
                                    .putString("bgVideoUri", appliedPath)
                                    .putFloat("bgBrightness", b)
                                    .putFloat("bgContrast", c)
                                    .putFloat("bgSaturation", s)
                                    .putFloat("bgWarmth", w)
                                    .putFloat("bgVideoSpeed", sp)
                                    .putBoolean("bgVideoMuted", m)
                                    .putFloat("bgVideoZoom", zm)
                                    .putFloat("bgVideoOffsetX", ox)
                                    .putFloat("bgVideoOffsetY", oy)
                                    .putInt("bgVideoRotation", rot)
                                    .apply()
                                // Clean up any stale background video copies in background
                                vScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    val keepName = java.io.File(appliedPath).name
                                    vContext.filesDir.listFiles { f ->
                                        f.name.startsWith("custom_background_video") && f.name.endsWith(".mp4") && f.name != keepName
                                    }?.forEach { old -> runCatching { old.delete() } }
                                }
                                onBgBlurChange(bl)
                                onBgDimChange(dm)
                                onBgModeChange("Video")
                                showVideoEditor = false
                                android.widget.Toast.makeText(
                                    vContext,
                                    "Видео-обои установлены",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                if (bgMode == "Gallery") {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    val bgPrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
                    var editorSourcePath by remember { mutableStateOf<String?>(null) }
                    var curBrightness by remember { mutableFloatStateOf(bgPrefs.getFloat("bgBrightness", 0f)) }
                    var curContrast by remember { mutableFloatStateOf(bgPrefs.getFloat("bgContrast", 1f)) }
                    var curSaturation by remember { mutableFloatStateOf(bgPrefs.getFloat("bgSaturation", 1f)) }
                    var curWarmth by remember { mutableFloatStateOf(bgPrefs.getFloat("bgWarmth", 0f)) }

                    fun saveColorGrade(b: Float, c: Float, s: Float, w: Float) {
                        curBrightness = b
                        curContrast = c
                        curSaturation = s
                        curWarmth = w
                        bgPrefs.edit()
                            .putFloat("bgBrightness", b)
                            .putFloat("bgContrast", c)
                            .putFloat("bgSaturation", s)
                            .putFloat("bgWarmth", w)
                            .apply()
                    }

                    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) {
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                try {
                                    val origFile = java.io.File(context.filesDir, "custom_background_orig.png")
                                    context.contentResolver.openInputStream(uri)?.use { input ->
                                        origFile.outputStream().use { output ->
                                            input.copyTo(output)
                                        }
                                    }
                                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        editorSourcePath = origFile.absolutePath
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        editorSourcePath = uri.toString()
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppHapticManager.playClick()
                                launcher.launch("image/*")
                            },
                            border = androidx.compose.foundation.BorderStroke(2.dp, MinTextPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MinTextPrimary)
                        ) {
                            AutoResizedText("Выбрать фото", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        if (bgImageUri != null) {
                            OutlinedButton(
                                onClick = {
                                    AppHapticManager.playClick()
                                    val origFile = java.io.File(context.filesDir, "custom_background_orig.png")
                                    editorSourcePath = if (origFile.exists()) origFile.absolutePath else bgImageUri
                                },
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, currentAccent),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = currentAccent)
                            ) {
                                AutoResizedText("Обрезка и цветокор", fontSize = 14.sp, minFontSize = 10.sp, color = currentAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }

                    editorSourcePath?.let { safePhotoSource ->
                        val opaquePhotoEditorBg = if (isDarkTheme) Color(0xFF14151C) else Color(0xFFF6F7FA)
                        BgPhotoEditorDialog(
                            sourceUriOrPath = safePhotoSource,
                            initialBrightness = curBrightness,
                            initialContrast = curContrast,
                            initialSaturation = curSaturation,
                            initialWarmth = curWarmth,
                            MinCardBg = opaquePhotoEditorBg,
                            MinBorder = MinBorder,
                            MinTextPrimary = MinTextPrimary,
                            MinTextSecondary = MinTextSecondary,
                            MinAccent = currentAccent,
                            onDismiss = { editorSourcePath = null },
                            onApply = { savedPath, b, c, s, w ->
                                saveColorGrade(b, c, s, w)
                                context.imageLoader.memoryCache?.clear()
                                context.imageLoader.diskCache?.clear()
                                onBgModeChange("Gallery")
                                onBgImageUriChange(savedPath)
                                editorSourcePath = null
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                
                if (bgMode != "Gradient") {
                    Text("Размытие", color = MinTextPrimary)
                    Slider(value = bgBlur, onValueChange = { onBgBlurChange(it) })
                }
                Text("Затемнение", color = MinTextPrimary)
                Slider(value = bgDim, onValueChange = { onBgDimChange(it) })

                if (bgMode == "Gallery" || bgMode == "Video") {
                    val cgContext = androidx.compose.ui.platform.LocalContext.current
                    val cgPrefs = remember { cgContext.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
                    var bVal by remember { mutableFloatStateOf(cgPrefs.getFloat("bgBrightness", 0f)) }
                    var cVal by remember { mutableFloatStateOf(cgPrefs.getFloat("bgContrast", 1f)) }
                    var sVal by remember { mutableFloatStateOf(cgPrefs.getFloat("bgSaturation", 1f)) }
                    var wVal by remember { mutableFloatStateOf(cgPrefs.getFloat("bgWarmth", 0f)) }
                    androidx.compose.runtime.DisposableEffect(cgPrefs) {
                        val l = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                            when (key) {
                                "bgBrightness" -> bVal = sp.getFloat("bgBrightness", 0f)
                                "bgContrast" -> cVal = sp.getFloat("bgContrast", 1f)
                                "bgSaturation" -> sVal = sp.getFloat("bgSaturation", 1f)
                                "bgWarmth" -> wVal = sp.getFloat("bgWarmth", 0f)
                            }
                        }
                        cgPrefs.registerOnSharedPreferenceChangeListener(l)
                        onDispose { cgPrefs.unregisterOnSharedPreferenceChangeListener(l) }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Цветокоррекция", color = MinTextPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    val presetSelectedFg = if (currentAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bgColorPresets.forEach { preset ->
                            val active = kotlin.math.abs(bVal - preset.brightness) < 0.02f &&
                                kotlin.math.abs(cVal - preset.contrast) < 0.03f &&
                                kotlin.math.abs(sVal - preset.saturation) < 0.03f &&
                                kotlin.math.abs(wVal - preset.warmth) < 0.03f
                            AppleOptionChip(
                                label = preset.name,
                                isSelected = active,
                                onClick = {
                                    cgPrefs.edit()
                                        .putFloat("bgBrightness", preset.brightness)
                                        .putFloat("bgContrast", preset.contrast)
                                        .putFloat("bgSaturation", preset.saturation)
                                        .putFloat("bgWarmth", preset.warmth)
                                        .apply()
                                },
                                isDarkTheme = isDarkTheme,
                                accentColor = currentAccent,
                                unselectedBg = Color.Transparent,
                                unselectedTextColor = MinTextPrimary,
                                selectedTextColor = presetSelectedFg,
                                borderColorOverride = MinBorder
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Яркость", color = MinTextPrimary)
                    Slider(value = bVal, valueRange = -0.35f..0.35f, onValueChange = {
                        bVal = it; cgPrefs.edit().putFloat("bgBrightness", it).apply()
                    })
                    Text("Контраст", color = MinTextPrimary)
                    Slider(value = cVal, valueRange = 0.5f..1.7f, onValueChange = {
                        cVal = it; cgPrefs.edit().putFloat("bgContrast", it).apply()
                    })
                    Text("Насыщенность", color = MinTextPrimary)
                    Slider(value = sVal, valueRange = 0f..1.8f, onValueChange = {
                        sVal = it; cgPrefs.edit().putFloat("bgSaturation", it).apply()
                    })
                    Text("Теплота", color = MinTextPrimary)
                    Slider(value = wVal, valueRange = -0.35f..0.35f, onValueChange = {
                        wVal = it; cgPrefs.edit().putFloat("bgWarmth", it).apply()
                    })
                }
            }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))
            val wContext = androidx.compose.ui.platform.LocalContext.current
            val wScope = androidx.compose.runtime.rememberCoroutineScope()
            val wPrefs = remember { wContext.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
            var widgetBgEnabled by remember { mutableStateOf(wPrefs.getBoolean("widgetBgEnabled", false)) }
            var widgetBgPath by remember { mutableStateOf(wPrefs.getString("widgetBgImagePath", null)) }
            var widgetBgDim by remember { mutableFloatStateOf(wPrefs.getFloat("widgetBgDim", 0.35f)) }
            var widgetEditorSource by remember { mutableStateOf<String?>(null) }

            val wBrightness = remember { wPrefs.getFloat("widgetBgBrightness", 0f) }
            val wContrast = remember { wPrefs.getFloat("widgetBgContrast", 1f) }
            val wSaturation = remember { wPrefs.getFloat("widgetBgSaturation", 1f) }
            val wWarmth = remember { wPrefs.getFloat("widgetBgWarmth", 0f) }

            val widgetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) {
                    wScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val origFile = java.io.File(wContext.filesDir, "widget_background_orig.png")
                            wContext.contentResolver.openInputStream(uri)?.use { input ->
                                origFile.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            }
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                widgetEditorSource = origFile.absolutePath
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                widgetEditorSource = uri.toString()
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Обои виджета", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(12.dp))

            val wChipFg = if (currentAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppleOptionChip(
                    label = "Как в теме",
                    isSelected = !widgetBgEnabled,
                    onClick = {
                        widgetBgEnabled = false
                        wPrefs.edit().putBoolean("widgetBgEnabled", false).putBoolean("widgetBgIsVideo", false).apply()
                        ScheduleWidgetProvider.updateAllWidgets(wContext)
                    },
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    unselectedBg = Color.Transparent,
                    unselectedTextColor = MinTextPrimary,
                    selectedTextColor = wChipFg,
                    borderColorOverride = MinBorder
                )
                AppleOptionChip(
                    label = "Фото",
                    isSelected = widgetBgEnabled,
                    onClick = {
                        val existingFile = widgetBgPath?.substringBefore("?")?.let { java.io.File(it) }
                        if (existingFile != null && existingFile.exists()) {
                            widgetBgEnabled = true
                            wPrefs.edit().putBoolean("widgetBgEnabled", true).putBoolean("widgetBgIsVideo", false).apply()
                            ScheduleWidgetProvider.updateAllWidgets(wContext)
                        } else {
                            widgetLauncher.launch("image/*")
                        }
                    },
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    unselectedBg = Color.Transparent,
                    unselectedTextColor = MinTextPrimary,
                    selectedTextColor = wChipFg,
                    borderColorOverride = MinBorder
                )
            }

            if (widgetBgEnabled) {
                Spacer(modifier = Modifier.height(14.dp))
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            AppHapticManager.playClick()
                            widgetLauncher.launch("image/*")
                        },
                        border = androidx.compose.foundation.BorderStroke(2.dp, MinTextPrimary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MinTextPrimary)
                    ) {
                        AutoResizedText("Выбрать фото", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    if (widgetBgPath != null) {
                        OutlinedButton(
                            onClick = {
                                AppHapticManager.playClick()
                                val origFile = java.io.File(wContext.filesDir, "widget_background_orig.png")
                                widgetEditorSource = if (origFile.exists()) origFile.absolutePath else widgetBgPath
                            },
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, currentAccent),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = currentAccent)
                        ) {
                            AutoResizedText("Обрезка и цветокор", fontSize = 14.sp, minFontSize = 10.sp, color = currentAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Затемнение виджета", color = MinTextPrimary)
                Slider(
                    value = widgetBgDim,
                    valueRange = 0f..0.85f,
                    onValueChange = {
                        widgetBgDim = it
                        wPrefs.edit().putFloat("widgetBgDim", it).apply()
                    },
                    onValueChangeFinished = {
                        ScheduleWidgetProvider.updateAllWidgets(wContext)
                    }
                )
            }

            widgetEditorSource?.let { safeWidgetSource ->
                val opaqueWidgetEditorBg = if (isDarkTheme) Color(0xFF14151C) else Color(0xFFF6F7FA)
                BgPhotoEditorDialog(
                    sourceUriOrPath = safeWidgetSource,
                    initialBrightness = wBrightness,
                    initialContrast = wContrast,
                    initialSaturation = wSaturation,
                    initialWarmth = wWarmth,
                    MinCardBg = opaqueWidgetEditorBg,
                    MinBorder = MinBorder,
                    MinTextPrimary = MinTextPrimary,
                    MinTextSecondary = MinTextSecondary,
                    MinAccent = currentAccent,
                    outputFileName = "widget_background.png",
                    bakeColorFilter = true,
                    previewAspectRatio = 1.15f,
                    dialogTitle = "Обои виджета",
                    onDismiss = { widgetEditorSource = null },
                    onApply = { savedPath, b, c, s, w ->
                        widgetBgPath = savedPath
                        widgetBgEnabled = true
                        wPrefs.edit()
                            .putBoolean("widgetBgEnabled", true)
                            .putString("widgetBgImagePath", savedPath)
                            .putFloat("widgetBgBrightness", b)
                            .putFloat("widgetBgContrast", c)
                            .putFloat("widgetBgSaturation", s)
                            .putFloat("widgetBgWarmth", w)
                            .apply()
                        ScheduleWidgetProvider.updateAllWidgets(wContext)
                        widgetEditorSource = null
                    }
                )
            }

            }
        }

        // ============================================================
        // 4. РАСПИСАНИЕ И ШРИФТ
        // ============================================================
        item(key = "cluster_schedule") {
            CustomizationClusterCard(
                title = "Расписание и текст",
                subtitle = "Размер шрифта и режим отображения пар",
                icon = Icons.Outlined.ViewAgenda,
                expanded = expandedClusters["schedule"] == true,
                onToggle = { expandedClusters["schedule"] = !(expandedClusters["schedule"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent
            ) {
            var draftTextScale by remember { mutableFloatStateOf(textSizeMultiplier) }
            LaunchedEffect(textSizeMultiplier) {
                draftTextScale = textSizeMultiplier
            }
            DisposableEffect(Unit) {
                onDispose {
                    val snapped = (kotlin.math.round(draftTextScale * 20f) / 20f).coerceIn(0.8f, 1.4f)
                    if (kotlin.math.abs(snapped - textSizeMultiplier) > 0.005f) {
                        displayPrefs.edit().putFloat("textSizeMultiplier", snapped).commit()
                        onTextSizeChange(snapped)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Размер текста",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    "${String.format(java.util.Locale.US, "%.2f", draftTextScale)}x",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = currentAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
            // Fixed-height live preview so dragging the slider NEVER shifts layout under your finger!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val relativeScale = (draftTextScale / textSizeMultiplier.coerceAtLeast(0.5f)).coerceIn(0.6f, 1.8f)
                Text(
                    text = "Пример текста расписания",
                    fontSize = (15f * relativeScale).sp,
                    color = MinTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Slider(
                value = draftTextScale,
                onValueChange = {
                    draftTextScale = it
                    livePreviewTextScale = it
                    showLivePreview("Размер текста", "${String.format(java.util.Locale.US, "%.2f", it)}x", "text")
                },
                onValueChangeFinished = {
                    val snapped = (kotlin.math.round(draftTextScale * 20f) / 20f).coerceIn(0.8f, 1.4f)
                    draftTextScale = snapped
                    livePreviewTextScale = snapped
                    displayPrefs.edit().putFloat("textSizeMultiplier", snapped).commit()
                    onTextSizeChange(snapped)
                    showLivePreview("Размер текста", "${String.format(java.util.Locale.US, "%.2f", snapped)}x", "text")
                },
                valueRange = 0.8f..1.4f,
                colors = SliderDefaults.colors(
                    thumbColor = currentAccent,
                    activeTrackColor = currentAccent,
                    inactiveTrackColor = MinBorder
                )
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MinBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Custom Font Picker for Entire App (Built-in + User .ttf / .otf files)
            val fontScope = rememberCoroutineScope()
            var isImportingFont by remember { mutableStateOf(false) }
            val activeFontId = CustomFontManager.activeFontId
            val importedCustomFonts = CustomFontManager.importedFonts

            val fontFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    isImportingFont = true
                    fontScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        val imported = CustomFontManager.importCustomFont(context, uri)
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            isImportingFont = false
                            if (imported != null) {
                                onFontChange(CustomFontManager.activeFontFamily)
                                android.widget.Toast.makeText(
                                    context,
                                    "Шрифт «${imported.displayName}» установлен",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "Выберите корректный файл шрифта (.ttf или .otf)",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
            }

            Text(
                "Шрифт всего приложения",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MinTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Применяется ко всем экранам, карточкам, диалогам и полям ввода",
                fontSize = 12.5.sp,
                color = MinTextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Live font preview card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MinTextPrimary.copy(alpha = 0.05f))
                    .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "Аа Бб Вв 0123456789",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinTextPrimary,
                        fontFamily = CustomFontManager.activeFontFamily
                    )
                    Text(
                        "10:05 · СЯП (ЛК) · 205-3 к.",
                        fontSize = 13.5.sp,
                        color = MinTextSecondary,
                        fontFamily = CustomFontManager.activeFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dropdown selector for all built-in + imported fonts
            var fontDropdownExpanded by remember { mutableStateOf(false) }
            val totalFontsCount = CustomFontManager.builtInOptions.size + importedCustomFonts.size
            val activeFontLabel = remember(activeFontId, importedCustomFonts) {
                CustomFontManager.getActiveFontLabel()
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MinTextPrimary.copy(alpha = 0.05f))
                        .border(
                            1.dp,
                            if (fontDropdownExpanded) currentAccent.copy(alpha = 0.6f) else MinBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            AppHapticManager.playClick()
                            fontDropdownExpanded = !fontDropdownExpanded
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "Выбранный шрифт ($totalFontsCount доступно)",
                            fontSize = 11.5.sp,
                            color = MinTextSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            activeFontLabel,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = currentAccent,
                            fontFamily = CustomFontManager.activeFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (fontDropdownExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MinTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                AnimatedVisibility(visible = fontDropdownExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MinTextPrimary.copy(alpha = 0.04f))
                            .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (importedCustomFonts.isNotEmpty()) {
                            Text(
                                "Мои загруженные (${importedCustomFonts.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MinTextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                            importedCustomFonts.forEach { entry ->
                                val isSel = activeFontId == entry.id
                                val entryFamily = remember(entry.filePath) {
                                    CustomFontManager.loadFontFamilyFromFile(entry.filePath) ?: CustomFontManager.activeFontFamily
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) currentAccent.copy(alpha = 0.14f) else Color.Transparent)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            val family = CustomFontManager.selectFont(context, entry.id)
                                            onFontChange(family)
                                            fontDropdownExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            entry.displayName,
                                            fontSize = 15.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) currentAccent else MinTextPrimary,
                                            fontFamily = entryFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "Аа Бб Вв 012345",
                                            fontSize = 12.sp,
                                            color = MinTextSecondary,
                                            fontFamily = entryFamily,
                                            maxLines = 1
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isSel) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = currentAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                AppHapticManager.playClick()
                                                CustomFontManager.deleteCustomFont(context, entry.id)
                                                onFontChange(CustomFontManager.activeFontFamily)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Удалить шрифт",
                                                tint = MinTextSecondary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = MinBorder.copy(alpha = 0.5f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        Text(
                            "Встроенные шрифты (${CustomFontManager.builtInOptions.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MinTextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                        CustomFontManager.builtInOptions.forEach { opt ->
                            val isSel = activeFontId == opt.id
                            val optFamily = remember(opt.id) { CustomFontManager.resolveFontFamily(opt.id) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) currentAccent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        val family = CustomFontManager.selectFont(context, opt.id)
                                        onFontChange(family)
                                        fontDropdownExpanded = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        opt.label,
                                        fontSize = 15.5.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) currentAccent else MinTextPrimary,
                                        fontFamily = optFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${opt.subtitle} · Аа Бб 123",
                                        fontSize = 12.sp,
                                        color = MinTextSecondary,
                                        fontFamily = optFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSel) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = currentAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Import custom .ttf / .otf button + Reset button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        AppHapticManager.playClick()
                        fontFileLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !isImportingFont,
                    modifier = Modifier.heightIn(min = 42.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = currentAccent,
                        contentColor = if (currentAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoResizedText(
                        if (isImportingFont) "Загрузка..." else "Загрузить свой (.ttf / .otf)",
                        fontSize = 13.5.sp,
                        minFontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                if (activeFontId != CustomFontManager.FONT_GOOGLE_SANS) {
                    OutlinedButton(
                        onClick = {
                            AppHapticManager.playClick()
                            val family = CustomFontManager.selectFont(context, CustomFontManager.FONT_GOOGLE_SANS)
                            onFontChange(family)
                        },
                        modifier = Modifier.heightIn(min = 42.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MinTextPrimary)
                    ) {
                        Text("Сбросить", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MinBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            var fullLessonDetailsEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("full_lesson_details_enabled", false))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Полное описание пары",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (fullLessonDetailsEnabled) "Показывать все поля без сокращения" else "Сокращать длинные поля троеточием",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = fullLessonDetailsEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        fullLessonDetailsEnabled = enabled
                        displayPrefs.edit().putBoolean("full_lesson_details_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            var inlineLessonProgressEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("inline_lesson_progress_enabled", false))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Табло прогресса пары",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (inlineLessonProgressEnabled) "Показывать под текущей идущей парой" else "Показывать только при нажатии на пару",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = inlineLessonProgressEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        inlineLessonProgressEnabled = enabled
                        displayPrefs.edit().putBoolean("inline_lesson_progress_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            var weeklyScrollScheduleEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("weekly_scroll_schedule_enabled", false))
            }
            var fullWeeklyScheduleEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("full_weekly_schedule_enabled", false))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Расписание по неделям",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (weeklyScrollScheduleEnabled) "Прокрутка недель и дней подряд без воскресений" else "Показ только выбранного дня",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = weeklyScrollScheduleEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        weeklyScrollScheduleEnabled = enabled
                        if (enabled) {
                            fullWeeklyScheduleEnabled = false
                            displayPrefs.edit()
                                .putBoolean("weekly_scroll_schedule_enabled", true)
                                .putBoolean("full_weekly_schedule_enabled", false)
                                .apply()
                        } else {
                            displayPrefs.edit()
                                .putBoolean("weekly_scroll_schedule_enabled", false)
                                .apply()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Полное расписание",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (fullWeeklyScheduleEnabled) "Все 4 недели подряд с 1-й недели" else "Показывать полное расписание на 4 недели",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = fullWeeklyScheduleEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        fullWeeklyScheduleEnabled = enabled
                        if (enabled) {
                            weeklyScrollScheduleEnabled = false
                            displayPrefs.edit()
                                .putBoolean("full_weekly_schedule_enabled", true)
                                .putBoolean("weekly_scroll_schedule_enabled", false)
                                .apply()
                        } else {
                            displayPrefs.edit()
                                .putBoolean("full_weekly_schedule_enabled", false)
                                .apply()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }

            var hideEndedLessonsEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("hide_ended_lessons_enabled", false))
            }
            var showResetEndedLessonsDialog by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Не показывать завершённые занятия",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (hideEndedLessonsEnabled) "Завершённые пары скрываются из расписания" else "Показывать тусклее с подписью «Занятия закончены»",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = hideEndedLessonsEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        hideEndedLessonsEnabled = enabled
                        displayPrefs.edit().putBoolean("hide_ended_lessons_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    AppHapticManager.playClick()
                    showResetEndedLessonsDialog = true
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
            ) {
                AutoResizedText("Вернуть все занятия", fontSize = 15.sp, minFontSize = 11.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            if (showResetEndedLessonsDialog) {
                val confirmBg = if (MinTextPrimary.luminance() > 0.5f) AppleTokens.Tile2 else AppleTokens.CanvasWhite
                Dialog(onDismissRequest = { showResetEndedLessonsDialog = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(confirmBg)
                            .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Вернуть все занятия?",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MinTextPrimary
                            )
                            Text(
                                text = "Отметка о завершении будет снята со всех занятий во всех расписаниях.",
                                fontSize = 14.sp,
                                color = MinTextSecondary,
                                lineHeight = 19.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MinTextPrimary.copy(alpha = 0.08f))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        showResetEndedLessonsDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AutoResizedText("Нет", color = MinTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, minFontSize = 11.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(currentAccent)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        context.getSharedPreferences("schedule_prefs", android.content.Context.MODE_PRIVATE)
                                            .edit()
                                            .putString(PREF_ENDED_LESSON_RULES, "[]")
                                            .apply()
                                        showResetEndedLessonsDialog = false
                                        android.widget.Toast.makeText(
                                            context,
                                            "Все занятия возвращены в исходное состояние",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AutoResizedText(
                                    text = "Да",
                                    color = if (currentAccent.luminance() > 0.65f) Color(0xFF1D1D1F) else Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    minFontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MinBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            val imgCacheScope = rememberCoroutineScope()
            var imageCacheSize by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                val bytes = withContext(Dispatchers.IO) { TeacherAvatarCache.getCacheSizeBytes(context) }
                imageCacheSize = formatImageCacheSize(bytes)
            }
            Text(
                "Кэш картинок",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MinTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = imageCacheSize?.let { "Нажмите, чтобы очистить кэш картинок ($it)" }
                    ?: "Нажмите, чтобы очистить кэш картинок",
                fontSize = 13.sp,
                color = MinTextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    AppHapticManager.playClick()
                    imgCacheScope.launch {
                        val remainingBytes = withContext(Dispatchers.IO) {
                            TeacherAvatarCache.clearCache(context)
                            TeacherAvatarCache.getCacheSizeBytes(context)
                        }
                        imageCacheSize = formatImageCacheSize(remainingBytes)
                        android.widget.Toast.makeText(
                            context,
                            "Очистка завершена",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
            ) {
                AutoResizedText("Очистить кэш картинок", fontSize = 15.sp, minFontSize = 11.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            }
        }

        // ============================================================
        // 4.5. КАРТОЧКИ ПАР (ПУЗЫРИ M3: ПРОЗРАЧНОСТЬ, НАДПИСИ, ЦВЕТА, МАКЕТ)
        // ============================================================
        item(key = "cluster_lesson_cards") {
            CustomizationClusterCard(
                title = "Карточки пар",
                subtitle = bubbleCardSubtitle,
                icon = Icons.Outlined.Style,
                expanded = expandedClusters["lesson_cards"] == true,
                onToggle = { expandedClusters["lesson_cards"] = !(expandedClusters["lesson_cards"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent,
                badgeText = bubbleCardBadge
            ) {
                // 1. Master toggle for M3 Bubble Cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            "Стиль пузырей M3",
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary
                        )
                        Text(
                            if (bubbleCardConfig.enabled) "Цветной фон по типу пары, паттерн и полоса прогресса"
                            else "Сейчас используется классическая карточка",
                            fontSize = 12.5.sp,
                            color = MinTextSecondary
                        )
                    }
                    Switch(
                        checked = bubbleCardConfig.enabled,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            BubbleCardPrefs.setEnabled(displayPrefs, enabled)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Стиль пузырей M3", if (enabled) "Вкл" else "Выкл", "bubble")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                // 1.5. Sync Bubble Card Style to Home Screen Widget
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            "Стиль пузырей на виджете",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MinTextPrimary
                        )
                        Text(
                            if (widgetBubbleSyncEnabled) "Виджет повторяет цвета, градиент, закругления и макет пузырей"
                            else "На виджете остаётся обычный текстовый список",
                            fontSize = 12.sp,
                            color = MinTextSecondary
                        )
                    }
                    Switch(
                        checked = widgetBubbleSyncEnabled,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            widgetBubbleSyncEnabled = enabled
                            displayPrefs.edit().putBoolean("widget_bubble_cards_enabled", enabled).apply()
                            showLivePreview("Виджет: пузыри", if (enabled) "Синхронизированы" else "Обычный вид", "bubble")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 2. Live Interactive Preview (with patterned backdrop so transparency is clearly visible)
                val previewSampleLesson = remember(previewBubbleLessonType) {
                    Lesson(
                        startTime = "10:05",
                        endTime = "11:30",
                        title = previewBubbleLessonType.sampleSubject,
                        details = "",
                        isActive = true,
                        progress = 0.58f,
                        lessonType = previewBubbleLessonType.sampleType,
                        teacherName = previewBubbleLessonType.sampleTeacher,
                        teacherFullName = previewBubbleLessonType.sampleTeacher,
                        auditory = previewBubbleLessonType.sampleAuditory
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isDarkTheme) Color(0xFF0E1118) else Color(0xFFE7ECF4))
                        .drawBehind {
                            // Subtle geometric backdrop dots so transparency changes are immediately visible
                            val dotColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
                            val step = 16.dp.toPx()
                            var y = step * 0.5f
                            while (y < size.height) {
                                var x = step * 0.5f
                                while (x < size.width) {
                                    drawCircle(color = dotColor, radius = 2.dp.toPx(), center = Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }
                        .border(1.dp, MinBorder, RoundedCornerShape(22.dp))
                        .padding(10.dp)
                ) {
                    MaterialKitBubbleLessonCard(
                        lesson = previewSampleLesson,
                        minAccent = currentAccent,
                        isDarkTheme = isDarkTheme,
                        currentTimeMillis = 0L,
                        hasNotes = false,
                        notePreview = null,
                        config = bubbleCardConfig.copy(enabled = true),
                        onClick = {
                            val entries = BubbleLessonType.entries
                            val nextIdx = (entries.indexOf(previewBubbleLessonType) + 1) % entries.size
                            previewBubbleLessonType = entries[nextIdx]
                        }
                    )
                }
                Text(
                    "Нажмите на превью, чтобы переключить тип пары (${previewBubbleLessonType.title})",
                    fontSize = 11.5.sp,
                    color = MinTextSecondary,
                    modifier = Modifier.padding(top = 5.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 3. Layout selector: Centered ("Как сейчас") vs Classic ("Дефолтное") vs Compact ("Компакт")
                Text(
                    "Расположение на карточке",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary
                )
                Text(
                    when (bubbleCardConfig.layout) {
                        BubbleCardLayout.CLASSIC -> "Классическое расположение (время слева, тип, предмет с преподавателем, аудитория справа) с фоном пузыря"
                        BubbleCardLayout.COMPACT -> "Компактная строка: интервал времени, предмет и аудитория"
                        BubbleCardLayout.CENTERED -> "Время по краям, сокращённый предмет и аудитория по центру"
                    },
                    fontSize = 12.5.sp,
                    color = MinTextSecondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
                MaterialKitSegmentedButtonGroup(
                    items = BubbleCardLayout.entries.map { it.label },
                    selectedIndex = BubbleCardLayout.entries.indexOf(bubbleCardConfig.layout).coerceAtLeast(0),
                    onSelectIndex = { idx ->
                        val chosen = BubbleCardLayout.entries[idx]
                        BubbleCardPrefs.setLayout(displayPrefs, chosen)
                        bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                        showLivePreview("Расположение", chosen.label, "bubble")
                    },
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    containerColor = MinTextPrimary.copy(alpha = 0.06f),
                    borderColor = MinBorder,
                    showCheckmark = false
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 4. Shape, Fill Style, Opacity, Vividness, Border & Padding
                Text(
                    "Форма и фон пузыря",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text("Стиль заливки", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                MaterialKitSegmentedButtonGroup(
                    items = BubbleBgStyle.entries.map { it.label },
                    selectedIndex = BubbleBgStyle.entries.indexOf(bubbleCardConfig.bgStyle).coerceAtLeast(0),
                    onSelectIndex = { idx ->
                        val chosen = BubbleBgStyle.entries[idx]
                        BubbleCardPrefs.setBgStyle(displayPrefs, chosen)
                        bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                        showLivePreview("Стиль заливки", chosen.label, "bubble")
                    },
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    containerColor = MinTextPrimary.copy(alpha = 0.06f),
                    borderColor = MinBorder,
                    showCheckmark = false
                )

                if (bubbleCardConfig.bgStyle == BubbleBgStyle.GRADIENT) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Интенсивность градиента", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                        Text("${(bubbleCardConfig.gradientIntensity * 100).toInt()}%", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    MaterialKitSlider(
                        value = bubbleCardConfig.gradientIntensity,
                        onValueChange = { nextIntensity ->
                            bubbleCardConfig = bubbleCardConfig.copy(gradientIntensity = nextIntensity)
                            BubbleCardPrefs.setGradientIntensity(displayPrefs, nextIntensity)
                            showLivePreview("Интенсивность градиента", "${(nextIntensity * 100).toInt()}%", "bubble")
                        },
                        valueRange = 0.10f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Закругление углов", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    Text("${bubbleCardConfig.cornerRadiusDp} dp", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                }
                Spacer(modifier = Modifier.height(2.dp))
                MaterialKitSlider(
                    value = bubbleCardConfig.cornerRadiusDp.toFloat(),
                    onValueChange = { raw ->
                        val nextCorner = kotlin.math.round(raw).toInt().coerceIn(8, 36)
                        if (nextCorner != bubbleCardConfig.cornerRadiusDp) {
                            bubbleCardConfig = bubbleCardConfig.copy(cornerRadiusDp = nextCorner)
                            BubbleCardPrefs.setCornerRadius(displayPrefs, nextCorner)
                        }
                        showLivePreview("Закругление углов", "$nextCorner dp", "bubble")
                    },
                    valueRange = 8f..36f,
                    colors = SliderDefaults.colors(
                        thumbColor = currentAccent,
                        activeTrackColor = currentAccent,
                        inactiveTrackColor = MinBorder
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Непрозрачность фона", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    Text("${(bubbleCardConfig.bgAlpha * 100).toInt()}%", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                }
                Spacer(modifier = Modifier.height(2.dp))
                MaterialKitSlider(
                    value = bubbleCardConfig.bgAlpha,
                    onValueChange = { nextAlpha ->
                        bubbleCardConfig = bubbleCardConfig.copy(bgAlpha = nextAlpha)
                        BubbleCardPrefs.setBgAlpha(displayPrefs, nextAlpha)
                        showLivePreview("Непрозрачность фона", "${(nextAlpha * 100).toInt()}%", "bubble")
                    },
                    valueRange = 0.10f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = currentAccent,
                        activeTrackColor = currentAccent,
                        inactiveTrackColor = MinBorder
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Насыщенность цвета", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    Text("${(bubbleCardConfig.colorVividness * 100).toInt()}%", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                }
                Spacer(modifier = Modifier.height(2.dp))
                MaterialKitSlider(
                    value = bubbleCardConfig.colorVividness,
                    onValueChange = { v ->
                        bubbleCardConfig = bubbleCardConfig.copy(colorVividness = v)
                        BubbleCardPrefs.setColorVividness(displayPrefs, v)
                        showLivePreview("Насыщенность цвета", "${(v * 100).toInt()}%", "bubble")
                    },
                    valueRange = 0.5f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = currentAccent,
                        activeTrackColor = currentAccent,
                        inactiveTrackColor = MinBorder
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Толщина обводки", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    Text(
                        if (bubbleCardConfig.borderWidthDp <= 0.05f) "Выкл"
                        else String.format("%.1f dp", bubbleCardConfig.borderWidthDp),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = currentAccent
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                MaterialKitSlider(
                    value = bubbleCardConfig.borderWidthDp,
                    onValueChange = { raw ->
                        val snapped = (kotlin.math.round(raw * 2f) / 2f).coerceIn(0f, 3.0f)
                        if (kotlin.math.abs(snapped - bubbleCardConfig.borderWidthDp) > 0.01f) {
                            bubbleCardConfig = bubbleCardConfig.copy(borderWidthDp = snapped)
                            BubbleCardPrefs.setBorderWidth(displayPrefs, snapped)
                        }
                        showLivePreview("Толщина обводки", if (snapped <= 0.05f) "Выкл" else String.format("%.1f dp", snapped), "bubble")
                    },
                    valueRange = 0f..3.0f,
                    steps = 5,
                    colors = SliderDefaults.colors(
                        thumbColor = currentAccent,
                        activeTrackColor = currentAccent,
                        inactiveTrackColor = MinBorder
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text("Внутренние отступы (высота)", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                MaterialKitSegmentedButtonGroup(
                    items = BubblePaddingPreset.entries.map { it.label },
                    selectedIndex = BubblePaddingPreset.entries.indexOf(bubbleCardConfig.paddingPreset).coerceAtLeast(0),
                    onSelectIndex = { idx ->
                        val chosen = BubblePaddingPreset.entries[idx]
                        BubbleCardPrefs.setPaddingPreset(displayPrefs, chosen)
                        bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                        showLivePreview("Отступы", chosen.label, "bubble")
                    },
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    containerColor = MinTextPrimary.copy(alpha = 0.06f),
                    borderColor = MinBorder,
                    showCheckmark = false
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 5. Background Type Label Pattern Controls
                Text(
                    "Надписи типа предмета на фоне",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Количество надписей", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    Text(
                        BubbleCardPrefs.densityLabel(bubbleCardConfig.patternDensity),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = currentAccent
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                MaterialKitSlider(
                    value = bubbleCardConfig.patternDensity.toFloat(),
                    onValueChange = { raw ->
                        val nextDensity = kotlin.math.round(raw).toInt().coerceIn(0, 5)
                        if (nextDensity != bubbleCardConfig.patternDensity) {
                            bubbleCardConfig = bubbleCardConfig.copy(patternDensity = nextDensity)
                            BubbleCardPrefs.setPatternDensity(displayPrefs, nextDensity)
                        }
                        showLivePreview("Количество надписей", BubbleCardPrefs.densityLabel(nextDensity), "bubble")
                    },
                    valueRange = 0f..5f,
                    steps = 4,
                    colors = SliderDefaults.colors(
                        thumbColor = currentAccent,
                        activeTrackColor = currentAccent,
                        inactiveTrackColor = MinBorder
                    )
                )

                if (bubbleCardConfig.patternDensity > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Яркость надписей", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                        Text("${(bubbleCardConfig.patternAlpha * 100).toInt()}%", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    MaterialKitSlider(
                        value = bubbleCardConfig.patternAlpha,
                        onValueChange = { nextA ->
                            bubbleCardConfig = bubbleCardConfig.copy(patternAlpha = nextA)
                            BubbleCardPrefs.setPatternAlpha(displayPrefs, nextA)
                            showLivePreview("Яркость надписей", "${(nextA * 100).toInt()}%", "bubble")
                        },
                        valueRange = 0.04f..0.40f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Размер надписей", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                        Text("${bubbleCardConfig.patternSizeSp.toInt()} sp", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    MaterialKitSlider(
                        value = bubbleCardConfig.patternSizeSp,
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw).coerceIn(8f, 20f)
                            if (kotlin.math.abs(snapped - bubbleCardConfig.patternSizeSp) > 0.1f) {
                                bubbleCardConfig = bubbleCardConfig.copy(patternSizeSp = snapped)
                                BubbleCardPrefs.setPatternSize(displayPrefs, snapped)
                            }
                            showLivePreview("Размер надписей", "${snapped.toInt()} sp", "bubble")
                        },
                        valueRange = 8f..20f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Угол наклона", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                        Text("${bubbleCardConfig.patternAngleDeg.toInt()}°", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    MaterialKitSlider(
                        value = bubbleCardConfig.patternAngleDeg,
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw).coerceIn(-45f, 45f)
                            if (kotlin.math.abs(snapped - bubbleCardConfig.patternAngleDeg) > 0.5f) {
                                bubbleCardConfig = bubbleCardConfig.copy(patternAngleDeg = snapped)
                                BubbleCardPrefs.setPatternAngle(displayPrefs, snapped)
                            }
                            showLivePreview("Угол наклона", "${snapped.toInt()}°", "bubble")
                        },
                        valueRange = -45f..45f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 6. Progress Bar Controls
                Text(
                    "Полоса прогресса пары",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text("Отображение полосы", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                MaterialKitSegmentedButtonGroup(
                    items = BubbleProgressMode.entries.map { it.label },
                    selectedIndex = BubbleProgressMode.entries.indexOf(bubbleCardConfig.progressMode).coerceAtLeast(0),
                    onSelectIndex = { idx ->
                        val chosen = BubbleProgressMode.entries[idx]
                        BubbleCardPrefs.setProgressMode(displayPrefs, chosen)
                        bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                        showLivePreview("Полоса прогресса", chosen.label, "bubble")
                    },
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    containerColor = MinTextPrimary.copy(alpha = 0.06f),
                    borderColor = MinBorder,
                    showCheckmark = false
                )

                if (bubbleCardConfig.progressMode != BubbleProgressMode.OFF) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Стиль полосы", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    MaterialKitSegmentedButtonGroup(
                        items = BubbleProgressStyle.entries.map { it.label },
                        selectedIndex = BubbleProgressStyle.entries.indexOf(bubbleCardConfig.progressStyle).coerceAtLeast(0),
                        onSelectIndex = { idx ->
                            val chosen = BubbleProgressStyle.entries[idx]
                            BubbleCardPrefs.setProgressStyle(displayPrefs, chosen)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Стиль полосы", chosen.label, "bubble")
                        },
                        isDarkTheme = isDarkTheme,
                        accentColor = currentAccent,
                        containerColor = MinTextPrimary.copy(alpha = 0.06f),
                        borderColor = MinBorder,
                        showCheckmark = false
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Толщина полосы", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                        Text("${bubbleCardConfig.progressHeightDp.toInt()} dp", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    MaterialKitSlider(
                        value = bubbleCardConfig.progressHeightDp,
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw).coerceIn(3f, 12f)
                            if (kotlin.math.abs(snapped - bubbleCardConfig.progressHeightDp) > 0.1f) {
                                bubbleCardConfig = bubbleCardConfig.copy(progressHeightDp = snapped)
                                BubbleCardPrefs.setProgressHeight(displayPrefs, snapped)
                            }
                            showLivePreview("Толщина полосы", "${snapped.toInt()} dp", "bubble")
                        },
                        valueRange = 3f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 7. Card Element Visibility Toggles
                Text(
                    "Элементы на карточке",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Преподаватель", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                    Switch(
                        checked = bubbleCardConfig.effectiveShowTeacher,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            BubbleCardPrefs.setShowTeacherOverride(displayPrefs, if (enabled) 1 else 2)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Преподаватель", if (enabled) "Показан" else "Скрыт", "bubble")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Аудитория", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                    Switch(
                        checked = bubbleCardConfig.showAuditory,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            BubbleCardPrefs.setShowAuditory(displayPrefs, enabled)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Аудитория", if (enabled) "Показана" else "Скрыта", "bubble")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Подгруппа в названии", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                    Switch(
                        checked = bubbleCardConfig.showSubgroup,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            BubbleCardPrefs.setShowSubgroup(displayPrefs, enabled)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Подгруппа", if (enabled) "Показана" else "Скрыта", "bubble")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Статус «Идёт сейчас»", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                    Switch(
                        checked = bubbleCardConfig.showLiveStatus,
                        onCheckedChange = { enabled ->
                            AppHapticManager.playClick()
                            BubbleCardPrefs.setShowLiveStatus(displayPrefs, enabled)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Статус «Идёт сейчас»", if (enabled) "Вкл" else "Выкл", "bubble")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = currentAccent,
                            checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                            checkedBorderColor = currentAccent,
                            uncheckedThumbColor = MinTextSecondary,
                            uncheckedTrackColor = MinBg,
                            uncheckedBorderColor = MinBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 8. Custom Colors per Lesson Type (2 rows x 3 chips)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "Цвета типов предмета",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary
                        )
                        Text(
                            "Нажмите на тип, чтобы выбрать свой цвет",
                            fontSize = 12.sp,
                            color = MinTextSecondary
                        )
                    }
                    if (bubbleCardConfig.typeColors.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MinTextPrimary.copy(alpha = 0.06f))
                                .border(1.dp, MinBorder, CircleShape)
                                .clickable {
                                    AppHapticManager.playClick()
                                    BubbleCardPrefs.resetColors(displayPrefs)
                                    bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                                    showLivePreview("Цвета типов", "По умолчанию", "bubble")
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                "Сбросить цвета",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MinTextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                val typeRows = remember { BubbleLessonType.entries.chunked(3) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    typeRows.forEach { rowTypes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowTypes.forEach { lessonType ->
                                val customArgb = bubbleCardConfig.typeColors[lessonType]
                                val swatchColor = customArgb?.let { Color(it) }
                                    ?: BubbleCardPrefs.defaultAccentColor(lessonType, isDarkTheme)
                                val isPreviewed = previewBubbleLessonType == lessonType
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isPreviewed) swatchColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                                            else MinTextPrimary.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            width = if (isPreviewed || customArgb != null) 1.5.dp else 1.dp,
                                            color = if (isPreviewed) swatchColor else if (customArgb != null) swatchColor.copy(alpha = 0.55f) else MinBorder,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            AppHapticManager.playClick()
                                            previewBubbleLessonType = lessonType
                                            editingBubbleLessonType = lessonType
                                        }
                                        .padding(horizontal = 9.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        AutoResizedText(
                                            text = lessonType.badge,
                                            fontSize = 13.sp,
                                            minFontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MinTextPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (customArgb != null) "свой" else lessonType.title,
                                            fontSize = 10.5.sp,
                                            color = MinTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (bubbleCardConfig.hasCustomVisuals) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            AppHapticManager.playClick()
                            BubbleCardPrefs.resetVisuals(displayPrefs)
                            bubbleCardConfig = BubbleCardPrefs.read(displayPrefs)
                            showLivePreview("Настройки карточек", "Сброшены", "bubble")
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MinTextPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Сбросить настройки карточек", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ============================================================
        // 5. УВЕДОМЛЕНИЯ И LIVE ACTIVITY
        // ============================================================
        item(key = "cluster_notifications") {
            CustomizationClusterCard(
                title = "Уведомления и Live Activity",
                subtitle = "Пара в шторке, изменения, физкультура, события",
                icon = Icons.Outlined.Notifications,
                expanded = expandedClusters["notifications"] == true,
                onToggle = { expandedClusters["notifications"] = !(expandedClusters["notifications"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent
            ) {
            var schedChangeEnabled by remember { mutableStateOf(ScheduleChangeWatcher.isEnabled(context)) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Изменения в расписании",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (schedChangeEnabled) "Пуш при переносе пары, аудитории или объявлении" else "Фоновая проверка изменений отключена",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = schedChangeEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        schedChangeEnabled = enabled
                        ScheduleChangeWatcher.setEnabled(context, enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MinBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(14.dp))
            var liveNotifEnabled by remember { mutableStateOf(LiveClassNotificationManager.isEnabled(context)) }
            var liveShowProgress by remember { mutableStateOf(LiveClassNotificationManager.isShowProgress(context)) }
            var liveShowBreaks by remember { mutableStateOf(LiveClassNotificationManager.isShowBreaks(context)) }
            var liveShowNext by remember { mutableStateOf(LiveClassNotificationManager.isShowNextLesson(context)) }

            Text("Live Activity (Пара в шторке)", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Показывать пару в шторке",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (liveNotifEnabled) "Уведомление активно во время занятий" else "Уведомление отключено",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = liveNotifEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        liveNotifEnabled = enabled
                        LiveClassNotificationManager.setEnabled(context, enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }

            if (liveNotifEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MinTextPrimary.copy(alpha = 0.05f))
                        .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    // 1. Прогресс-бар пары
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Шкала прогресса",
                            fontSize = 15.sp,
                            color = MinTextPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(
                            checked = liveShowProgress,
                            onCheckedChange = {
                                AppHapticManager.playClick()
                                liveShowProgress = it
                                LiveClassNotificationManager.setShowProgress(context, it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = currentAccent,
                                checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                                checkedBorderColor = currentAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }

                    // 2. Статус перемены
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Таймер перемены",
                            fontSize = 15.sp,
                            color = MinTextPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(
                            checked = liveShowBreaks,
                            onCheckedChange = {
                                AppHapticManager.playClick()
                                liveShowBreaks = it
                                LiveClassNotificationManager.setShowBreaks(context, it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = currentAccent,
                                checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                                checkedBorderColor = currentAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }

                    // 3. Следующий кабинет / предмет
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Следующий кабинет",
                            fontSize = 15.sp,
                            color = MinTextPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(
                            checked = liveShowNext,
                            onCheckedChange = {
                                AppHapticManager.playClick()
                                liveShowNext = it
                                LiveClassNotificationManager.setShowNextLesson(context, it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = currentAccent,
                                checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                                checkedBorderColor = currentAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }
                }
            }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))
            var sportNotifEnabled by remember { mutableStateOf(SportReminderScheduler.isEnabled(context)) }
            val (savedSportH, savedSportM) = remember { SportReminderScheduler.getReminderTime(context) }
            var sportHour by remember { mutableIntStateOf(savedSportH) }
            var sportMinute by remember { mutableIntStateOf(savedSportM) }

            Text("Напоминание о физкультуре", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Уведомление взять форму",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (sportNotifEnabled) "Присылать до выхода на пары" else "Уведомление отключено",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = sportNotifEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        sportNotifEnabled = enabled
                        SportReminderScheduler.setEnabled(context, enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }

            if (sportNotifEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MinTextPrimary.copy(alpha = 0.05f))
                        .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Время напоминания", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Кнопка -15 мин
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MinBg)
                                .border(1.dp, MinBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    AppHapticManager.playClick()
                                    var totalM = sportHour * 60 + sportMinute - 15
                                    if (totalM < 5 * 60) totalM = 5 * 60 // минимум 5:00 утра
                                    sportHour = totalM / 60
                                    sportMinute = totalM % 60
                                    SportReminderScheduler.setReminderTime(context, sportHour, sportMinute)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-", color = MinTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        // Текущее время
                        Box(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .padding(horizontal = 10.dp)
                                .background(MinBg)
                                .border(1.dp, currentAccent, RoundedCornerShape(8.dp))
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val timeStr = "%02d:%02d".format(sportHour, sportMinute)
                            Text(timeStr, color = MinTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                        }

                        // Кнопка +15 мин
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MinBg)
                                .border(1.dp, MinBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    AppHapticManager.playClick()
                                    var totalM = sportHour * 60 + sportMinute + 15
                                    if (totalM > 14 * 60) totalM = 14 * 60 // максимум 14:00
                                    sportHour = totalM / 60
                                    sportMinute = totalM % 60
                                    SportReminderScheduler.setReminderTime(context, sportHour, sportMinute)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = MinTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }


                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))
            val reminderContext = androidx.compose.ui.platform.LocalContext.current
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            val reminderPrefs = remember { reminderContext.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
            var selectedTiming by remember {
                mutableStateOf(reminderPrefs.getString("event_reminder_timing", "15_min_before") ?: "15_min_before")
            }
            var customHours by remember {
                mutableIntStateOf(reminderPrefs.getInt("custom_reminder_hours", 3))
            }
            val timingOptions = listOf(
                "15_min_before" to "За 15 мин",
                "1_hour_before" to "За 1 час",
                "2_hours_before" to "За 2 часа",
                "1_day_before_18" to "За 1 день",
                "custom_hours" to "Свой вариант"
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text("Напоминания о событиях", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(12.dp))
            
            // Carousel of options
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                timingOptions.forEach { (key, label) ->
                    val isSelected = key == selectedTiming
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Transparent)
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MinTextPrimary else MinBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                AppHapticManager.playClick()
                                selectedTiming = key
                                reminderPrefs.edit().putString("event_reminder_timing", key).apply()
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoResizedText(
                            label,
                            fontSize = 15.sp,
                            minFontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MinTextPrimary else MinTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            if (selectedTiming == "custom_hours") {
                Spacer(modifier = Modifier.height(12.dp))
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Уведомить за (часов):",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MinBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    if (customHours > 1) {
                                        AppHapticManager.playClick()
                                        customHours--
                                        reminderPrefs.edit().putInt("custom_reminder_hours", customHours).apply()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-", color = MinTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }

                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .padding(horizontal = 12.dp)
                                .border(1.dp, MinTextPrimary, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$customHours ч.", color = MinTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MinBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    if (customHours < 72) {
                                        AppHapticManager.playClick()
                                        customHours++
                                        reminderPrefs.edit().putInt("custom_reminder_hours", customHours).apply()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = MinTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(14.dp))
            
            // Test notification button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Transparent)
                    .border(1.dp, MinTextPrimary, RoundedCornerShape(14.dp))
                    .clickable {
                        AppHapticManager.playClick()
                        val textMsg = if (selectedTiming == "custom_hours") "Напоминание сработает за $customHours ч. до события!" else "Напоминание сработает за выбранное время!"
                        val testIntent = android.content.Intent(reminderContext, NoteReminderReceiver::class.java).apply {
                            putExtra("SUBJECT", "Тестовое событие")
                            putExtra("TEXT", textMsg)
                            putExtra("IS_EVENT", true)
                        }
                        reminderContext.sendBroadcast(testIntent)
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = MinTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Проверить уведомление",
                        color = MinTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            }
        }

        // ============================================================
        // 6. НАВИГАЦИЯ И ОТКЛИК
        // ============================================================
        item(key = "cluster_navigation") {
            CustomizationClusterCard(
                title = "Навигация и отклик",
                subtitle = navSubtitle,
                icon = Icons.Outlined.TouchApp,
                expanded = expandedClusters["navigation"] == true,
                onToggle = { expandedClusters["navigation"] = !(expandedClusters["navigation"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent
            ) {
            Text("Переключение между окнами", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(12.dp))

            var navGuideMode by remember { mutableStateOf<NavigationMode?>(null) }

            val navModes = listOf(
                NavigationMode.Buttons to "Кнопки",
                NavigationMode.Swipe to "Свайп",
                NavigationMode.Hold to "Зажатие"
            )

            val scrollNavModes = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.30f
            Row(
                modifier = if (scrollNavModes) {
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxWidth()
                },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navModes.forEach { (mode, label) ->
                    val isSelected = navMode == mode
                    Box(
                        modifier = (if (scrollNavModes) {
                            Modifier.widthIn(min = 96.dp)
                        } else {
                            Modifier.weight(1f)
                        })
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) MinTextPrimary.copy(alpha = 0.12f) else Color.Transparent)
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MinTextPrimary else MinBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                AppHapticManager.playClick()
                                val wasDifferent = navMode != mode
                                onNavModeChange(mode)
                                if (mode != NavigationMode.Buttons && (wasDifferent || navGuideMode == null)) {
                                    navGuideMode = mode
                                }
                            }
                            .padding(horizontal = if (scrollNavModes) 14.dp else 6.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoResizedText(
                            label,
                            fontSize = 15.sp,
                            minFontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MinTextPrimary else MinTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            val modeDescription = when (navMode) {
                NavigationMode.Hold -> "Зажатием пальца: удержание для вызова кругового меню"
                NavigationMode.Swipe -> "Свайпом влево и вправо: перелистывание экранов жестом"
                NavigationMode.Buttons -> "Кнопками: 4 кнопки навигации внизу экрана (по умолчанию)"
            }
            Text(
                text = modeDescription,
                fontSize = 14.sp,
                color = MinTextSecondary,
                lineHeight = 1.28.em
            )

            if (navMode != NavigationMode.Buttons) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(currentAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f))
                        .border(1.dp, currentAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable {
                            AppHapticManager.playClick()
                            navGuideMode = navMode
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayCircleOutline,
                        contentDescription = null,
                        tint = currentAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Видеогид: как пользоваться",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = currentAccent
                    )
                }
            }

            navGuideMode?.let { guideMode ->
                NavModeVideoGuideDialog(
                    mode = guideMode,
                    isDarkTheme = isDarkTheme,
                    accentColor = currentAccent,
                    onDismiss = { navGuideMode = null }
                )
            }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // Drag-and-drop Tab Ordering & Home Screen Picker
                var orderedTabsState by remember {
                    mutableStateOf(parseAppTabOrder(displayPrefs.getString("nav_tab_order", "schedule,marks,notes,profile")))
                }
                var homeTabIdState by remember {
                    mutableStateOf(displayPrefs.getString("home_tab_id", "schedule") ?: "schedule")
                }
                var draggingTabId by remember { mutableStateOf<String?>(null) }
                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                val latestOrderedTabs by rememberUpdatedState(orderedTabsState)
                val tabRowScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.55f)
                val rowHeightDp = (52f * tabRowScale).dp
                val rowGapDp = 8.dp
                val rowStepPx = with(androidx.compose.ui.platform.LocalDensity.current) { (rowHeightDp + rowGapDp).toPx() }
                val handleZonePx = with(androidx.compose.ui.platform.LocalDensity.current) { 80.dp.toPx() }

                fun saveTabOrder(list: List<AppTab>) {
                    orderedTabsState = list
                    displayPrefs.edit().putString("nav_tab_order", list.joinToString(",") { it.id }).apply()
                }

                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Порядок экранов и дом",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextSecondary,
                        modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp)
                    )
                    Text(
                        "Сброс",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = currentAccent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                AppHapticManager.playClick()
                                saveTabOrder(listOf(AppTab.Schedule, AppTab.Marks, AppTab.Notes, AppTab.Profile))
                                homeTabIdState = AppTab.Schedule.id
                                displayPrefs.edit().putString("home_tab_id", AppTab.Schedule.id).apply()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Тяните за ☰ вверх/вниз для порядка • нажмите домик для стартового экрана",
                    fontSize = 12.5.sp,
                    color = MinTextSecondary,
                    lineHeight = 1.28.em
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startList = latestOrderedTabs
                                    if (startList.isEmpty() || down.position.x > handleZonePx) continue
                                    val startIdx = (down.position.y / rowStepPx).toInt().coerceIn(0, startList.lastIndex)
                                    val activeId = startList[startIdx].id
                                    down.consume()
                                    draggingTabId = activeId
                                    dragOffsetY = 0f
                                    AppHapticManager.playTick()

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            break
                                        }
                                        val dy = change.position.y - change.previousPosition.y
                                        if (dy != 0f) {
                                            change.consume()
                                            dragOffsetY += dy
                                            var curList = latestOrderedTabs
                                            var curIdx = curList.indexOfFirst { it.id == activeId }
                                            while (curIdx != -1 && dragOffsetY > rowStepPx * 0.5f && curIdx < curList.lastIndex) {
                                                val mutable = curList.toMutableList()
                                                val moved = mutable.removeAt(curIdx)
                                                mutable.add(curIdx + 1, moved)
                                                saveTabOrder(mutable)
                                                curList = mutable
                                                curIdx += 1
                                                dragOffsetY -= rowStepPx
                                                AppHapticManager.playTick()
                                            }
                                            while (curIdx != -1 && dragOffsetY < -rowStepPx * 0.5f && curIdx > 0) {
                                                val mutable = curList.toMutableList()
                                                val moved = mutable.removeAt(curIdx)
                                                mutable.add(curIdx - 1, moved)
                                                saveTabOrder(mutable)
                                                curList = mutable
                                                curIdx -= 1
                                                dragOffsetY += rowStepPx
                                                AppHapticManager.playTick()
                                            }
                                            val maxUp = if (curIdx == 0) -rowStepPx * 0.25f else -rowStepPx
                                            val maxDown = if (curIdx == curList.lastIndex) rowStepPx * 0.25f else rowStepPx
                                            dragOffsetY = dragOffsetY.coerceIn(maxUp, maxDown)
                                        }
                                    }
                                    draggingTabId = null
                                    dragOffsetY = 0f
                                }
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(rowGapDp)
                ) {
                    orderedTabsState.forEach { tab ->
                        key(tab.id) {
                            val isDragging = draggingTabId == tab.id
                            val isHome = homeTabIdState == tab.id
                            val tabIcon = when (tab) {
                                AppTab.Schedule -> Icons.Outlined.DateRange
                                AppTab.Marks -> Icons.Outlined.CheckCircle
                                AppTab.Notes -> Icons.Outlined.Edit
                                AppTab.Profile -> Icons.Outlined.Person
                            }
                            val homeFg = if (currentAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowHeightDp)
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = if (isDragging) 1.03f else 1f
                                        scaleY = if (isDragging) 1.03f else 1f
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isDragging) currentAccent.copy(alpha = 0.18f)
                                        else MinTextPrimary.copy(alpha = if (isDarkTheme) 0.06f else 0.04f)
                                    )
                                    .border(
                                        if (isDragging || isHome) 1.4.dp else 1.dp,
                                        if (isDragging) currentAccent else if (isHome) currentAccent.copy(alpha = 0.5f) else MinBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DragHandle,
                                    contentDescription = "Перетащить",
                                    tint = if (isDragging) currentAccent else MinTextSecondary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Icon(
                                    imageVector = tabIcon,
                                    contentDescription = null,
                                    tint = MinTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        tab.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MinTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isHome) {
                                        Text("Домашний экран", fontSize = 11.sp, color = currentAccent, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isHome) currentAccent else MinTextPrimary.copy(alpha = 0.08f))
                                        .clickable {
                                            AppHapticManager.playClick()
                                            homeTabIdState = tab.id
                                            displayPrefs.edit().putString("home_tab_id", tab.id).apply()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Home,
                                        contentDescription = "Сделать домашним",
                                        tint = if (isHome) homeFg else MinTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))
            var accelerometerEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("accelerometer_enabled", true))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Акселерометр",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (accelerometerEnabled) "Встряхивание возвращает на сегодня" else "Датчик отключён для экономии заряда",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = accelerometerEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        accelerometerEnabled = enabled
                        displayPrefs.edit().putBoolean("accelerometer_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))
            val customPrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
            var vibEnabled by remember { mutableStateOf(customPrefs.getBoolean("vibration_enabled", true)) }
            var vibStrength by remember { mutableStateOf(customPrefs.getFloat("vibration_strength", 0.6f)) }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Виброотклик", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Включить вибрацию",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Switch(
                    checked = vibEnabled,
                    onCheckedChange = { active ->
                        vibEnabled = active
                        AppHapticManager.isEnabled = active
                        customPrefs.edit().putBoolean("vibration_enabled", active).apply()
                        if (active) AppHapticManager.playClick()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }

            if (vibEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                val strengthLabel = when {
                    vibStrength < 0.35f -> "Слабая"
                    vibStrength < 0.7f -> "Средняя"
                    else -> "Сильная"
                }
                Text("Сила вибрации: $strengthLabel (${(vibStrength * 100).toInt()}%)", fontSize = 19.sp, color = MinTextSecondary)
                Slider(
                    value = vibStrength,
                    onValueChange = { valValue ->
                        vibStrength = valValue
                        AppHapticManager.strength = valValue
                        customPrefs.edit().putFloat("vibration_strength", valValue).apply()
                    },
                    onValueChangeFinished = {
                        AppHapticManager.playClick()
                    },
                    valueRange = 0.1f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MinTextPrimary,
                        activeTrackColor = MinTextPrimary,
                        inactiveTrackColor = MinBorder
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = { AppHapticManager.playClick() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
                ) {
                    AutoResizedText("Проверить вибрацию", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            }
        }

        // ============================================================
        // 7. АНИМАЦИИ И ЗАСТАВКА
        // ============================================================
        item(key = "cluster_animations") {
            CustomizationClusterCard(
                title = "Анимации и заставка",
                subtitle = "Переходы между экранами и интро",
                icon = Icons.Outlined.AutoAwesome,
                expanded = expandedClusters["animations"] == true,
                onToggle = { expandedClusters["animations"] = !(expandedClusters["animations"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Анимации переходов",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple),
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Switch(
                    checked = transitionsEnabled,
                    onCheckedChange = {
                    AppHapticManager.playClick()
                    onTransitionsToggle(it)
                },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            
            if (transitionsEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    val allTypes = TransitionType.values().toList()
                    val chunkedTypes = allTypes.chunked(3)
                    chunkedTypes.forEach { rowTypes ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            rowTypes.forEach { type ->
                                TransitionDemoBox(type, transitionSpeedMultiplier, isSelected = (transitionType == type), onClick = { onTransitionTypeChange(type) }, MinTextPrimary, MinBorder)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                
                Text("Скорость переходов: ${String.format("%.1f", transitionSpeedMultiplier)}x", fontSize = 19.sp, color = MinTextSecondary)
                Slider(
                    value = transitionSpeedMultiplier,
                    onValueChange = { onTransitionSpeedChange(it) },
                    valueRange = 0.5f..2.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = MinTextPrimary,
                        activeTrackColor = MinTextPrimary,
                        inactiveTrackColor = MinBorder
                    )
                )
            }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MinBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))
            val introPrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
            var introVideoEnabled by remember { mutableStateOf(introPrefs.getBoolean("intro_video_enabled", true)) }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Заставка и уведомления", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Интро при входе",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MinTextPrimary,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple),
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Switch(
                    checked = introVideoEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        introVideoEnabled = enabled
                        introPrefs.edit().putBoolean("intro_video_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    AppHapticManager.playClick()
                    IntroVideoPreviewTrigger.requestReplay = true
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
            ) {
                AutoResizedText("Посмотреть интро", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
            }


            }
        }

        // ============================================================
        // 1. ЗИМНИЙ РЕЖИМ (Снегопад, сугробы, снежки, гирлянда)
        // ============================================================
        item(key = "cluster_winter") {
            CustomizationClusterCard(
                title = "Зимний режим",
                subtitle = "Снег 360°, сугробы, снежки и гирлянда",
                icon = Icons.Outlined.AcUnit,
                expanded = expandedClusters["winter"] == true,
                onToggle = { expandedClusters["winter"] = !(expandedClusters["winter"] == true) },
                textPrimary = MinTextPrimary,
                textSecondary = MinTextSecondary,
                borderColor = MinBorder,
                accentColor = currentAccent,
                badgeText = winterBadgeText,
                onTitleClick = {
                    val now = System.currentTimeMillis()
                    if (now - lastWinterTitleTapMs > 1200L) {
                        winterTitleTapCount = 1
                    } else {
                        winterTitleTapCount += 1
                    }
                    lastWinterTitleTapMs = now
                    AppHapticManager.playTick()
                    if (winterTitleTapCount >= 10) {
                        winterTitleTapCount = 0
                        val wasUnlocked = beerUnlocked
                        beerUnlocked = true
                        expandedClusters["beer"] = true
                        displayPrefs.edit().apply {
                            putBoolean("beer_mode_unlocked", true)
                            if (!wasUnlocked) {
                                putBoolean("beer_enabled", true)
                                putBoolean("dried_fish_enabled", true)
                            }
                        }.apply()
                        AppHapticManager.playClick()
                        android.widget.Toast.makeText(
                            context,
                            "Секретный раздел «Пиво» открыт!",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            ) {
            var snowfallEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("snowfall_enabled", false))
            }
            var snowfallAmount by remember {
                mutableStateOf(displayPrefs.getFloat("snowfall_amount", 60f))
            }
            var snowfallSize by remember {
                mutableStateOf(displayPrefs.getFloat("snowfall_size", 1.0f))
            }
            var snowfallSpeed by remember {
                mutableStateOf(displayPrefs.getFloat("snowfall_speed", 1.0f))
            }
            var snowfallFps by remember {
                mutableStateOf(displayPrefs.getFloat("snowfall_fps", 60f))
            }
            var snowfallInteractive by remember {
                mutableStateOf(displayPrefs.getBoolean("snowfall_interactive", true))
            }
            var snowfallAccel by remember {
                mutableStateOf(displayPrefs.getBoolean("snowfall_accel", true))
            }
            var snowfallDriftHeight by remember {
                mutableStateOf(displayPrefs.getFloat("snowfall_drift_height", 0.22f))
            }
            var snowfallAccumSpeed by remember {
                mutableStateOf(displayPrefs.getFloat("snowfall_accum_speed", 1.5f))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Снегопад",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (snowfallEnabled) "Снег на фоне во всех разделах" else "Падающие снежинки на заднем фоне",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = snowfallEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        snowfallEnabled = enabled
                        displayPrefs.edit().putBoolean("snowfall_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            AnimatedVisibility(visible = snowfallEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Количество снега",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            "${snowfallAmount.toInt()}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = snowfallAmount,
                        onValueChange = { value ->
                            snowfallAmount = value
                            displayPrefs.edit().putFloat("snowfall_amount", value).apply()
                        },
                        valueRange = 15f..150f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Размер снежинок",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            "${(snowfallSize * 100).toInt()}%",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = snowfallSize,
                        onValueChange = { value ->
                            snowfallSize = value
                            displayPrefs.edit().putFloat("snowfall_size", value).apply()
                        },
                        valueRange = 0.5f..2.2f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Скорость падения",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            String.format(java.util.Locale.US, "%.1f×", snowfallSpeed),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = snowfallSpeed,
                        onValueChange = { value ->
                            snowfallSpeed = value
                            displayPrefs.edit().putFloat("snowfall_speed", value).apply()
                        },
                        valueRange = 0.3f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Сугробы и снежки", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                            Text("Чистка пальцем, скатывание и бросок снежков", fontSize = 12.sp, color = MinTextSecondary)
                        }
                        Switch(
                            checked = snowfallInteractive,
                            onCheckedChange = { enabled ->
                                AppHapticManager.playClick()
                                snowfallInteractive = enabled
                                displayPrefs.edit().putBoolean("snowfall_interactive", enabled).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = currentAccent,
                                checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                                checkedBorderColor = currentAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Акселерометр снега", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                            Text("Ветер, осыпание сугроба, тряска очищает снег", fontSize = 12.sp, color = MinTextSecondary)
                        }
                        Switch(
                            checked = snowfallAccel,
                            onCheckedChange = { enabled ->
                                AppHapticManager.playClick()
                                snowfallAccel = enabled
                                displayPrefs.edit().putBoolean("snowfall_accel", enabled).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = currentAccent,
                                checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                                checkedBorderColor = currentAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }
                    if (snowfallInteractive) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Количество снега снизу",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MinTextSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                "${kotlin.math.round(snowfallDriftHeight * 100f).toInt()}%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = currentAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Slider(
                            value = snowfallDriftHeight,
                            onValueChange = { value ->
                                val snapped = if (value < 0.005f) 0f else value.coerceIn(0.01f, 0.42f)
                                snowfallDriftHeight = snapped
                                displayPrefs.edit().putFloat("snowfall_drift_height", snapped).apply()
                            },
                            valueRange = 0f..0.42f,
                            colors = SliderDefaults.colors(
                                thumbColor = currentAccent,
                                activeTrackColor = currentAccent,
                                inactiveTrackColor = MinBorder
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Скорость насыпания",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MinTextSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                String.format(java.util.Locale.US, "%.1f×", snowfallAccumSpeed),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = currentAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Slider(
                            value = snowfallAccumSpeed,
                            onValueChange = { value ->
                                snowfallAccumSpeed = value
                                displayPrefs.edit().putFloat("snowfall_accum_speed", value).apply()
                            },
                            valueRange = 0.3f..4.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = currentAccent,
                                activeTrackColor = currentAccent,
                                inactiveTrackColor = MinBorder
                            )
                        )
                        TextButton(onClick = {
                            AppHapticManager.playClick()
                            SnowClearTrigger.clearAll()
                        }) {
                            AutoResizedText("Очистить сугроб и снежки", fontSize = 14.sp, minFontSize = 10.sp, color = currentAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Кадров в секунду",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            "${snowfallFps.toInt()} FPS",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = snowfallFps,
                        onValueChange = { value ->
                            val roundedFps = kotlin.math.round(value).coerceIn(15f, 120f)
                            snowfallFps = roundedFps
                            displayPrefs.edit().putFloat("snowfall_fps", roundedFps).apply()
                        },
                        valueRange = 15f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            AppHapticManager.playClick()
                            snowfallAmount = 60f
                            snowfallSize = 1.0f
                            snowfallSpeed = 1.0f
                            snowfallDriftHeight = 0.22f
                            snowfallAccumSpeed = 1.5f
                            snowfallFps = 60f
                            displayPrefs.edit()
                                .putFloat("snowfall_amount", 60f)
                                .putFloat("snowfall_size", 1.0f)
                                .putFloat("snowfall_speed", 1.0f)
                                .putFloat("snowfall_drift_height", 0.22f)
                                .putFloat("snowfall_accum_speed", 1.5f)
                                .putFloat("snowfall_fps", 60f)
                                .apply()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
                    ) {
                        AutoResizedText("Сбросить настройки", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            var garlandEnabled by remember {
                mutableStateOf(displayPrefs.getBoolean("garland_enabled", false))
            }
            var garlandSpeed by remember {
                mutableStateOf(displayPrefs.getFloat("garland_speed", 1.0f))
            }
            var garlandSize by remember {
                mutableStateOf(displayPrefs.getFloat("garland_size", 1.0f))
            }
            var garlandFps by remember {
                mutableStateOf(displayPrefs.getFloat("garland_fps", 60f))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Гирлянда",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                    )
                    Text(
                        if (garlandEnabled) "Разноцветные фонарики вверху экрана" else "Украсить верх экрана гирляндой",
                        fontSize = 13.sp,
                        color = MinTextSecondary
                    )
                }
                Switch(
                    checked = garlandEnabled,
                    onCheckedChange = { enabled ->
                        AppHapticManager.playClick()
                        garlandEnabled = enabled
                        displayPrefs.edit().putBoolean("garland_enabled", enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = currentAccent,
                        checkedTrackColor = currentAccent.copy(alpha = 0.35f),
                        checkedBorderColor = currentAccent,
                        uncheckedThumbColor = MinTextSecondary,
                        uncheckedTrackColor = MinBg,
                        uncheckedBorderColor = MinBorder
                    )
                )
            }
            AnimatedVisibility(visible = garlandEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Скорость переключения",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            String.format(java.util.Locale.US, "%.1f×", garlandSpeed),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = garlandSpeed,
                        onValueChange = { value ->
                            garlandSpeed = value
                            displayPrefs.edit().putFloat("garland_speed", value).apply()
                        },
                        valueRange = 0.3f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Размер фонариков",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            "${(garlandSize * 100).toInt()}%",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = garlandSize,
                        onValueChange = { value ->
                            garlandSize = value
                            displayPrefs.edit().putFloat("garland_size", value).apply()
                        },
                        valueRange = 0.5f..1.8f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Кадров в секунду",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            "${garlandFps.toInt()} FPS",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = garlandFps,
                        onValueChange = { value ->
                            val roundedFps = kotlin.math.round(value).coerceIn(15f, 120f)
                            garlandFps = roundedFps
                            displayPrefs.edit().putFloat("garland_fps", roundedFps).apply()
                        },
                        valueRange = 15f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentAccent,
                            activeTrackColor = currentAccent,
                            inactiveTrackColor = MinBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            AppHapticManager.playClick()
                            garlandSpeed = 1.0f
                            garlandSize = 1.0f
                            garlandFps = 60f
                            displayPrefs.edit()
                                .putFloat("garland_speed", 1.0f)
                                .putFloat("garland_size", 1.0f)
                                .putFloat("garland_fps", 60f)
                                .apply()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
                    ) {
                        AutoResizedText("Сбросить настройки", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            }
        }


        // ============================================================
        // СЕКРЕТНЫЙ РАЗДЕЛ: ПИВО (10 быстрых нажатий на «Зимний режим»)
        // ============================================================
        if (beerUnlocked) {
            item(key = "cluster_beer") {
                val beerAccent = Color(0xFFF5A623)
                CustomizationClusterCard(
                    title = "Пиво",
                    subtitle = "Пенное на весь экран и сушёная рыба",
                    icon = Icons.Outlined.SportsBar,
                    expanded = expandedClusters["beer"] == true,
                    onToggle = { expandedClusters["beer"] = !(expandedClusters["beer"] == true) },
                    textPrimary = MinTextPrimary,
                    textSecondary = MinTextSecondary,
                    borderColor = MinBorder,
                    accentColor = beerAccent,
                    badgeText = beerBadgeText
                ) {
                    var beerEnabledLocal by remember { mutableStateOf(displayPrefs.getBoolean("beer_enabled", false)) }
                    var beerFillLocal by remember { mutableFloatStateOf(displayPrefs.getFloat("beer_fill_level", 0.78f)) }
                    var beerBubblesLocal by remember { mutableFloatStateOf(displayPrefs.getFloat("beer_bubbles", 65f)) }
                    var beerAccelLocal by remember { mutableStateOf(displayPrefs.getBoolean("beer_accel", true)) }
                    var beerDrinkLocal by remember { mutableStateOf(displayPrefs.getBoolean("beer_drink_enabled", true)) }
                    var fishEnabledLocal by remember { mutableStateOf(displayPrefs.getBoolean("dried_fish_enabled", false)) }
                    var fishSizeLocal by remember { mutableFloatStateOf(displayPrefs.getFloat("dried_fish_size", 1.0f)) }

                    androidx.compose.runtime.DisposableEffect(displayPrefs) {
                        val l = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                            when (key) {
                                "beer_enabled" -> beerEnabledLocal = sp.getBoolean("beer_enabled", false)
                                "dried_fish_enabled" -> fishEnabledLocal = sp.getBoolean("dried_fish_enabled", false)
                            }
                        }
                        displayPrefs.registerOnSharedPreferenceChangeListener(l)
                        onDispose { displayPrefs.unregisterOnSharedPreferenceChangeListener(l) }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Пиво с пенкой", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                            Text(
                                if (beerEnabledLocal) "iBeer: наклоняй чтобы пить · тряси для пены и долива" else "Симулятор iBeer с пенкой, пузырьками и физикой стакана",
                                fontSize = 13.sp,
                                color = MinTextSecondary
                            )
                        }
                        Switch(
                            checked = beerEnabledLocal,
                            onCheckedChange = { enabled ->
                                AppHapticManager.playClick()
                                beerEnabledLocal = enabled
                                displayPrefs.edit().putBoolean("beer_enabled", enabled).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = beerAccent,
                                checkedTrackColor = beerAccent.copy(alpha = 0.35f),
                                checkedBorderColor = beerAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }

                    AnimatedVisibility(visible = beerEnabledLocal) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Уровень пива",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MinTextSecondary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    "${(beerFillLocal * 100).toInt()}%",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = beerAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = beerFillLocal,
                                onValueChange = { v ->
                                    beerFillLocal = v
                                    displayPrefs.edit().putFloat("beer_fill_level", v).apply()
                                },
                                valueRange = 0.20f..0.98f,
                                colors = SliderDefaults.colors(
                                    thumbColor = beerAccent,
                                    activeTrackColor = beerAccent,
                                    inactiveTrackColor = MinBorder
                                )
                            )

                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Пузырьки",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MinTextSecondary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    "${beerBubblesLocal.toInt()}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = beerAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = beerBubblesLocal,
                                onValueChange = { v ->
                                    beerBubblesLocal = v
                                    displayPrefs.edit().putFloat("beer_bubbles", v).apply()
                                },
                                valueRange = 15f..120f,
                                colors = SliderDefaults.colors(
                                    thumbColor = beerAccent,
                                    activeTrackColor = beerAccent,
                                    inactiveTrackColor = MinBorder
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Наклон по акселерометру",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MinTextPrimary,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                                )
                                Switch(
                                    checked = beerAccelLocal,
                                    onCheckedChange = { enabled ->
                                        AppHapticManager.playClick()
                                        beerAccelLocal = enabled
                                        displayPrefs.edit().putBoolean("beer_accel", enabled).apply()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = beerAccent,
                                        checkedTrackColor = beerAccent.copy(alpha = 0.35f),
                                        checkedBorderColor = beerAccent,
                                        uncheckedThumbColor = MinTextSecondary,
                                        uncheckedTrackColor = MinBg,
                                        uncheckedBorderColor = MinBorder
                                    )
                                )
                            }

                            AnimatedVisibility(visible = beerAccelLocal) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            "Пить при наклоне",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MinTextPrimary
                                        )
                                        Text(
                                            "Наклони >42° чтобы пить, встряхни пустой стакан для долива",
                                            fontSize = 12.sp,
                                            color = MinTextSecondary
                                        )
                                    }
                                    Switch(
                                        checked = beerDrinkLocal,
                                        onCheckedChange = { enabled ->
                                            AppHapticManager.playClick()
                                            beerDrinkLocal = enabled
                                            displayPrefs.edit().putBoolean("beer_drink_enabled", enabled).apply()
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = beerAccent,
                                            checkedTrackColor = beerAccent.copy(alpha = 0.35f),
                                            checkedBorderColor = beerAccent,
                                            uncheckedThumbColor = MinTextSecondary,
                                            uncheckedTrackColor = MinBg,
                                            uncheckedBorderColor = MinBorder
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            androidx.compose.material3.Button(
                                onClick = {
                                    AppHapticManager.playClick()
                                    val next = displayPrefs.getInt("beer_refill_nonce", 0) + 1
                                    displayPrefs.edit().putInt("beer_refill_nonce", next).apply()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = beerAccent,
                                    contentColor = Color(0xFF1A1100)
                                )
                            ) {
                                AutoResizedText(
                                    "Налить заново",
                                    fontSize = 14.sp,
                                    minFontSize = 10.sp,
                                    color = Color(0xFF1A1100),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MinBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Сушёная рыба", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                            Text(
                                if (fishEnabledLocal) "Вобла сушится на верёвке вместо гирлянды" else "Повесить сушёную рыбу вверху вместо гирлянды",
                                fontSize = 13.sp,
                                color = MinTextSecondary
                            )
                        }
                        Switch(
                            checked = fishEnabledLocal,
                            onCheckedChange = { enabled ->
                                AppHapticManager.playClick()
                                fishEnabledLocal = enabled
                                displayPrefs.edit().putBoolean("dried_fish_enabled", enabled).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = beerAccent,
                                checkedTrackColor = beerAccent.copy(alpha = 0.35f),
                                checkedBorderColor = beerAccent,
                                uncheckedThumbColor = MinTextSecondary,
                                uncheckedTrackColor = MinBg,
                                uncheckedBorderColor = MinBorder
                            )
                        )
                    }

                    AnimatedVisibility(visible = fishEnabledLocal) {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Размер рыбы",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MinTextSecondary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    "${(fishSizeLocal * 100).toInt()}%",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = beerAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = fishSizeLocal,
                                onValueChange = { v ->
                                    fishSizeLocal = v
                                    displayPrefs.edit().putFloat("dried_fish_size", v).apply()
                                },
                                valueRange = 0.6f..1.6f,
                                colors = SliderDefaults.colors(
                                    thumbColor = beerAccent,
                                    activeTrackColor = beerAccent,
                                    inactiveTrackColor = MinBorder
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            AppHapticManager.playClick()
                            beerEnabledLocal = false
                            fishEnabledLocal = false
                            beerUnlocked = false
                            expandedClusters["beer"] = false
                            displayPrefs.edit()
                                .putBoolean("beer_enabled", false)
                                .putBoolean("dried_fish_enabled", false)
                                .putBoolean("beer_mode_unlocked", false)
                                .apply()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MinBorder)
                    ) {
                        AutoResizedText("Скрыть раздел", fontSize = 14.sp, minFontSize = 10.sp, color = MinTextSecondary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }

    // Floating Live Preview Tooltip pinned cleanly at top while adjusting any slider/button/switch
    AnimatedVisibility(
        visible = showLivePreviewTooltip,
        enter = androidx.compose.animation.fadeIn(tween(140)) + androidx.compose.animation.slideInVertically(
            spring(dampingRatio = 0.85f, stiffness = 560f)
        ) { -it / 2 },
        exit = androidx.compose.animation.fadeOut(tween(220)) + androidx.compose.animation.slideOutVertically(
            tween(200)
        ) { -it / 2 },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(40f)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        val tooltipSurface = if (isDarkTheme) Color(0xFF151822).copy(alpha = 0.96f) else Color(0xFFF7F9FD).copy(alpha = 0.97f)
        val floatingSampleLesson = remember(previewBubbleLessonType) {
            Lesson(
                startTime = "10:05",
                endTime = "11:30",
                title = previewBubbleLessonType.sampleSubject,
                details = "",
                isActive = true,
                progress = 0.58f,
                lessonType = previewBubbleLessonType.sampleType,
                teacherName = previewBubbleLessonType.sampleTeacher,
                teacherFullName = previewBubbleLessonType.sampleTeacher,
                auditory = previewBubbleLessonType.sampleAuditory,
                subgroup = 1
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(tooltipSurface)
                .border(1.dp, currentAccent.copy(alpha = 0.40f), RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(currentAccent)
                    )
                    Text(
                        text = livePreviewTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(currentAccent.copy(alpha = if (isDarkTheme) 0.22f else 0.14f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = livePreviewValue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = currentAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            when (livePreviewKind) {
                "text" -> {
                    val rel = (livePreviewTextScale / textSizeMultiplier.coerceAtLeast(0.5f)).coerceIn(0.6f, 1.8f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MinTextPrimary.copy(alpha = 0.06f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "10:05  АиСД",
                            fontSize = (16f * rel).sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "209-4 к.",
                            fontSize = (13f * rel).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MinTextSecondary,
                            maxLines = 1
                        )
                    }
                }
                "button" -> {
                    val btnBg = displayPrefs.getInt("custom_button_bg_color", -1).let { if (it == -1) currentAccent else Color(it) }
                    val btnTxt = displayPrefs.getInt("custom_button_text_color", -1).let {
                        if (it == -1) (if (btnBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White) else Color(it)
                    }
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(btnBg)
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                        ) {
                            Text("Сессия", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = btnTxt)
                        }
                    }
                }
                "input" -> {
                    val defBg = if (isDarkTheme) Color(0xFF1C1D24) else Color.White
                    val inpBg = displayPrefs.getInt("custom_input_bg_color", -1).let { if (it == -1) defBg else Color(it) }
                    val inpTxt = displayPrefs.getInt("custom_input_text_color", -1).let {
                        if (it == -1) (if (inpBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White) else Color(it)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(inpBg)
                            .border(1.dp, currentAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = inpTxt.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                        Text("Поиск группы или преподавателя...", fontSize = 13.5.sp, color = inpTxt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isDarkTheme) Color(0xFF0E1118) else Color(0xFFE7ECF4))
                            .drawBehind {
                                val dotColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
                                val step = 16.dp.toPx()
                                var y = step * 0.5f
                                while (y < size.height) {
                                    var x = step * 0.5f
                                    while (x < size.width) {
                                        drawCircle(color = dotColor, radius = 2.dp.toPx(), center = Offset(x, y))
                                        x += step
                                    }
                                    y += step
                                }
                            }
                            .padding(8.dp)
                    ) {
                        MaterialKitBubbleLessonCard(
                            lesson = floatingSampleLesson,
                            minAccent = currentAccent,
                            isDarkTheme = isDarkTheme,
                            currentTimeMillis = 0L,
                            hasNotes = false,
                            notePreview = null,
                            config = bubbleCardConfig.copy(enabled = true)
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
fun TransitionDemoBox(type: TransitionType, speedMultiplier: Float, isSelected: Boolean, onClick: () -> Unit, MinTextPrimary: Color, MinBorder: Color) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val infiniteTransition = rememberInfiniteTransition()
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((1500 / speedMultiplier).toInt()),
            repeatMode = RepeatMode.Reverse
        )
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier
             .size(40.dp)
             .clip(RoundedCornerShape(8.dp))
             .clickable {
             AppHapticManager.playClick()
             onClick()
         }
             .border(if (isSelected) 2.dp else 1.dp, if (isSelected) MinTextPrimary else MinBorder, RoundedCornerShape(8.dp))
             .padding(4.dp)
        ) {
             Box(modifier = Modifier.fillMaxSize().background(MinBorder))
             Box(modifier = Modifier.fillMaxSize().graphicsLayer {
                 when (type) {
                     TransitionType.Slide -> { this.translationX = (1f - progress) * size.width }
                     TransitionType.Fade -> { this.alpha = progress }
                     TransitionType.Scale -> { 
                         val s = 0.8f + (progress * 0.2f)
                         this.scaleX = s
                         this.scaleY = s
                         this.alpha = progress
                     }
                     TransitionType.Cube -> {
                         this.rotationY = (1f - progress) * 90f
                         this.transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                     }
                     TransitionType.Flip -> {
                         this.rotationY = (1f - progress) * 180f
                         this.alpha = if (progress < 0.5f) 0f else 1f
                     }
                 }
             }.background(MinTextPrimary))
        }
        Spacer(modifier = Modifier.height(8.dp))
        AutoResizedText(type.title, fontSize = 17.sp, minFontSize = 10.sp, color = if(isSelected) MinTextPrimary else MinBorder, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

