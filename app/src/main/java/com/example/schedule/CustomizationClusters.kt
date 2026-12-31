package com.example.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Collapsible logical settings cluster card for MinCustomizationView.
 */
@Composable
fun CustomizationClusterCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    textPrimary: Color,
    textSecondary: Color,
    borderColor: Color,
    accentColor: Color,
    badgeText: String? = null,
    onTitleClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isM3 = LocalMaterialKit3Enabled.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "clusterChevron"
    )
    val iconBadgeCorner by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isM3 && expanded) 14.dp else 22.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.70f, stiffness = 540f),
        label = "clusterBadgeCorner"
    )
    val cardCorner by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (!isM3) 20.dp else if (expanded) 26.dp else 22.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "clusterCardCorner"
    )
    val shape = RoundedCornerShape(cardCorner)
    val isDark = textPrimary.red + textPrimary.green + textPrimary.blue > 1.5f
    val tonalSurface = if (!isM3) {
        textPrimary.copy(alpha = if (expanded) 0.055f else 0.035f)
    } else if (isDark) {
        if (expanded) Color(0xFF222630).copy(alpha = 0.88f) else Color(0xFF1B1E26).copy(alpha = 0.80f)
    } else {
        if (expanded) Color(0xFFEAEFF9).copy(alpha = 0.92f) else Color(0xFFF1F4FB).copy(alpha = 0.88f)
    }
    val cardBorder = if (!isM3) {
        if (expanded) accentColor.copy(alpha = 0.48f) else borderColor
    } else if (expanded) {
        accentColor.copy(alpha = 0.42f)
    } else {
        borderColor.copy(alpha = 0.35f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tonalSurface)
            .border(if (isM3) (if (expanded) 1.2.dp else 0.75.dp) else 1.dp, cardBorder, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    AppHapticManager.playClick()
                    onToggle()
                }
                .padding(horizontal = 16.dp, vertical = if (isM3) 15.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (isM3) 44.dp else 40.dp)
                    .clip(RoundedCornerShape(iconBadgeCorner))
                    .background(accentColor.copy(alpha = if (expanded) 0.24f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(if (isM3) 22.dp else 21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onTitleClick != null) {
                        Modifier.clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) { onTitleClick() }
                    } else Modifier
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    color = textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (isLargeFont && !badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            if (!isLargeFont && !badgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .widthIn(max = 120.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
            exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(140))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            ) {
                HorizontalDivider(color = borderColor.copy(alpha = 0.7f), thickness = 1.dp)
                Spacer(modifier = Modifier.height(14.dp))
                content()
            }
        }
    }
}
