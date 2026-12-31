package com.example.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Global toggle for Material Kit 3 (Expressive) design system vs classic style ("как было").
 */
val LocalMaterialKit3Enabled = androidx.compose.runtime.compositionLocalOf { true }

/**
 * Android 16 Material 3 Expressive Morphing Shape Loading Indicator.
 * Smoothly morphs between soft organic scalloped polygons (4-lobe clover -> 6-lobe flower ->
 * soft squircle -> 3-lobe cookie -> circle) while rotating cleanly inside a tonal circular container.
 */
@Composable
fun MaterialKitMorphingIndicator(
    isAnimating: Boolean,
    pullProgress: Float = 1f,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val infinite = rememberInfiniteTransition(label = "m3ExpressiveMorph")
    val morphPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m3MorphPhase"
    )
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m3MorphSpin"
    )

    val path = remember { Path() }

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                spotColor = Color.Black.copy(alpha = 0.22f),
                ambientColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(9.dp)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val baseR = minOf(w, h) * 0.44f

            val progress = pullProgress.coerceIn(0f, 1f)
            val rotRad = if (isAnimating) {
                (spinDeg * PI / 180.0)
            } else {
                (progress * 210.0 * PI / 180.0)
            }

            // Blend organic harmonic lobes (n=4 clover, n=6 scallop, n=3 soft triangle, n=5 star)
            val phase = if (isAnimating) morphPhase else progress * 2.0f
            val w4 = ((cos((phase - 0f) * PI * 0.5).toFloat()).coerceAtLeast(0f))
            val w6 = ((cos((phase - 1f) * PI * 0.5).toFloat()).coerceAtLeast(0f))
            val w3 = ((cos((phase - 2f) * PI * 0.5).toFloat()).coerceAtLeast(0f))
            val w5 = ((cos((phase - 3f) * PI * 0.5).toFloat()).coerceAtLeast(0f))
            val scaleFactor = if (isAnimating) 1f else (0.55f + 0.45f * progress)

            path.reset()
            val samples = 64
            for (i in 0..samples) {
                val theta = (i.toDouble() / samples) * 2.0 * PI
                val rMod = 1f +
                    w4 * 0.18f * cos(4.0 * theta).toFloat() +
                    w6 * 0.14f * cos(6.0 * theta).toFloat() +
                    w3 * 0.16f * cos(3.0 * theta).toFloat() +
                    w5 * 0.15f * cos(5.0 * theta).toFloat()
                val r = baseR * scaleFactor * rMod
                val angle = theta + rotRad
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()

            drawPath(
                path = path,
                color = accentColor.copy(alpha = if (isAnimating) 1f else (0.45f + 0.55f * progress).coerceIn(0f, 1f))
            )
        }
    }
}

/**
 * Android Material Design 3 Connected Segmented Button Group:
 * - Single full-pill connected container with hairline vertical dividers between inactive items
 * - Selected segment fills with tonal accent container + smooth animated checkmark icon
 * - Adaptive for large system fonts (switches cleanly to horizontal scroll when needed)
 */
@Composable
fun MaterialKitSegmentedButtonGroup(
    items: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    isDarkTheme: Boolean,
    accentColor: Color,
    containerColor: Color? = null,
    borderColor: Color? = null,
    showCheckmark: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val scrollSegments = (LocalDensity.current.fontScale >= 1.65f && items.size >= 3) || items.size >= 4
    val outerShape = RoundedCornerShape(22.dp)
    val baseBg = containerColor ?: if (isDarkTheme) Color(0xFF1D2027) else Color(0xFFECEFF7)
    val outline = borderColor ?: if (isDarkTheme) Color(0xFF44474F) else Color(0xFFC4C6D0)
    val selectedBg = accentColor.copy(alpha = if (isDarkTheme) 0.26f else 0.18f)
    val selectedFg = if (isDarkTheme) {
        if (accentColor.luminance() < 0.28f) Color.White else accentColor
    } else {
        if (accentColor.luminance() > 0.70f) Color(0xFF191C22) else accentColor
    }
    val unselectedFg = if (isDarkTheme) Color(0xFFC4C6D0) else Color(0xFF44474F)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(outerShape)
            .background(baseBg)
            .border(1.dp, outline.copy(alpha = 0.75f), outerShape)
    ) {
        Row(
            modifier = (if (scrollSegments) {
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                val segBg by animateColorAsState(
                    targetValue = if (isSelected) selectedBg else Color.Transparent,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 520f),
                    label = "m3SegBg_$index"
                )
                val segFg by animateColorAsState(
                    targetValue = if (isSelected) selectedFg else unselectedFg,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 520f),
                    label = "m3SegFg_$index"
                )

                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(outline.copy(alpha = 0.55f))
                    )
                }

                Box(
                    modifier = (if (scrollSegments) {
                        Modifier.widthIn(min = 98.dp)
                    } else {
                        Modifier.weight(1f)
                    })
                        .fillMaxHeight()
                        .heightIn(min = 40.dp)
                        .background(segBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                AppHapticManager.playClick()
                                onSelectIndex(index)
                            }
                        )
                        .padding(horizontal = if (scrollSegments) 12.dp else 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        AnimatedVisibility(
                            visible = showCheckmark && isSelected,
                            enter = fadeIn(tween(140)) + expandHorizontally(spring(dampingRatio = 0.8f, stiffness = 550f)),
                            exit = fadeOut(tween(110)) + shrinkHorizontally(tween(130))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = segFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                        }
                        AutoResizedText(
                            text = title,
                            fontSize = 13.5.sp,
                            minFontSize = 9.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = segFg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
