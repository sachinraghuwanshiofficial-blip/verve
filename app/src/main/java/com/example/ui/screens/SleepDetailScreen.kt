package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MetricType
import com.example.data.model.SleepTimelineSerializer
import com.example.ui.VerveViewModel
import com.example.ui.components.InfoIconButton
import com.example.ui.components.MetricInfoBottomSheet
import com.example.ui.components.SingleRingGauge
import com.example.ui.components.SleepArchitectureHypnogram
import com.example.ui.components.SleepConsistencyCard
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCardBg
import com.example.ui.theme.SleepContainer
import com.example.ui.theme.SleepScreenBg
import com.example.ui.theme.SleepStageAmber
import com.example.ui.theme.SleepStageBlue
import com.example.ui.theme.SleepStageCyan
import com.example.ui.theme.SleepStagePurple
import com.example.ui.theme.StrainRed
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepDetailScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onOpenAiCoach: (String) -> Unit,
    onOpenMetricDetail: (MetricType) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todaySummary by viewModel.todaySummary.collectAsState()
    val analytics by viewModel.analyticsSnapshot.collectAsState()
    var activeInfoMetric by remember { mutableStateOf<MetricType?>(null) }
    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(SleepScreenBg)
            .testTag("sleep_detail_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Top App Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sleep Architecture",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        val summary = todaySummary
        if (summary != null) {
            // 1. Top Hero Card
            item {
                val sleepWindowLabel = remember(summary.sleepStartTimeMillis, summary.sleepEndTimeMillis) {
                    if (summary.sleepStartTimeMillis > 0L && summary.sleepEndTimeMillis > summary.sleepStartTimeMillis) {
                        "${timeFormatter.format(Instant.ofEpochMilli(summary.sleepStartTimeMillis))} – ${timeFormatter.format(Instant.ofEpochMilli(summary.sleepEndTimeMillis))}"
                    } else {
                        "No Overnight Window"
                    }
                }
                val hrDipLabel = if (summary.lowestOvernightHr > 0) {
                    val dipStr = String.format(Locale.US, "%.1f", summary.overnightHrDipPercent)
                    val optTag = if (summary.overnightHrDipPercent in 10.0..15.0) " • Optimal Restoration" else ""
                    "HR Dip: $dipStr%$optTag"
                } else {
                    "HR Dip: --"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onOpenMetricDetail(MetricType.SLEEP_PERFORMANCE) }
                        .testTag("sleep_hero_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = SleepCardBg),
                    border = BorderStroke(1.dp, DarkBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Overnight Sleep Performance",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextSecondary
                            )
                            InfoIconButton(
                                onClick = { activeInfoMetric = MetricType.SLEEP_PERFORMANCE },
                                contentDescription = "Sleep Performance Info",
                                testTag = "info_button_sleep_hero"
                            )
                        }
                        SingleRingGauge(
                            score = summary.sleepScore.toFloat(),
                            maxScore = 100f,
                            scoreText = "${summary.sleepScore}%",
                            subText = "PERFORMANCE",
                            color = SleepStageCyan,
                            trackColor = SleepContainer.copy(alpha = 0.55f),
                            size = 148.dp,
                            strokeWidth = 13.dp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m Asleep • ${summary.sleepEfficiencyPercent}% Efficiency",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Sleek Sleep Window + Overnight HR Dip (+ optional Nap credit) pills
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeroPillBadge(
                                icon = Icons.Default.Schedule,
                                label = sleepWindowLabel,
                                tint = SleepStageCyan,
                                testTag = "sleep_window_pill"
                            )
                            HeroPillBadge(
                                icon = Icons.Default.Favorite,
                                label = hrDipLabel,
                                tint = if (summary.overnightHrDipPercent >= 10.0) RecoveryGreen else SleepStageAmber,
                                testTag = "hr_dip_pill"
                            )
                            if (summary.napSleepMinutes > 0) {
                                HeroPillBadge(
                                    icon = Icons.Default.NightlightRound,
                                    label = "+${summary.napSleepMinutes}m Nap",
                                    tint = SleepStagePurple,
                                    testTag = "nap_credit_pill"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 3-Column Summary (Sleep Need, Time Asleep, Sleep Debt)
                        val needText = String.format(
                            Locale.US,
                            "%dh %02dm",
                            summary.sleepNeedMinutes / 60,
                            summary.sleepNeedMinutes % 60
                        )
                        val debtColor = when {
                            summary.sleepDebtMinutes <= 15 -> RecoveryGreen
                            summary.sleepDebtMinutes <= 45 -> SleepStageAmber
                            else -> StrainRed
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(DarkSurfaceElevated)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Sleep Need",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = TextSecondary
                                )
                                Text(
                                    text = needText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Time Asleep",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = SleepStageCyan
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Sleep Debt",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = TextSecondary
                                )
                                Text(
                                    text = if (summary.sleepDebtMinutes > 0) "+${summary.sleepDebtMinutes}m" else "0m",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = debtColor
                                )
                            }
                        }
                    }
                }
            }

            // 2. Time-Axis Hypnogram + Sleeping Heart Rate Overlay Card
            item {
                val stageIntervals = remember(summary.sleepStagesJson) {
                    SleepTimelineSerializer.decodeStages(summary.sleepStagesJson)
                }
                val hrCurve = remember(summary.sleepHrCurveJson) {
                    SleepTimelineSerializer.decodeHrCurve(summary.sleepHrCurveJson)
                }

                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("sleep_hypnogram_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SleepCardBg),
                    border = BorderStroke(1.dp, DarkBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = "Hypnogram Sleep Stages",
                                    tint = SleepStageCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Hypnogram & Overnight HR",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            InfoIconButton(
                                onClick = { activeInfoMetric = MetricType.SLEEP_PERFORMANCE },
                                contentDescription = "Hypnogram Info",
                                testTag = "info_button_sleep_hypnogram"
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        SleepArchitectureHypnogram(
                            stages = stageIntervals,
                            hrCurve = hrCurve,
                            startTimeMillis = summary.sleepStartTimeMillis,
                            endTimeMillis = summary.sleepEndTimeMillis,
                            deepMinutes = summary.deepSleepMinutes,
                            remMinutes = summary.remSleepMinutes,
                            lightMinutes = summary.lightSleepMinutes,
                            awakeMinutes = summary.awakeMinutes,
                            lowestHr = summary.lowestOvernightHr,
                            avgHr = summary.avgSleepingHr
                        )
                    }
                }
            }

            // 3. Sleep Continuity & Quality Card
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onOpenMetricDetail(MetricType.SLEEP_PERFORMANCE) }
                        .testTag("sleep_continuity_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SleepCardBg),
                    border = BorderStroke(1.dp, DarkBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.NightlightRound,
                                    contentDescription = "Sleep Continuity and Quality",
                                    tint = SleepStagePurple,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Sleep Continuity & Quality",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            InfoIconButton(
                                onClick = { activeInfoMetric = MetricType.SLEEP_PERFORMANCE },
                                contentDescription = "Sleep Continuity Info",
                                testTag = "info_button_sleep_continuity"
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ContinuityMetricTile(
                                title = "Time to Sleep",
                                value = "${summary.sleepLatencyMinutes}m",
                                isInRange = summary.sleepLatencyMinutes <= 20,
                                subtitle = "Target ≤ 20m",
                                modifier = Modifier.weight(1f)
                            )
                            ContinuityMetricTile(
                                title = "Wake After Sleep Onset",
                                value = "${summary.wasoMinutes}m",
                                isInRange = summary.wasoMinutes <= 25,
                                subtitle = "Target ≤ 25m",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ContinuityMetricTile(
                                title = "Interruptions (>5m)",
                                value = "${summary.fullInterruptionsCount} (${summary.fullInterruptionsMinutes}m)",
                                isInRange = summary.fullInterruptionsCount == 0,
                                subtitle = "Target 0",
                                modifier = Modifier.weight(1f)
                            )
                            ContinuityMetricTile(
                                title = "Brief Wake-ups (≤5m)",
                                value = "${summary.briefWakeUpsCount} (${summary.briefWakeUpsMinutes}m)",
                                isInRange = summary.briefWakeUpsCount <= 3,
                                subtitle = "Target ≤ 3",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3b. 7-Day Sleep Consistency & Circadian Alignment ("Social Jetlag")
            item {
                Spacer(modifier = Modifier.height(16.dp))
                SleepConsistencyCard(
                    consistency = analytics.sleepConsistency,
                    onCardClick = { onOpenMetricDetail(MetricType.SLEEP_CONSISTENCY) },
                    onInfoClick = { activeInfoMetric = MetricType.SLEEP_CONSISTENCY },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 4. Dynamic, Context-Aware "Restorative Architecture" Insights
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("restorative_insights_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SleepCardBg),
                    border = BorderStroke(1.dp, DarkBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Restorative Architecture",
                                tint = SleepStageCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Restorative Architecture",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        InsightItemRow(
                            title = "Deep (Slow-Wave) Sleep (${summary.deepSleepMinutes}m)",
                            description = "Your body releases human growth hormone (HGH), synthesizes cellular proteins, and repairs skeletal muscle.",
                            accent = SleepStageBlue
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        InsightItemRow(
                            title = "REM Sleep (${summary.remSleepMinutes}m)",
                            description = "Your brain consolidates motor skills, processes emotional stressors, and facilitates neural plasticity.",
                            accent = SleepStagePurple
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Conditional Sleep Debt severity insight
                        val (debtTitle, debtBody, debtColor) = when {
                            summary.sleepDebtMinutes <= 15 -> Triple(
                                "Sleep Debt • Optimal",
                                "Baseline Met: Within ${summary.sleepDebtMinutes}m of your sleep need — optimal recovery maintained.",
                                RecoveryGreen
                            )
                            summary.sleepDebtMinutes in 16..45 -> Triple(
                                "Sleep Debt • Mild (+${summary.sleepDebtMinutes}m)",
                                "Mild Sleep Debt (+${summary.sleepDebtMinutes}m): Aim to wind down 20–30 minutes earlier tonight.",
                                SleepStageAmber
                            )
                            else -> Triple(
                                "Sleep Debt • Elevated (+${summary.sleepDebtMinutes}m)",
                                "Any shortfall above 45m from your baseline sleep need suppresses immune response and impairs daytime glycogen synthesis.",
                                StrainRed
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sleep_debt_insight"),
                            shape = RoundedCornerShape(14.dp),
                            color = debtColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, debtColor.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = debtTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = debtColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = debtBody,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Ask AI Coach Action Card
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            onOpenAiCoach(
                                "How did my sleep score of ${summary.sleepScore}% (${summary.sleepDebtMinutes}m debt, ${summary.wasoMinutes}m WASO) affect my recovery?"
                            )
                        }
                        .testTag("ask_coach_sleep_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SleepStagePurple.copy(alpha = 0.16f)),
                    border = BorderStroke(1.dp, SleepStagePurple.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Ask Coach",
                            tint = SleepStagePurple
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (summary.sleepDebtMinutes <= 15) {
                                "Ask AI: How can I sustain my ${summary.sleepScore}% sleep performance?"
                            } else {
                                "Ask AI: How to fix my ${summary.sleepDebtMinutes}m sleep debt?"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = SleepStageCyan)
                }
            }
        }
    }

    activeInfoMetric?.let { metricType ->
        MetricInfoBottomSheet(
            info = viewModel.buildMetricInfo(metricType),
            onDismiss = { activeInfoMetric = null },
            onOpenTrendDetail = { onOpenMetricDetail(metricType) }
        )
    }
}

@Composable
private fun HeroPillBadge(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String
) {
    Surface(
        modifier = Modifier.testTag(testTag),
        shape = RoundedCornerShape(50),
        color = DarkSurfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ContinuityMetricTile(
    title: String,
    value: String,
    isInRange: Boolean,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val badgeColor = if (isInRange) RecoveryGreen else SleepStageAmber
    val statusText = if (isInRange) "In Range" else "Elevated"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = DarkSurfaceElevated,
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = TextSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextTertiary
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightItemRow(
    title: String,
    description: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = TextSecondary
            )
        }
    }
}
