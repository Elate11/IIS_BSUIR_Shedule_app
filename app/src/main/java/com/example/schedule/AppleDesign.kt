package com.example.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow

/**
 * Apple Design System tokens & components based on official Apple design language:
 * - Single interactive accent: Action Blue #0066cc (Focus Blue #0071e3, Sky Link Blue #2997ff on dark)
 * - Surfaces: Pure White #ffffff, Parchment #f5f5f7, Pearl #fafafc, Near-Black Tiles #272729 / #2a2a2c / #252527
 * - Ink: Near-Black Ink #1d1d1f on light surfaces, BodyOnDark #ffffff on dark, muted tones #7a7a7a / #86868b
 * - Typography: SF Pro Display & Text hierarchy with negative tracking at display sizes, weight 600 headlines, body 17sp (weight 500 absent)
 * - Shapes: Rounded pill (9999dp), utility rects (8dp), capsules (11dp), utility cards (18dp)
 * - Elevation: Single whisper-soft shadow / 1px hairlines / frosted blur, no decorative gradients
 * - Micro-interaction: scale(0.95f) on button active/press state
 */
data class AppButtonColorConfig(
    val containerColor: Color = Color.Unspecified,
    val contentColor: Color = Color.Unspecified
)

val LocalAppButtonColors = compositionLocalOf { AppButtonColorConfig() }

data class AppInputColorConfig(
    val containerColor: Color = Color.Unspecified,
    val textColor: Color = Color.Unspecified
)

val LocalAppInputColors = compositionLocalOf { AppInputColorConfig() }

enum class AppTab(val id: String, val title: String, val technoLabel: String) {
    Schedule("schedule", "Расписание", "[SCH]"),
    Marks("marks", "Оценки", "[MRK]"),
    Notes("notes", "Заметки", "[NTS]"),
    Profile("profile", "Профиль", "[PRF]")
}

fun parseAppTabOrder(raw: String?): List<AppTab> {
    val defaultOrder = listOf(AppTab.Schedule, AppTab.Marks, AppTab.Notes, AppTab.Profile)
    if (raw.isNullOrBlank()) return defaultOrder
    val parsed = raw.split(",")
        .mapNotNull { id -> AppTab.entries.firstOrNull { it.id == id.trim() } }
        .distinct()
    val missing = defaultOrder.filterNot { it in parsed }
    return parsed + missing
}

fun findAppTabById(id: String?): AppTab {
    return AppTab.entries.firstOrNull { it.id == id } ?: AppTab.Schedule
}

object AppleTokens {
    // Brand & Interactive Accent
    val ActionBlue = Color(0xFF0066CC)         // {colors.primary} #0066cc
    val FocusBlue = Color(0xFF0071E3)          // {colors.primary-focus} #0071e3
    val SkyLinkBlue = Color(0xFF2997FF)        // {colors.primary-on-dark} #2997ff

    // Light Surfaces
    val CanvasWhite = Color(0xFFFFFFFF)        // {colors.canvas} #ffffff
    val Parchment = Color(0xFFF5F5F7)          // {colors.canvas-parchment} #f5f5f7
    val SurfacePearl = Color(0xFFFAFAFC)       // {colors.surface-pearl} #fafafc

    // Dark Surfaces
    val Tile1 = Color(0xFF272729)              // {colors.surface-tile-1} #272729
    val Tile2 = Color(0xFF2A2A2C)              // {colors.surface-tile-2} #2a2a2c
    val Tile3 = Color(0xFF252527)              // {colors.surface-tile-3} #252527
    val PureBlack = Color(0xFF000000)          // {colors.surface-black} #000000

    // Controls
    val TranslucentChip = Color(0xA3D2D2D7)    // rgba(210, 210, 215, 0.64)

    // Text & Ink
    val Ink = Color(0xFF1D1D1F)                // {colors.ink} #1d1d1f
    val BodyOnDark = Color(0xFFFFFFFF)         // {colors.body-on-dark} #ffffff
    val BodyMutedDark = Color(0xFFCCCCCC)      // {colors.body-muted} #cccccc
    val InkMuted80 = Color(0xFF333333)         // {colors.ink-muted-80} #333333
    val InkMuted48 = Color(0xFF7A7A7A)         // {colors.ink-muted-48} #7a7a7a
    val InkSecondary = Color(0xFF86868B)       // Apple standard secondary

    // Hairlines & Borders
    val HairlineLight = Color(0x1F000000)      // ~rgba(0,0,0,0.08) hairline #e0e0e0
    val HairlineDark = Color(0x1FFFFFFF)       // ~rgba(255,255,255,0.12)
    val DividerSoftLight = Color(0xFFF0F0F0)   // {colors.divider-soft} #f0f0f0
    val DividerSoftDark = Color(0x14FFFFFF)    // subtle divider on dark

    // Radii
    val RadiusNone = 0.dp
    val RadiusXs = 5.dp
    val RadiusSm = 8.dp                        // {rounded.sm} 8px
    val RadiusMd = 11.dp                       // {rounded.md} 11px
    val RadiusLg = 18.dp                       // {rounded.lg} 18px (utility card)
    val RadiusPill = 9999.dp                   // {rounded.pill} full capsule
}

object AppleTypography {
    // SF Pro Display: Display sizes >= 17sp use negative letter spacing ("Apple tight")
    // Proportional em lineHeight ensures text scales cleanly at ANY fontScale or .copy(fontSize = ...)
    fun heroDisplay(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 42.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
        lineHeight = 1.12.em,
        fontFamily = fontFamily
    )

    fun displayLg(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        lineHeight = 1.15.em,
        fontFamily = fontFamily
    )

    fun displayMd(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.35).sp,
        lineHeight = 1.22.em,
        fontFamily = fontFamily
    )

    fun lead(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = 1.28.em,
        fontFamily = fontFamily
    )

    fun tagline(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        lineHeight = 1.26.em,
        fontFamily = fontFamily
    )

    fun bodyStrong(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        lineHeight = 1.28.em,
        fontFamily = fontFamily
    )

    fun body(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.3).sp,
        lineHeight = 1.35.em,
        fontFamily = fontFamily
    )

    fun caption(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.2).sp,
        lineHeight = 1.28.em,
        fontFamily = fontFamily
    )

    fun captionStrong(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        lineHeight = 1.28.em,
        fontFamily = fontFamily
    )

    fun buttonUtility(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.2).sp,
        lineHeight = 1.25.em,
        fontFamily = fontFamily
    )

    fun finePrint(fontFamily: FontFamily? = null) = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.1).sp,
        lineHeight = 1.25.em,
        fontFamily = fontFamily
    )

    fun heroDisplayLarge(fontFamily: FontFamily? = null) = displayLg(fontFamily)
    fun callout(fontFamily: FontFamily? = null) = bodyStrong(fontFamily)
    fun subheadline(fontFamily: FontFamily? = null) = tagline(fontFamily)
    fun footnote(fontFamily: FontFamily? = null) = caption(fontFamily)
}

/**
 * Modifier implementing Apple's system-wide micro-interaction: scale(0.95f) on active press
 */
@Composable
fun Modifier.applePressEffect(
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    enabled: Boolean = true
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "applePressScale"
    )
    return this.scale(scale)
}

/**
 * Primary Blue Pill CTA {component.button-primary}
 * Capsule shape, Action Blue background, white text, 11px x 22px padding, scale(0.95) on press
 */
@Composable
fun AppleButtonPrimary(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isDarkTheme: Boolean = false,
    icon: ImageVector? = null
) {
    val effectiveEnabled = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && effectiveEnabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "btnScale"
    )

    val customBtnColors = LocalAppButtonColors.current
    val bgColor = if (!enabled) {
        if (isDarkTheme) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)
    } else if (customBtnColors.containerColor != Color.Unspecified) {
        customBtnColors.containerColor
    } else {
        if (isDarkTheme) AppleTokens.FocusBlue else AppleTokens.ActionBlue
    }

    val contentColor = if (!enabled) {
        AppleTokens.InkMuted48
    } else if (customBtnColors.contentColor != Color.Unspecified) {
        customBtnColors.contentColor
    } else {
        Color.White
    }

    Surface(
        onClick = {
            if (!isLoading) {
                AppHapticManager.playClick()
                onClick()
            }
        },
        enabled = effectiveEnabled,
        shape = RoundedCornerShape(AppleTokens.RadiusPill),
        color = bgColor,
        contentColor = contentColor,
        interactionSource = interactionSource,
        modifier = modifier
            .scale(scale)
            .heightIn(min = 44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = contentColor,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = contentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = AppleTypography.captionStrong().copy(fontSize = 15.sp),
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Secondary Pill CTA {component.button-secondary-pill}
 * Capsule shape, transparent background with 1px Action Blue border, Action Blue text
 */
@Composable
fun AppleButtonSecondaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "secBtnScale"
    )

    val customBtnColors = LocalAppButtonColors.current
    val blueColor = if (customBtnColors.containerColor != Color.Unspecified) {
        customBtnColors.containerColor
    } else if (isDarkTheme) {
        AppleTokens.SkyLinkBlue
    } else {
        AppleTokens.ActionBlue
    }

    Surface(
        onClick = {
            AppHapticManager.playClick()
            onClick()
        },
        shape = RoundedCornerShape(AppleTokens.RadiusPill),
        color = Color.Transparent,
        border = BorderStroke(1.dp, blueColor),
        interactionSource = interactionSource,
        modifier = modifier
            .scale(scale)
            .heightIn(min = 44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = blueColor
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = AppleTypography.captionStrong().copy(fontSize = 15.sp),
                color = blueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact Utility Button {component.button-dark-utility}
 * 8px radius, Near-Black ink fill, white text
 */
@Composable
fun AppleButtonUtility(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "utilityBtnScale"
    )

    val bgColor = if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.Ink
    val textColor = Color.White

    Surface(
        onClick = {
            AppHapticManager.playClick()
            onClick()
        },
        shape = RoundedCornerShape(AppleTokens.RadiusSm),
        color = bgColor,
        contentColor = textColor,
        interactionSource = interactionSource,
        modifier = modifier
            .scale(scale)
            .heightIn(min = 34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = AppleTypography.buttonUtility(),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Apple Store Utility Card {component.store-utility-card}
 * 18px radius ({rounded.lg}), Pure White in light or Tile 1/2 in dark, 1px hairline border, no loud shadows
 */
@Composable
fun AppleCard(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    cardBg: Color = if (isDarkTheme) AppleTokens.Tile1 else AppleTokens.CanvasWhite,
    cardBorder: Color = if (isDarkTheme) AppleTokens.HairlineDark else AppleTokens.HairlineLight,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    hasProductShadow: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val bgColor = cardBg
    val borderColor = cardBorder
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "cardScale"
    )

    val cardShape = RoundedCornerShape(AppleTokens.RadiusLg)

    Box(
        modifier = modifier
            .scale(scale)
            .then(
                if (hasProductShadow) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = cardShape,
                        spotColor = Color(0x2E000000),
                        ambientColor = Color(0x14000000)
                    )
                } else Modifier
            )
            .clip(cardShape)
            .background(bgColor)
            .border(1.dp, borderColor, cardShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            AppHapticManager.playClick()
                            onClick()
                        }
                    )
                } else Modifier
            )
            .padding(18.dp)
    ) {
        Column(content = content)
    }
}

/**
 * Apple Search Input {component.search-input}
 * Full pill (9999dp), 44dp height, 1px subtle hairline, leading search icon, muted placeholder
 */
@Composable
fun AppleSearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    inputBg: Color? = null,
    inputBorder: Color? = null,
    inputTextColor: Color? = null,
    inputIconColor: Color? = null,
    cursorColor: Color? = null,
    onDone: (() -> Unit)? = null
) {
    val bgColor = inputBg ?: if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite
    val borderColor = inputBorder ?: if (isDarkTheme) AppleTokens.HairlineDark else AppleTokens.HairlineLight
    val textColor = inputTextColor ?: if (isDarkTheme) AppleTokens.BodyOnDark else AppleTokens.Ink
    val iconColor = inputIconColor ?: if (isDarkTheme) AppleTokens.BodyMutedDark else AppleTokens.InkSecondary
    val activeCursorColor = cursorColor ?: if (isDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue

    val customInput = LocalAppInputColors.current
    val resolvedBg = if (customInput.containerColor != Color.Unspecified) customInput.containerColor else bgColor
    val resolvedText = if (customInput.textColor != Color.Unspecified) customInput.textColor else textColor
    val resolvedIcon = if (customInput.textColor != Color.Unspecified) customInput.textColor.copy(alpha = 0.65f) else iconColor

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
            .background(resolvedBg)
            .border(1.dp, borderColor, RoundedCornerShape(AppleTokens.RadiusPill))
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = resolvedIcon,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = AppleTypography.body().copy(fontSize = 15.sp),
                        color = resolvedIcon
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = AppleTypography.body().copy(fontSize = 15.sp, color = resolvedText),
                    cursorBrush = SolidColor(activeCursorColor),
                    keyboardOptions = KeyboardOptions.Default.copy(
                        imeAction = if (onDone != null) androidx.compose.ui.text.input.ImeAction.Done else androidx.compose.ui.text.input.ImeAction.Default
                    ),
                    keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Filter Chip / Configurator Option Chip {component.configurator-option-chip}
 * Rounded pill shape, quiet surface, Action Blue border/fill when selected
 */
@Composable
fun AppleOptionChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    accentColor: Color? = null,
    unselectedBg: Color? = null,
    unselectedTextColor: Color? = null,
    selectedTextColor: Color? = null,
    borderColorOverride: Color? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "chipScale"
    )

    val chipShape = RoundedCornerShape(AppleTokens.RadiusPill)
    val activeColor = accentColor ?: if (isDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue

    val (bgColor, textColor, borderColor) = when {
        isSelected -> Triple(
            activeColor,
            selectedTextColor ?: Color.White,
            Color.Transparent
        )
        unselectedBg != null || unselectedTextColor != null -> Triple(
            unselectedBg ?: if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite,
            unselectedTextColor ?: if (isDarkTheme) AppleTokens.BodyOnDark else AppleTokens.Ink,
            borderColorOverride ?: Color.Transparent
        )
        isDarkTheme -> Triple(
            AppleTokens.Tile2,
            AppleTokens.BodyOnDark,
            Color.Transparent
        )
        else -> Triple(
            AppleTokens.CanvasWhite,
            AppleTokens.Ink,
            Color.Transparent
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(chipShape)
            .background(bgColor)
            .border(1.dp, borderColor, chipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    AppHapticManager.playClick()
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AppleTypography.captionStrong(),
            color = textColor
        )
    }
}

/**
 * Navigation Bar item with Apple's clean aesthetic
 */
@Composable
fun AppleTabBarItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "tabScale"
    )

    val activeColor = if (isDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue
    val inactiveColor = if (isDarkTheme) AppleTokens.InkSecondary else AppleTokens.InkMuted48

    Column(
        modifier = modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    AppHapticManager.playClick()
                    onClick()
                }
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) activeColor else inactiveColor,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = AppleTypography.finePrint().copy(
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (isSelected) activeColor else inactiveColor
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Floating Vertical Date Slider in Thin Air {component.vertical-date-rail}
 * Numbers and weekdays float directly in the air without a background box/panel.
 * Top and bottom edges dissolve and blur into transparency via a vertical gradient mask.
 */
@Composable
fun AppleVerticalDateRail(
    days: List<Int>,
    weekDays: List<String>,
    selectedDayIndex: Int,
    onDaySelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    selectedColor: Color? = null,
    todayIndex: Int = 7
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    // Smoothly center the selected day in view
    LaunchedEffect(selectedDayIndex) {
        val target = (selectedDayIndex - 3).coerceAtLeast(0)
        listState.animateScrollToItem(target)
    }

    // Pure floating numbers in the air with dissolved top and bottom
    Box(
        modifier = modifier
            .widthIn(min = 50.dp)
            .fillMaxHeight()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                // Top and bottom dissolved in the air (fade out into transparent)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.14f to Color.Black,
                        0.86f to Color.Black,
                        1.0f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        androidx.compose.foundation.lazy.LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 24.dp)
        ) {
            items(days.size) { index ->
                val isSelected = index == selectedDayIndex
                val isToday = index == todayIndex
                val dayNum = days[index]
                val weekDay = weekDays[index].uppercase()

                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = when {
                        isPressed -> 0.90f
                        isSelected -> 1.18f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
                    label = "railItemScale"
                )

                val activeColor = selectedColor ?: if (isDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue

                // In the air: selected is prominent theme accent; unselected is soft translucent text
                val textColor = when {
                    isSelected -> activeColor
                    isDarkTheme -> Color.White.copy(alpha = 0.40f)
                    else -> Color.Black.copy(alpha = 0.35f)
                }
                val subTextColor = when {
                    isSelected -> activeColor.copy(alpha = 0.85f)
                    isDarkTheme -> Color.White.copy(alpha = 0.25f)
                    else -> Color.Black.copy(alpha = 0.22f)
                }

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 46.dp, minHeight = 52.dp)
                        .padding(vertical = 3.dp)
                        .scale(scale)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                AppHapticManager.playClick()
                                onDaySelected(index)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = weekDay,
                            style = AppleTypography.finePrint().copy(
                                fontSize = if (isSelected) 11.sp else 9.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                letterSpacing = 0.4.sp
                            ),
                            color = subTextColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = dayNum.toString(),
                            style = AppleTypography.heroDisplay().copy(
                                fontSize = if (isSelected) 22.sp else 16.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                letterSpacing = (-0.4).sp
                            ),
                            color = textColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (isToday) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 4.5.dp else 3.5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) activeColor else textColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Data model for Apple Radial Navigation Wheel
 */
data class RadialNavMenuItem(
    val title: String,
    val icon: ImageVector,
    val index: Int
)

/**
 * Apple Touch-Hold Charging Aura (Кольцо зарядки под пальцем при зажатии)
 * Renders a glowing breathing Apple aura right under the finger while holding.
 */
@Composable
fun AppleTouchChargingAura(
    touchOffset: androidx.compose.ui.geometry.Offset?,
    progress: Float,
    isDarkTheme: Boolean = true,
    accentColor: Color? = null
) {
    if (touchOffset == null || progress <= 0.02f) return

    val density = androidx.compose.ui.platform.LocalDensity.current
    val xDp = with(density) { touchOffset.x.toDp() }
    val yDp = with(density) { touchOffset.y.toDp() }

    val auraSize = 28.dp + (46.dp * progress)
    val activeColor = accentColor ?: if (isDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue
    val auraAlpha = (progress * 0.95f).coerceIn(0f, 0.95f)

    Box(
        modifier = Modifier
            .offset(x = xDp - (auraSize / 2), y = yDp - (auraSize / 2))
            .size(auraSize)
            .clip(CircleShape)
            .background(activeColor.copy(alpha = 0.15f * progress))
            .border(
                (1.5f + (progress * 1.2f)).dp,
                activeColor.copy(alpha = auraAlpha),
                CircleShape
            )
    )
}

/**
 * Apple Radial Circular Menu (Кружочек навигации)
 * Appears exactly under the user's finger upon long-pressing anywhere on the screen.
 * Blossoms outward with an explosive Apple shockwave ripple and spring physics.
 */
@Composable
fun AppleRadialMenu(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    items: List<RadialNavMenuItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    isDarkTheme: Boolean = true,
    accentColor: Color? = null,
    touchPosition: androidx.compose.ui.geometry.Offset? = null
) {
    if (!isOpen) return

    var bloomTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        bloomTriggered = true
    }

    val enterScale by animateFloatAsState(
        targetValue = if (bloomTriggered) 1f else 0.3f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 420f),
        label = "radialScale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (bloomTriggered) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "radialAlpha"
    )

    // Explosive Bloom Physics: satellite discs shoot outward from the finger center
    val bloomProgress by animateFloatAsState(
        targetValue = if (bloomTriggered) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 280f),
        label = "satelliteBloom"
    )

    // Shockwave ripple ring expanding outward
    val shockwaveProgress by animateFloatAsState(
        targetValue = if (bloomTriggered) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "shockwaveRipple"
    )

    val density = androidx.compose.ui.platform.LocalDensity.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp.dp
    val screenHeightDp = config.screenHeightDp.dp

    val menuDiameterDp = 300.dp
    val halfSizeDp = menuDiameterDp / 2

    val rawCenterXDp = with(density) { touchPosition?.x?.toDp() } ?: (screenWidthDp / 2)
    val rawCenterYDp = with(density) { touchPosition?.y?.toDp() } ?: (screenHeightDp / 2)

    // Corner / Edge proximity detection in Dp relative to the real finger position
    val isNearLeft = rawCenterXDp < 140.dp
    val isNearRight = rawCenterXDp > (screenWidthDp - 140.dp)
    val isNearTop = rawCenterYDp < 180.dp
    val isNearBottom = rawCenterYDp > (screenHeightDp - 180.dp)
    val isCorner = (isNearLeft || isNearRight) && (isNearTop || isNearBottom)
    val isEdge = !isCorner && (isNearLeft || isNearRight || isNearTop || isNearBottom)

    // Clamping center point to avoid cutting off icons or labels on screen edges
    val minSafeMargin = if (isCorner) 52.dp else if (isEdge) 48.dp else 24.dp
    val exactCenterXDp = rawCenterXDp.coerceIn(minSafeMargin, screenWidthDp - minSafeMargin)
    val exactCenterYDp = rawCenterYDp.coerceIn(minSafeMargin, screenHeightDp - minSafeMargin)

    val count = items.size
    val angles = calculateAdaptiveAngles(
        isNearLeft = isNearLeft,
        isNearRight = isNearRight,
        isNearTop = isNearTop,
        isNearBottom = isNearBottom,
        count = count
    )

    val activeColor = accentColor ?: if (isDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue

    // Full screen dimmed frosted overlay
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f * enterAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        // Radial container positioned under the finger
        Box(
            modifier = Modifier
                .offset(x = exactCenterXDp - halfSizeDp, y = exactCenterYDp - halfSizeDp)
                .size(menuDiameterDp)
                .scale(enterScale)
                .alpha(enterAlpha),
            contentAlignment = Alignment.Center
        ) {
            // Expanding Shockwave Aura Ring from under the finger
            if (shockwaveProgress < 0.98f) {
                val waveRadius = 32.dp + (116.dp * shockwaveProgress)
                val waveAlpha = (1f - shockwaveProgress).coerceIn(0f, 1f) * 0.75f
                Box(
                    modifier = Modifier
                        .size(waveRadius * 2)
                        .clip(CircleShape)
                        .border(
                            2.dp,
                            activeColor.copy(alpha = waveAlpha),
                            CircleShape
                        )
                )
            }

            // Subtle frosted circular guide ring
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .clip(CircleShape)
                    .border(
                        1.dp,
                        if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                        CircleShape
                    )
            )

            // Center Disc (tap to close)
            val centerInteraction = remember { MutableInteractionSource() }
            val isCenterPressed by centerInteraction.collectIsPressedAsState()
            val centerScale by animateFloatAsState(
                targetValue = if (isCenterPressed) 0.92f else 1f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
                label = "centerScale"
            )

            val centerBg = if (isDarkTheme) Color(0xFF2C2C2E).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f)
            val centerBorder = if (isDarkTheme) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .scale(centerScale)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        spotColor = Color.Black.copy(alpha = 0.35f),
                        ambientColor = Color.Black.copy(alpha = 0.15f)
                    )
                    .clip(CircleShape)
                    .background(centerBg)
                    .border(1.dp, centerBorder, CircleShape)
                    .clickable(
                        interactionSource = centerInteraction,
                        indication = null,
                        onClick = {
                            AppHapticManager.playClick()
                            onDismiss()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Закрыть",
                    tint = if (isDarkTheme) Color.White.copy(alpha = 0.85f) else AppleTokens.Ink,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Satellite discs blossoming dynamically from the center along radial rays
            // Polar Outward Ray Alignment:
            // R_icon = 145dp for corners, 135dp for edges, 100dp for center
            // R_label = R_icon + 52dp for corners, R_icon + 48dp for edges
            // Guaranteed minimum distance between adjacent icons: >= 70dp (icon size 52dp -> 18dp pure gap)
            // Text is strictly on the same ray further outward -> 0% overlap with any icon or other label.
            val baseRadiusIconDp = if (isCorner) 145f else if (isEdge) 135f else 100f
            val labelRayOffsetDp = if (isCorner) 52f else if (isEdge) 48f else 0f
            val currentRadiusIconDp = baseRadiusIconDp * bloomProgress
            val currentRadiusLabelDp = (baseRadiusIconDp + labelRayOffsetDp) * bloomProgress

            items.forEachIndexed { i, item ->
                val angleRad = angles.getOrElse(i) { (-Math.PI / 2.0) + (i * 2.0 * Math.PI / count) }
                val iconX = (currentRadiusIconDp * kotlin.math.cos(angleRad)).toFloat()
                val iconY = (currentRadiusIconDp * kotlin.math.sin(angleRad)).toFloat()

                val isSelected = item.index == selectedIndex
                val itemInteraction = remember { MutableInteractionSource() }
                val isItemPressed by itemInteraction.collectIsPressedAsState()
                val itemScale by animateFloatAsState(
                    targetValue = when {
                        isItemPressed -> 0.90f
                        isSelected -> 1.08f
                        else -> 1.0f
                    },
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                    label = "itemScale_$i"
                )

                val itemBg = if (isSelected) activeColor else if (isDarkTheme) Color(0xFF222224).copy(alpha = 0.96f) else Color(0xFFFAFAFC).copy(alpha = 0.96f)
                val itemBorder = if (isSelected) activeColor.copy(alpha = 0.6f) else if (isDarkTheme) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.08f)
                val iconColor = if (isSelected) Color.White else if (isDarkTheme) AppleTokens.BodyOnDark else AppleTokens.Ink

                // Kinetic angular whip during flight
                val spinAngle = (1f - bloomProgress.coerceIn(0f, 1f)) * (if (i % 2 == 0) 35f else -35f)
                val bloomFade = (bloomProgress * 1.2f).coerceIn(0f, 1f)

                if (isCorner || isEdge) {
                    // 1. Separate Round Icon Disc (52dp)
                    Box(
                        modifier = Modifier
                            .offset(x = iconX.dp, y = iconY.dp)
                            .scale(itemScale * bloomFade)
                            .graphicsLayer { rotationZ = spinAngle }
                            .size(52.dp)
                            .shadow(
                                elevation = if (isSelected) 10.dp else 4.dp,
                                shape = CircleShape,
                                spotColor = if (isSelected) activeColor.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.35f),
                                ambientColor = if (isSelected) activeColor.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.10f)
                            )
                            .clip(CircleShape)
                            .background(itemBg)
                            .border(1.dp, itemBorder, CircleShape)
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                                onClick = {
                                    AppHapticManager.playClick()
                                    onSelectIndex(item.index)
                                    onDismiss()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = iconColor,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    // 2. Separate Text Label Pill further along the same ray (zero intersection)
                    val labelX = (currentRadiusLabelDp * kotlin.math.cos(angleRad)).toFloat()
                    val labelY = (currentRadiusLabelDp * kotlin.math.sin(angleRad)).toFloat()

                    Box(
                        modifier = Modifier
                            .offset(x = labelX.dp, y = labelY.dp)
                            .scale(bloomFade)
                            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                            .background(if (isSelected) activeColor.copy(alpha = 0.60f) else Color(0xEB161618))
                            .border(0.5.dp, if (isSelected) activeColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(AppleTokens.RadiusPill))
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                                onClick = {
                                    AppHapticManager.playClick()
                                    onSelectIndex(item.index)
                                    onDismiss()
                                }
                            )
                            .padding(horizontal = 7.dp, vertical = 2.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.title,
                            style = AppleTypography.finePrint().copy(fontSize = 10.5.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    // Center screen: Icon with label underneath
                    Box(
                        modifier = Modifier
                            .offset(x = iconX.dp, y = iconY.dp)
                            .scale(itemScale * bloomFade)
                            .graphicsLayer { rotationZ = spinAngle },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                                onClick = {
                                    AppHapticManager.playClick()
                                    onSelectIndex(item.index)
                                    onDismiss()
                                }
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .shadow(
                                        elevation = if (isSelected) 10.dp else 4.dp,
                                        shape = CircleShape,
                                        spotColor = if (isSelected) activeColor.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.35f),
                                        ambientColor = if (isSelected) activeColor.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.10f)
                                    )
                                    .clip(CircleShape)
                                    .background(itemBg)
                                    .border(1.dp, itemBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = iconColor,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                    .background(if (isSelected) activeColor.copy(alpha = 0.45f) else Color(0xD818181A))
                                    .border(0.5.dp, if (isSelected) activeColor.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(AppleTokens.RadiusPill))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = AppleTypography.finePrint().copy(fontSize = 10.5.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calculates adaptive radial item angles based on proximity to screen corners or edges.
 */
private fun calculateAdaptiveAngles(
    isNearLeft: Boolean,
    isNearRight: Boolean,
    isNearTop: Boolean,
    isNearBottom: Boolean,
    count: Int
): List<Double> {
    // Corner: Top-Left (веер вправо-вниз от ~3° до ~87°, delta=28°)
    if (isNearTop && isNearLeft) {
        return distributeAngles(start = Math.toRadians(3.0), end = Math.toRadians(87.0), count = count)
    }
    // Corner: Top-Right (веер влево-вниз от ~93° до ~177°, delta=28°)
    if (isNearTop && isNearRight) {
        return distributeAngles(start = Math.toRadians(93.0), end = Math.toRadians(177.0), count = count)
    }
    // Corner: Bottom-Left (веер вправо-вверх от ~-87° до ~-3°, delta=28°)
    if (isNearBottom && isNearLeft) {
        return distributeAngles(start = Math.toRadians(-87.0), end = Math.toRadians(-3.0), count = count)
    }
    // Corner: Bottom-Right (веер влево-вверх от ~-177° до ~-93°, delta=28°)
    if (isNearBottom && isNearRight) {
        return distributeAngles(start = Math.toRadians(-177.0), end = Math.toRadians(-93.0), count = count)
    }
    // Edge: Left (полукруг вправо от -58° до +58°)
    if (isNearLeft) {
        return distributeAngles(start = Math.toRadians(-58.0), end = Math.toRadians(58.0), count = count)
    }
    // Edge: Right (полукруг влево от 122° до 238°)
    if (isNearRight) {
        return distributeAngles(start = Math.toRadians(122.0), end = Math.toRadians(238.0), count = count)
    }
    // Edge: Top (полукруг вниз от 40° до 140°)
    if (isNearTop) {
        return distributeAngles(start = Math.toRadians(40.0), end = Math.toRadians(140.0), count = count)
    }
    // Edge: Bottom (полукруг вверх от -140° до -40°)
    if (isNearBottom) {
        return distributeAngles(start = Math.toRadians(-140.0), end = Math.toRadians(-40.0), count = count)
    }

    // Default: full 360 circle
    return (0 until count).map { i ->
        (-Math.PI / 2.0) + (i.toDouble() * 2.0 * Math.PI / count.toDouble())
    }
}

private fun distributeAngles(start: Double, end: Double, count: Int): List<Double> {
    if (count <= 1) return listOf(start)
    val step = (end - start) / (count - 1)
    return (0 until count).map { start + (it * step) }
}

/**
 * Universal Apple Pull-To-Refresh Container
 * Supports smooth iOS/Apple-style rubber-banding, spring bounce, haptic feedback on trigger,
 * and a tactile rotating indicator.
 */
@Composable
fun ApplePullToRefreshContainer(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF007AFF),
    indicatorColor: Color = Color.White,
    canScrollBackward: () -> Boolean,
    content: @Composable (pullOffsetDp: Dp) -> Unit
) {
    var pullDistance by remember { mutableFloatStateOf(0f) }
    val maxPullDistance = 120f
    val triggerDistance = 70f

    // Safety watchdog: under ANY circumstances, pull-to-refresh will automatically dismiss after 2.5s
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(2500L)
            pullDistance = 0f
        }
    }

    // If refreshing becomes false, immediately reset pull distance
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) {
            pullDistance = 0f
        }
    }

    val animatedOffset by animateFloatAsState(
        targetValue = if (isRefreshing) 56f else pullDistance.coerceIn(0f, 110f),
        animationSpec = spring(
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
        ),
        label = "pullOffset"
    )

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                // If user scrolls upwards while pull is active, consume and reduce pull
                if (available.y < 0 && pullDistance > 0f) {
                    val consumed = available.y
                    pullDistance = (pullDistance + available.y * 0.5f).coerceAtLeast(0f)
                    return androidx.compose.ui.geometry.Offset(0f, consumed)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                // When dragging strictly downwards by touch finger (source == Drag)
                // Ignore fling / momentum inertia so fast scrolling to top doesn't accidentally trigger refresh
                if (source == NestedScrollSource.Drag && available.y > 0 && kotlin.math.abs(available.y) > (kotlin.math.abs(available.x) * 1.5f) && !canScrollBackward() && !isRefreshing) {
                    val oldDist = pullDistance
                    val newDist = pullDistance + available.y * 0.45f
                    if (oldDist < triggerDistance && newDist >= triggerDistance) {
                        AppHapticManager.playClick()
                    }
                    pullDistance = newDist
                    return available
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                val shouldTrigger = pullDistance >= triggerDistance && !isRefreshing
                pullDistance = 0f
                if (shouldTrigger) {
                    AppHapticManager.playClick()
                    onRefresh()
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    var crossedThreshold by remember { mutableStateOf(false) }
    LaunchedEffect(animatedOffset >= triggerDistance, isRefreshing) {
        val reached = animatedOffset >= triggerDistance && !isRefreshing
        if (reached && !crossedThreshold) {
            AppHapticManager.playClick()
        }
        crossedThreshold = reached
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        // Pull-to-refresh Indicator
        if (animatedOffset > 4f || isRefreshing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animatedOffset.dp)
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isRefreshing) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = indicatorColor,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    val rotation = (animatedOffset / triggerDistance * 180f).coerceIn(0f, 180f)
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Потяните для обновления",
                        tint = if (animatedOffset >= triggerDistance) indicatorColor else indicatorColor.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        }

        // Main content displaced smoothly downwards by animatedOffset
        content(animatedOffset.dp)
    }
}

/**
 * Production shimmer skeleton card list for async loading states across the app.
 */
@Composable
fun AppleSkeletonList(
    count: Int = 4,
    isDarkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeletonShimmerX"
    )
    val baseColor = if (isDarkTheme) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.055f)
    val highlightColor = if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.11f)
    val cardBg = if (isDarkTheme) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.025f)
    val borderColor = if (isDarkTheme) AppleTokens.HairlineDark else AppleTokens.HairlineLight

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) { idx ->
            val brush = Brush.linearGradient(
                colors = listOf(baseColor, highlightColor, baseColor),
                start = Offset(shimmerX * 600f - 240f, 0f),
                end = Offset(shimmerX * 600f + 240f, 140f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppleTokens.RadiusLg))
                    .background(cardBg)
                    .border(0.75.dp, borderColor, RoundedCornerShape(AppleTokens.RadiusLg))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(brush)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(brush)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.72f else 0.58f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.48f else 0.62f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(brush)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(brush)
                )
            }
        }
    }
}

/**
 * Calm, intentional empty or error state with icon badge and optional action pill.
 */
@Composable
fun AppleEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    textPrimary: Color,
    textSecondary: Color,
    accentColor: Color,
    isDarkTheme: Boolean = true,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = if (isDarkTheme) 0.14f else 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = AppleTypography.bodyStrong().copy(fontSize = 20.sp),
            color = textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = AppleTypography.body().copy(fontSize = 14.sp),
            color = textSecondary,
            textAlign = TextAlign.Center
        )
        if (!actionText.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            AppleButtonSecondaryPill(
                text = actionText,
                onClick = onAction,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

/**
 * Compact, non-intrusive offline cache indicator with one-tap retry.
 */
@Composable
fun AppleOfflineBanner(
    visible: Boolean,
    lastSyncLabel: String,
    accentColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDarkTheme: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val warnColor = Color(0xFFFF9F0A)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(warnColor.copy(alpha = if (isDarkTheme) 0.14f else 0.10f))
                .border(0.75.dp, warnColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .clickable {
                    AppHapticManager.playClick()
                    onRetry()
                }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = "Офлайн режим",
                tint = warnColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (lastSyncLabel.isNotBlank()) {
                    "Офлайн-кэш · обновлено в $lastSyncLabel"
                } else {
                    "Офлайн-режим · данные из кэша"
                },
                style = AppleTypography.caption().copy(fontSize = 12.5.sp),
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Обновить",
                style = AppleTypography.captionStrong().copy(fontSize = 12.5.sp),
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}



