package com.college.bustracker.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.BuildConfig
import com.college.bustracker.R
import com.college.bustracker.ui.common.DockTabItem
import com.college.bustracker.ui.common.FloatingCommuterDock
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.common.SwissThemeToggleButton
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.DayEvaluation

/**
 * Floating Graphite/Slate Dock matching `fleetx_admin_*_mobile` navigation across
 * Overview, Ops, Routes, and Calendar.
 */
@Composable
fun AdminBottomNavigation(
    selectedSection: Int,
    onSectionSelected: (Int) -> Unit,
    pendingStopRequestsCount: Int = 0,
    activeReplacementsCount: Int = 0,
    hazeState: dev.chrisbanes.haze.HazeState? = null
) {
    val totalAttention = (if (activeReplacementsCount > 0) 1 else 0) + (if (pendingStopRequestsCount > 0) 1 else 0)
    val tabs = listOf(
        DockTabItem(
            label = stringResource(R.string.overview),
            icon = Icons.Default.Dashboard,
            badgeCount = totalAttention
        ),
        DockTabItem(
            label = "Ops",
            icon = Icons.Default.DirectionsBus,
            badgeCount = activeReplacementsCount
        ),
        DockTabItem(
            label = stringResource(R.string.routes),
            icon = Icons.Default.Route,
            badgeCount = pendingStopRequestsCount
        ),
        DockTabItem(
            label = stringResource(R.string.calendar),
            icon = Icons.Default.DateRange,
            badgeCount = 0
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        FloatingCommuterDock(
            tabs = tabs,
            selectedIndex = if (selectedSection in 0..3) selectedSection else -1,
            onSelectTab = onSectionSelected,
            hazeState = hazeState
        )
    }
}

/**
 * Stitch Admin Console sticky top header with drawer menu trigger, live status pill,
 * theme toggle, and quick menu.
 */
@Composable
fun AdminHeader(
    title: String = "FleetX",
    subtitle: String = "ADMIN CONSOLE",
    todayEvaluation: DayEvaluation? = null,
    onNavigateToDiagnostics: (() -> Unit)? = null,
    onNavigateToHistory: (() -> Unit)? = null,
    onNavigateToAnalytics: (() -> Unit)? = null,
    onOpenLanguageSelector: (() -> Unit)? = null,
    onLogout: () -> Unit,
    onOpenDrawer: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    val palette = FleetXTheme.colors

    Surface(
        color = palette.surface.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onOpenDrawer != null) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceCard, CircleShape)
                                .border(1.dp, palette.outline, CircleShape)
                                .clickable { onOpenDrawer() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open navigation menu",
                                tint = palette.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle.uppercase(),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (todayEvaluation != null) {
                        val isWork = todayEvaluation.isWorkingDay
                        SwissMonoPill(
                            text = if (isWork) "WORKING" else "HOLIDAY",
                            containerColor = if (isWork) palette.successTint else palette.warningTint,
                            contentColor = if (isWork) palette.onSuccessTint else palette.onWarningTint,
                            leadingDotColor = if (isWork) palette.success else palette.warning
                        )
                    }

                    SwissThemeToggleButton()

                    Box {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceCard, CircleShape)
                                .border(1.dp, palette.outline, CircleShape)
                                .clickable { showMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Admin Options",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = palette.surfaceCard
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Language / ಭಾಷೆ",
                                        color = palette.onSurfaceCard,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = palette.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    onOpenLanguageSelector?.invoke()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Operations History",
                                        color = palette.onSurfaceCard,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.History, contentDescription = null, tint = palette.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    onNavigateToHistory?.invoke()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Student App Analytics",
                                        color = palette.onSurfaceCard,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Analytics, contentDescription = null, tint = palette.primary)
                                },
                                onClick = {
                                    showMenu = false
                                    onNavigateToAnalytics?.invoke()
                                }
                            )
                            if (onNavigateToDiagnostics != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "GPS Diagnostics",
                                            color = palette.onSurfaceCard,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = palette.primary)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onNavigateToDiagnostics.invoke()
                                    }
                                )
                            }
                            HorizontalDivider(color = palette.outline)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Sign Out",
                                        color = palette.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = palette.error)
                                },
                                onClick = {
                                    showMenu = false
                                    onLogout()
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.outline)
        }
    }
}

/**
 * Slide-out Admin navigation drawer matching `fleetx_admin_*_mobile`.
 */
@Composable
fun AdminNavigationDrawerSheet(
    selectedSection: Int,
    onSelectSection: (Int) -> Unit,
    onNavigateToDiagnostics: (() -> Unit)? = null,
    onOpenLanguageSelector: () -> Unit,
    onCloseDrawer: () -> Unit,
    onLogout: () -> Unit
) {
    val palette = FleetXTheme.colors
    val drawerItems = listOf(
        Triple(0, "Overview", Icons.Default.Dashboard),
        Triple(1, "Operations", Icons.Default.DirectionsBus),
        Triple(2, "Routes & Stops", Icons.Default.Route),
        Triple(3, "Calendar", Icons.Default.DateRange),
        Triple(4, "Announcements", Icons.Default.Campaign),
        Triple(6, "Student App Analytics", Icons.Default.Analytics),
        Triple(5, "Operations History", Icons.Default.History),
        Triple(7, "Error Reports", Icons.Default.BugReport)
    )

    Column(
        modifier = Modifier
            .width(276.dp)
            .fillMaxHeight()
            .background(palette.surfaceCard)
            .border(1.dp, palette.outline)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FleetX Admin",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard
                    )
                    Text(
                        text = "BITM TRANSPORT",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.surface, CircleShape)
                        .border(1.dp, palette.outline, CircleShape)
                        .clickable { onCloseDrawer() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close navigation menu",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(color = palette.outline)
            Spacer(modifier = Modifier.height(12.dp))

            drawerItems.forEach { (sectionIndex, label, icon) ->
                val isSelected = selectedSection == sectionIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) palette.primary else Color.Transparent)
                        .clickable {
                            onSelectSection(sectionIndex)
                            onCloseDrawer()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else palette.textMuted
                    )
                }
            }

            if (onNavigateToDiagnostics != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            onCloseDrawer()
                            onNavigateToDiagnostics()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "GPS Diagnostics",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textMuted
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        onCloseDrawer()
                        onOpenLanguageSelector()
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Language / ಭಾಷೆ",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textMuted
                )
            }
        }

        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.errorTint)
                    .clickable {
                        onCloseDrawer()
                        onLogout()
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = palette.onErrorTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Sign Out",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onErrorTint
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.outline)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(palette.success, CircleShape)
                )
            }
        }
    }
}

/**
 * Sub-screen Top Bar with Back Arrow in Swiss / Admin SaaS styling.
 */
@Composable
fun AdminSubScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable (() -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    Surface(
        color = palette.surfaceCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.surface, CircleShape)
                        .border(1.dp, palette.outline, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (actions != null) {
                    actions()
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.outline)
        }
    }
}

/**
 * Compact interactive list row for navigation hubs (Overview, Operations & Routes).
 */
@Composable
fun AdminMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeCount: Int = 0,
    badgeColor: Color = FleetXTheme.colors.error,
    iconTint: Color = FleetXTheme.colors.primary,
    onClick: () -> Unit
) {
    val palette = FleetXTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.primaryTint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.onPrimaryTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = palette.onSurfaceCard
                    )
                    if (badgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .background(badgeColor, RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "$badgeCount",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = palette.textSubtle,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * 2x2 KPI summary grid matching `fleetx_admin_overview_mobile`.
 */
@Composable
fun AdminStatSummary(
    busesCount: Int,
    driversCount: Int,
    activeBusesCount: Int,
    replacementsCount: Int
) {
    val palette = FleetXTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiCell(
                label = "TOTAL BUSES",
                value = "$busesCount",
                valueColor = palette.onSurfaceCard,
                modifier = Modifier.weight(1f)
            )
            KpiCell(
                label = "ACTIVE BUSES",
                value = "$activeBusesCount",
                valueColor = palette.success,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiCell(
                label = "DRIVERS",
                value = "$driversCount",
                valueColor = palette.onSurfaceCard,
                modifier = Modifier.weight(1f)
            )
            KpiCell(
                label = "REPLACEMENTS",
                value = "$replacementsCount",
                valueColor = if (replacementsCount > 0) palette.primary else palette.onSurfaceCard,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                color = palette.textMuted
            )
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = valueColor
            )
        }
    }
}

/**
 * Attention alert card for Overview.
 */
@Composable
fun AdminAttentionCard(
    icon: ImageVector,
    iconTint: Color = FleetXTheme.colors.primary,
    containerColor: Color = FleetXTheme.colors.surfaceCard,
    borderColor: Color = FleetXTheme.colors.outline,
    title: String,
    subtitle: String,
    detail: String? = null,
    onViewClick: () -> Unit
) {
    val palette = FleetXTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(iconTint.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.onSurfaceCard
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!detail.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = detail,
                        fontSize = 11.sp,
                        color = palette.textSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TextButton(
                onClick = onViewClick,
                modifier = Modifier.padding(start = 4.dp)
            ) {
                Text(
                    text = "View →",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = palette.primary
                )
            }
        }
    }
}

/**
 * Section Title Header with optional right mono label / action.
 */
@Composable
fun AdminSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null
) {
    val palette = FleetXTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = palette.textMuted,
            letterSpacing = 0.8.sp
        )
        if (action != null) {
            action()
        }
    }
}

/**
 * Clean pill search field for buses/drivers/routes matching `fleetx_admin_operations_mobile`.
 */
@Composable
fun AdminSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search...",
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        placeholder = { Text(placeholder, fontSize = 13.sp, color = palette.textSubtle) },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.Clear,
                        contentDescription = "Clear",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(999.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.surfaceCard,
            unfocusedContainerColor = palette.surfaceCard,
            focusedBorderColor = palette.primary,
            unfocusedBorderColor = palette.outline,
            focusedTextColor = palette.onSurfaceCard,
            unfocusedTextColor = palette.onSurfaceCard
        )
    )
}

/**
 * Horizontal pill filter chips row.
 */
@Composable
fun AdminFilterChips(
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption
            FilterChip(
                selected = isSelected,
                onClick = { onOptionSelected(option) },
                label = {
                    Text(
                        text = option,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.primary,
                    selectedLabelColor = Color.White,
                    containerColor = palette.surfaceCard,
                    labelColor = palette.textMuted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = if (isSelected) palette.primary else palette.outline,
                    borderWidth = 1.dp
                )
            )
        }
    }
}

/**
 * Compact status pill badge.
 */
@Composable
fun AdminStatusBadge(
    text: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    SwissMonoPill(
        text = text.uppercase(),
        containerColor = if (isActive) palette.successTint else palette.surfaceSubtle,
        contentColor = if (isActive) palette.onSuccessTint else palette.textMuted,
        modifier = modifier
    )
}

/**
 * Clean Empty State placeholder.
 */
@Composable
fun AdminEmptyPlaceholder(
    icon: ImageVector = Icons.Default.Check,
    title: String = "Everything is up to date",
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(palette.primaryTint, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.onPrimaryTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = palette.onSurfaceCard
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = palette.textMuted
            )
        }
    }
}
