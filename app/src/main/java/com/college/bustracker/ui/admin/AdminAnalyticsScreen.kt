package com.college.bustracker.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.util.KolkataTimeFormatter
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class DailyAnalyticsData(
    val date: String = "",
    val dauCount: Long = 0L,
    val newInstallations: Long = 0L,
    val returningUsers: Long = 0L,
    val totalEvents: Long = 0L,
    val events: Map<String, Long> = emptyMap(),
    val languages: Map<String, Long> = emptyMap(),
    val versions: Map<String, Long> = emptyMap()
)

@Composable
fun AdminAnalyticsScreen() {
    val palette = FleetXTheme.colors
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var totalInstallations by remember { mutableStateOf(0L) }
    var dailyList by remember { mutableStateOf<List<DailyAnalyticsData>>(emptyList()) }

    suspend fun loadAnalytics() {
        isLoading = true
        try {
            val firestore = FirebaseFirestore.getInstance()
            val installSnap = firestore.collection("student_installations").get().await()
            totalInstallations = installSnap.size().toLong()

            val dailySnap = firestore.collection("student_analytics_daily")
                .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()

            val list = dailySnap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val eventsMap = (data["events"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                    val key = k?.toString() ?: return@mapNotNull null
                    val count = (v as? Number)?.toLong() ?: 0L
                    key to count
                }?.toMap() ?: emptyMap()

                val langMap = (data["languages"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                    val key = k?.toString() ?: return@mapNotNull null
                    val count = (v as? Number)?.toLong() ?: 0L
                    key to count
                }?.toMap() ?: emptyMap()

                val verMap = (data["versions"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                    val key = k?.toString() ?: return@mapNotNull null
                    val count = (v as? Number)?.toLong() ?: 0L
                    key to count
                }?.toMap() ?: emptyMap()

                DailyAnalyticsData(
                    date = doc.id,
                    dauCount = (data["dauCount"] as? Number)?.toLong() ?: 0L,
                    newInstallations = (data["newInstallations"] as? Number)?.toLong() ?: 0L,
                    returningUsers = (data["returningUsers"] as? Number)?.toLong() ?: 0L,
                    totalEvents = (data["totalEvents"] as? Number)?.toLong() ?: 0L,
                    events = eventsMap,
                    languages = langMap,
                    versions = verMap
                )
            }
            dailyList = list
        } catch (ignored: Exception) {
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadAnalytics()
    }

    val todayStr = remember { KolkataTimeFormatter.getTodayIso() }
    val todayData = remember(dailyList, todayStr) { dailyList.find { it.date == todayStr } }

    val todayDau = todayData?.dauCount ?: 0L
    val past7DaysDau = remember(dailyList) { dailyList.take(7).sumOf { it.dauCount } }
    val past30DaysDau = remember(dailyList) { dailyList.sumOf { it.dauCount } }

    val wauEstimated = remember(past7DaysDau, totalInstallations) {
        past7DaysDau.coerceAtMost(totalInstallations.coerceAtLeast(past7DaysDau))
    }
    val mauEstimated = remember(past30DaysDau, totalInstallations) {
        past30DaysDau.coerceAtMost(totalInstallations.coerceAtLeast(past30DaysDau))
    }

    val aggregatedEvents = remember(dailyList) {
        val map = mutableMapOf<String, Long>()
        dailyList.forEach { daily ->
            daily.events.forEach { (ev, count) ->
                map[ev] = (map[ev] ?: 0L) + count
            }
        }
        map.entries.sortedByDescending { it.value }
    }

    val (kannadaCount, englishCount) = remember(dailyList) {
        var kn = 0L
        var en = 0L
        dailyList.forEach { daily ->
            kn += daily.languages["kn"] ?: 0L
            en += daily.languages["en"] ?: 0L
        }
        kn to en
    }

    val aggregatedVersions = remember(dailyList) {
        val map = mutableMapOf<String, Long>()
        dailyList.forEach { daily ->
            daily.versions.forEach { (v, count) ->
                map[v] = (map[v] ?: 0L) + count
            }
        }
        map.entries.sortedByDescending { it.value }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        Surface(color = palette.surfaceCard, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Student App Usage",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurfaceCard
                        )
                        Text(
                            text = "ANONYMOUS TELEMETRY · NO LOGIN REQUIRED",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                    }
                    IconButton(onClick = { scope.launch { loadAnalytics() } }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = palette.primary)
                    }
                }
                HorizontalDivider(color = palette.outline)
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // DAU / WAU / MAU Compact Stitch Grid
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactMetricTile(
                            label = "DAU",
                            value = "$todayDau",
                            modifier = Modifier.weight(1f)
                        )
                        CompactMetricTile(
                            label = "WAU",
                            value = "$wauEstimated",
                            modifier = Modifier.weight(1f)
                        )
                        CompactMetricTile(
                            label = "MAU",
                            value = "$mauEstimated",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Detailed Installations + Privacy Banner
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard(
                            modifier = Modifier.weight(1f),
                            title = "Total Installs",
                            value = "${totalInstallations.coerceAtLeast(1)}",
                            subtext = "Observed app copies",
                            icon = Icons.Default.Download,
                            color = palette.primary
                        )
                        MetricStatCard(
                            modifier = Modifier.weight(1f),
                            title = "Active Today",
                            value = "$todayDau",
                            subtext = "Unique opens today",
                            icon = Icons.Default.Group,
                            color = palette.success
                        )
                    }
                }

                item {
                    Surface(
                        color = palette.successTint,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.success.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = palette.onSuccessTint, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "100% Anonymous: No student phone numbers, names, passwords, or personal location data are ever collected. Analytics rely exclusively on a locally generated random installation UUID.",
                                fontSize = 11.sp,
                                color = palette.onSuccessTint,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                // Feature Usage Frequency
                item {
                    Surface(
                        color = palette.surfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Timeline, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Feature Usage", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.onSurfaceCard)
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            if (aggregatedEvents.isEmpty()) {
                                Text("No feature telemetry collected yet.", fontSize = 12.sp, color = palette.textMuted)
                            } else {
                                val maxCount = (aggregatedEvents.firstOrNull()?.value ?: 1L).toFloat()
                                aggregatedEvents.forEach { (event, count) ->
                                    val readableName = when (event) {
                                        "app_opened" -> "App Opened"
                                        "live_tracking_opened" -> "Live Bus Tracking"
                                        "bus_details_viewed" -> "Bus Details Sheet"
                                        "stop_selected" -> "Bus Stop Selected"
                                        "announcement_viewed" -> "Campus Announcement Viewed"
                                        "bus_swap_alert_viewed" -> "Bus Swap Alert Viewed"
                                        "settings_opened" -> "Settings Opened"
                                        "update_available" -> "Update Prompt Viewed"
                                        "update_installed" -> "Update Installed"
                                        else -> event.replace("_", " ").replaceFirstChar { it.uppercase() }
                                    }
                                    Column(modifier = Modifier.padding(vertical = 5.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(readableName, fontSize = 13.sp, color = palette.onSurfaceCard)
                                            Text(
                                                "$count",
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = palette.textMuted,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { (count / maxCount).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                            color = palette.primary,
                                            trackColor = palette.surfaceSubtle
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Language Preferences
                item {
                    Surface(
                        color = palette.surfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Language, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Language Distribution", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.onSurfaceCard)
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            val totalLang = (kannadaCount + englishCount).coerceAtLeast(1L)
                            val knPct = ((kannadaCount * 100) / totalLang).toInt()
                            val enPct = 100 - knPct

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("English: $englishCount ($enPct%)", fontSize = 12.sp, color = palette.onSurfaceCard)
                                Text("Kannada: $kannadaCount ($knPct%)", fontSize = 12.sp, color = palette.onSurfaceCard, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { enPct / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = palette.primary,
                                trackColor = palette.warning
                            )
                        }
                    }
                }

                // App Version Distribution
                item {
                    Surface(
                        color = palette.surfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Installed App Versions", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.onSurfaceCard)
                            Spacer(modifier = Modifier.height(10.dp))

                            if (aggregatedVersions.isEmpty()) {
                                Text("FleetX current release (100%)", fontSize = 12.sp, color = palette.textMuted)
                            } else {
                                aggregatedVersions.forEach { (ver, count) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("FleetX v$ver", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = palette.onSurfaceCard)
                                        Text(
                                            "$count pings",
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary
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
}

@Composable
private fun CompactMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = FleetXTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = palette.onSurfaceCard
            )
        }
    }
}

@Composable
private fun MetricStatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtext: String,
    icon: ImageVector,
    color: Color
) {
    val palette = FleetXTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(color.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = palette.onSurfaceCard)
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.onSurfaceCard)
            Text(subtext, fontSize = 10.sp, color = palette.textMuted)
        }
    }
}
