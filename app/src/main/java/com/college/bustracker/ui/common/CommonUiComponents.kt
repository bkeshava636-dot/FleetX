package com.college.bustracker.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.R
import com.college.bustracker.data.model.TrackingDisplayState
import com.college.bustracker.ui.theme.FleetXMonoFamily
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.ui.theme.FleetXThemeController

/**
 * Swiss Transit elevated card with crisp 1.dp outline and zero noisy shadows.
 */
@Composable
fun SwissCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = FleetXTheme.colors.surfaceCard,
    borderColor: Color = FleetXTheme.colors.outline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(cornerRadius),
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(cornerRadius),
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content
        )
    }
}

/**
 * Monospace pill tag with tabular numerals matching Swiss Transit departure-board styling.
 */
@Composable
fun SwissMonoPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    leadingDotColor: Color? = null
) {
    Row(
        modifier = modifier
            .background(containerColor, RoundedCornerShape(999.dp))
            .then(
                if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(999.dp)) else Modifier
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(leadingDotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontFamily = FleetXMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            style = FleetXMotion.TabularTextStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}


/**
 * Quick Swiss Theme toggle button for Light/Dark switching.
 */
@Composable
fun SwissThemeToggleButton(
    modifier: Modifier = Modifier,
    containerColor: Color = FleetXTheme.colors.surfaceCard,
    contentColor: Color = if (FleetXTheme.colors.isDark) Color(0xFFFBBF24) else FleetXTheme.colors.graphite,
    borderColor: Color = FleetXTheme.colors.outlineStrong
) {
    val context = LocalContext.current
    val palette = FleetXTheme.colors
    val icon = if (palette.isDark) Icons.Default.LightMode else Icons.Default.DarkMode
    val desc = if (palette.isDark) "Switch to light theme" else "Switch to dark theme"
    if (FleetXTheme.liquidGlassEnabled) {
        LiquidGlassSurface(
            modifier = modifier.size(38.dp),
            shape = CircleShape,
            shadowElevation = 4.dp,
            onClick = { FleetXThemeController.toggle(context, palette.isDark) }
        ) {
            Box(
                modifier = Modifier.size(38.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = desc,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(containerColor, CircleShape)
                .border(1.dp, borderColor, CircleShape)
                .clickable { FleetXThemeController.toggle(context, palette.isDark) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Compact Language pill button (`EN` / `ಕನ್ನಡ`).
 */
@Composable
fun SwissLanguageChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = FleetXTheme.colors.surfaceCard,
    contentColor: Color = FleetXTheme.colors.primary,
    borderColor: Color = FleetXTheme.colors.outlineStrong
) {
    val isKn = com.college.bustracker.util.LocaleHelper.isKannada()
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor, RoundedCornerShape(999.dp))
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Language,
            contentDescription = "Language",
            tint = contentColor,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (isKn) "ಕನ್ನಡ" else "EN",
            color = contentColor,
            fontFamily = FleetXMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Perforated ticket-stub horizontal divider with semicircular side cutouts.
 */
@Composable
fun PerforatedTicketDivider(
    modifier: Modifier = Modifier,
    notchBackgroundColor: Color = FleetXTheme.colors.surface,
    borderColor: Color = FleetXTheme.colors.outline,
    dashColor: Color = FleetXTheme.colors.outlineStrong
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val midY = size.height / 2f
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            drawLine(
                color = dashColor,
                start = Offset(24.dp.toPx(), midY),
                end = Offset(size.width - 24.dp.toPx(), midY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dashEffect
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 13.dp, height = 24.dp)
                    .background(
                        notchBackgroundColor,
                        RoundedCornerShape(topEnd = 999.dp, bottomEnd = 999.dp)
                    )
                    .border(
                        1.dp,
                        borderColor,
                        RoundedCornerShape(topEnd = 999.dp, bottomEnd = 999.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .size(width = 13.dp, height = 24.dp)
                    .background(
                        notchBackgroundColor,
                        RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp)
                    )
                    .border(
                        1.dp,
                        borderColor,
                        RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp)
                    )
            )
        }
    }
}

/**
 * Compact 4-stop horizontal live route progress strip matching Swiss Transit reference.
 */
data class RouteStripNode(
    val orderLabel: String,
    val shortName: String,
    val isActive: Boolean = false,
    val isPassed: Boolean = false
)

@Composable
fun HorizontalRouteStrip(
    routeTitle: String,
    progressFraction: Float,
    nodes: List<RouteStripNode>,
    modifier: Modifier = Modifier
) {
    if (nodes.isEmpty()) return
    val palette = FleetXTheme.colors
    val clamped = progressFraction.coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surfaceCard, RoundedCornerShape(16.dp))
            .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE ROUTE STRIP",
                fontFamily = FleetXMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textMuted,
                letterSpacing = 0.6.sp
            )
            Text(
                text = routeTitle,
                fontFamily = FleetXMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
                style = FleetXMotion.TabularTextStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            // Track line running horizontally behind the node dots
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(top = 4.dp)
                    .height(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(palette.outline, RoundedCornerShape(999.dp))
                )
                if (clamped > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(clamped)
                            .height(4.dp)
                            .background(palette.primary, RoundedCornerShape(999.dp))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                nodes.forEach { node ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val dotColor = when {
                            node.isActive -> palette.primary
                            node.isPassed -> palette.primary.copy(alpha = 0.7f)
                            else -> palette.outlineStrong
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(
                                    if (node.isActive) palette.primary.copy(alpha = 0.24f) else palette.surfaceCard,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (node.isActive) 8.dp else 7.dp)
                                    .background(dotColor, CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${node.orderLabel} ${node.shortName}",
                            fontFamily = FleetXMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = if (node.isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (node.isActive) palette.primary else palette.textSubtle,
                            style = FleetXMotion.TabularTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating pill commuter dock matching the Swiss Transit 4-tab layout.
 */
data class DockTabItem(
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Reusable Liquid Glass container featuring real GPU backdrop blur (Haze on Android 12+),
 * diagonal Fresnel specular rim border, and inner curvature sheen.
 * Falls back cleanly to a crisp opaque Swiss Transit surface when Liquid Glass is OFF.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(999.dp),
    shadowElevation: Dp = 10.dp,
    highOpacity: Boolean = false,
    hazeState: HazeState? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = FleetXTheme.colors
    val liquidGlass = FleetXTheme.liquidGlassEnabled
    val useLiveBlur = liquidGlass && hazeState != null

    val bgColor = when {
        useLiveBlur -> Color.Transparent
        liquidGlass && highOpacity ->
            if (palette.isDark) Color(0xFF0F172A).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.80f)
        liquidGlass ->
            if (palette.isDark) Color(0xFF0F172A).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.68f)
        else ->
            if (palette.isDark) palette.surfaceCard.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)
    }

    val borderBrush = if (liquidGlass) {
        Brush.linearGradient(
            colors = if (palette.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.24f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color(0xFF94A3B8).copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.78f)
                )
            }
        )
    } else {
        Brush.verticalGradient(listOf(palette.outline, palette.outline))
    }

    val blurModifier = if (useLiveBlur && hazeState != null) {
        Modifier.hazeChild(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = if (palette.isDark) Color(0xFF050811) else Color(0xFFF1F5F9),
                tint = HazeTint(
                    if (palette.isDark) Color(0xFF0F172A).copy(alpha = if (highOpacity) 0.46f else 0.38f)
                    else Color.White.copy(alpha = if (highOpacity) 0.52f else 0.44f)
                ),
                blurRadius = 24.dp,
                noiseFactor = 0.08f
            )
        )
    } else {
        Modifier
    }

    val innerContent: @Composable () -> Unit = {
        Box(
            modifier = blurModifier,
            propagateMinConstraints = true
        ) {
            if (liquidGlass) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (palette.isDark) {
                                    listOf(
                                        Color.White.copy(alpha = 0.14f),
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.05f)
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.42f),
                                        Color.Transparent,
                                        Color(0xFFE0F2FE).copy(alpha = 0.16f)
                                    )
                                }
                            )
                        )
                )
            }
            content()
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = bgColor,
            border = BorderStroke(if (liquidGlass) 1.dp else 1.dp, borderBrush),
            shadowElevation = if (liquidGlass) shadowElevation + 4.dp else shadowElevation,
            content = innerContent
        )
        return
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = if (liquidGlass) shadowElevation + 4.dp else shadowElevation,
        content = innerContent
    )
}

@Composable
fun FloatingCommuterDock(
    tabs: List<DockTabItem>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedPositionFraction: Float = selectedIndex.toFloat(),
    hazeState: HazeState? = null
) {
    val palette = FleetXTheme.colors
    val liquidGlass = FleetXTheme.liquidGlassEnabled
    val clampedTarget = selectedPositionFraction.coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
    val animatedFraction by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = if (liquidGlass) 0.78f else Spring.DampingRatioNoBouncy,
            stiffness = if (liquidGlass) 380f else Spring.StiffnessMediumLow
        ),
        label = "dockSlidingPill"
    )
    val travel = kotlin.math.abs(clampedTarget - animatedFraction)
    val pillScaleX = if (liquidGlass) 1f + (travel * 0.16f).coerceAtMost(0.22f) else 1f
    val pillScaleY = if (liquidGlass) 1f - (travel * 0.06f).coerceAtMost(0.08f) else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 10.dp,
            highOpacity = true,
            hazeState = hazeState
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
            ) {
                val tabCount = tabs.size.coerceAtLeast(1)
                val gapDp = 4.dp
                val totalGap = gapDp * (tabCount - 1)
                val slotWidth = (maxWidth - totalGap) / tabCount

                // Smoothly sliding active pill behind the tab items (with liquid droplet stretch when enabled)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    val stepPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                        (slotWidth + gapDp).toPx()
                    }
                    val pillModifier = Modifier
                        .offset { IntOffset(x = (stepPx * animatedFraction).roundToInt(), y = 0) }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pillScaleX
                            scaleY = pillScaleY
                        }
                    if (liquidGlass) {
                        Box(
                            modifier = pillModifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            palette.primary.copy(alpha = if (palette.isDark) 0.72f else 0.80f),
                                            palette.primary.copy(alpha = if (palette.isDark) 0.56f else 0.90f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.65f),
                                            Color.White.copy(alpha = 0.10f),
                                            Color.White.copy(alpha = 0.32f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(999.dp)
                                )
                        )
                    } else {
                        Box(
                            modifier = pillModifier
                                .background(palette.primary, RoundedCornerShape(999.dp))
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(gapDp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, item ->
                        val isSelected = selectedIndex == index
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else palette.textMuted,
                            animationSpec = tween(durationMillis = if (liquidGlass) 220 else 160),
                            label = "dockFg"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (liquidGlass && isSelected) 1.09f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = 420f
                            ),
                            label = "dockIconScale"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .selectable(
                                    selected = isSelected,
                                    role = Role.Tab,
                                    onClick = { onSelectTab(index) }
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                if (item.badgeCount > 0 && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(palette.error, CircleShape)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                color = contentColor,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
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
 * Reusable accessible status badge pairing color, icon, and text.
 */
@Composable
fun StatusBadge(
    state: TrackingDisplayState,
    modifier: Modifier = Modifier,
    customText: String? = null
) {
    val palette = FleetXTheme.colors
    val (bgColor, textColor, icon, defaultText) = when (state) {
        TrackingDisplayState.ACTIVE -> Quad(
            palette.successTint,
            if (palette.isDark) palette.onSuccessTint else palette.success,
            Icons.Default.CheckCircle,
            stringResource(R.string.status_live_now)
        )
        TrackingDisplayState.WAITING_FOR_GPS -> Quad(
            palette.warningTint,
            if (palette.isDark) palette.onWarningTint else palette.warning,
            Icons.Default.GpsFixed,
            stringResource(R.string.status_waiting_for_gps)
        )
        TrackingDisplayState.STALE -> Quad(
            palette.warningTint,
            if (palette.isDark) palette.onWarningTint else palette.warning,
            Icons.Default.History,
            stringResource(R.string.status_location_outdated)
        )
        TrackingDisplayState.INACTIVE -> Quad(
            palette.surfaceSubtle,
            palette.textMuted,
            Icons.Default.DirectionsBus,
            stringResource(R.string.status_not_tracking)
        )
    }

    Row(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = customText ?: defaultText,
            color = textColor,
            fontFamily = FleetXMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            style = FleetXMotion.TabularTextStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Network connectivity badge pairing icon, text, and color.
 */
@Composable
fun NetworkBadge(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    val bgColor = if (isOnline) palette.successTint else palette.errorTint
    val textColor = if (isOnline) {
        if (palette.isDark) palette.onSuccessTint else palette.success
    } else {
        if (palette.isDark) palette.onErrorTint else palette.error
    }
    val icon = if (isOnline) Icons.Default.Wifi else Icons.Default.WifiOff
    val text = if (isOnline) stringResource(R.string.network_online) else stringResource(R.string.network_offline)

    Row(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            color = textColor,
            fontFamily = FleetXMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Standard loading card with spinner and text.
 */
@Composable
fun LoadingCard(
    message: String,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = modifier,
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = palette.primary
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = message,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textMuted
            )
        }
    }
}

/**
 * Standard empty state view with icon, title, description, and optional action.
 */
@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    SwissCard(
        modifier = modifier,
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(palette.primaryTint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = palette.onSurfaceCard,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                fontSize = 13.sp,
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(text = actionLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Clean Section Header with icon and title.
 */
@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(palette.primaryTint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.onSurfaceCard,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        action?.invoke()
    }
}

/**
 * Debounces a rapidly changing text query by [delayMs] (default 250ms) to avoid redundant filtering.
 */
@Composable
fun rememberDebouncedState(
    value: String,
    delayMs: Long = 250L
): String {
    var debounced by remember { mutableStateOf(value) }
    LaunchedEffect(value, delayMs) {
        if (value.isEmpty()) {
            debounced = value
        } else {
            delay(delayMs)
            debounced = value
        }
    }
    return debounced
}

/**
 * Animated shimmer placeholder block for layout-matched skeleton loaders.
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val palette = FleetXTheme.colors
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val baseColor = palette.outline.copy(alpha = 0.45f)
    val highlightColor = palette.surface.copy(alpha = 0.9f)
    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 280f, 0f),
        end = Offset(translateAnim, 220f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

/**
 * Layout-matched skeleton loader for the Student Track tab (Live Route Strip + Driver/My Stop bento).
 */
@Composable
fun TrackTabSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SwissCard(cornerRadius = 18.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ShimmerBox(modifier = Modifier.width(120.dp).height(14.dp))
                    ShimmerBox(modifier = Modifier.width(72.dp).height(14.dp))
                }
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(10.dp), cornerRadius = 999.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ShimmerBox(modifier = Modifier.width(64.dp).height(11.dp))
                    ShimmerBox(modifier = Modifier.width(64.dp).height(11.dp))
                    ShimmerBox(modifier = Modifier.width(64.dp).height(11.dp))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            repeat(2) {
                SwissCard(modifier = Modifier.weight(1f), cornerRadius = 18.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShimmerBox(modifier = Modifier.width(56.dp).height(11.dp))
                        ShimmerBox(modifier = Modifier.width(96.dp).height(18.dp))
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(34.dp), cornerRadius = 999.dp)
                    }
                }
            }
        }
    }
}

/**
 * Layout-matched skeleton loader for Notices, Schedule, and Admin lists.
 */
@Composable
fun ListSkeleton(
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(count) {
            SwissCard(cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ShimmerBox(modifier = Modifier.width(140.dp).height(14.dp))
                        ShimmerBox(modifier = Modifier.width(52.dp).height(14.dp), cornerRadius = 999.dp)
                    }
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.92f).height(12.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f).height(12.dp))
                }
            }
        }
    }
}

/**
 * Reusable pagination footer button for long lists.
 */
@Composable
fun PaginatedLoadMoreButton(
    remainingCount: Int,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (remainingCount <= 0) return
    val palette = FleetXTheme.colors
    androidx.compose.material3.OutlinedButton(
        onClick = onLoadMore,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Text(
            text = androidx.compose.ui.res.stringResource(com.college.bustracker.R.string.load_more_remaining, remainingCount),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.primary
        )
    }
}
