package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RecoveryState
import com.example.ui.VerveViewModel
import com.example.ui.components.BaselineBandChart
import com.example.ui.components.HealthMonitorGridCard
import com.example.ui.components.SingleRingGauge
import com.example.ui.navigation.Screen
import com.example.ui.theme.BevelCanvas
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceCard
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.RecoveryContainer
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate

@Composable
fun RecoveryDetailScreen(
    viewModel: VerveViewModel,
    onNavigateBack: () -> Unit,
    onOpenAiCoach: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val todaySummary by viewModel.todaySummary.collectAsState()
    val analytics by viewModel.analyticsSnapshot.collectAsState()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BevelCanvas)
            .testTag("recovery_detail_screen"),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // Top App Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Recovery Analysis",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        val summary = todaySummary
        if (summary != null) {
            val recoveryColor = when (summary.recoveryState) {
                RecoveryState.GREEN -> RecoveryGreen
                RecoveryState.YELLOW -> YellowModerate
                RecoveryState.RED -> StrainRed
            }

            // Hero Recovery Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SingleRingGauge(
                            score = summary.recoveryScore.toFloat(),
                            maxScore = 100f,
                            scoreText = "${summary.recoveryScore}%",
                            subText = summary.recoveryState.name,
                            color = recoveryColor,
                            trackColor = RecoveryContainer.copy(alpha = 0.5f),
                            size = 145.dp,
                            strokeWidth = 13.dp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = when (summary.recoveryState) {
                                RecoveryState.GREEN -> "Optimal Recovery • Parasympathetic Dominant"
                                RecoveryState.YELLOW -> "Adequate Recovery • Baseline Maintained"
                                RecoveryState.RED -> "Rest & Rebuild • Sympathetic Strain"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = when (summary.recoveryState) {
                                RecoveryState.GREEN -> "Your cardiovascular and autonomic systems are primed for peak output. Target high strain (${summary.targetStrainMin} - ${summary.targetStrainMax}) today."
                                RecoveryState.YELLOW -> "Your body is holding baseline capacity. Aim for steady-state training (${summary.targetStrainMin} - ${summary.targetStrainMax}) without exceeding capacity."
                                RecoveryState.RED -> "Significant autonomic suppression detected. Prioritize sleep, light mobility, and hydration."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            // HRV Baseline Band
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    val hrvMean = if (summary.hrvBaselineMean <= 0 || summary.hrvBaselineMean.isNaN()) 52.0 else summary.hrvBaselineMean
                    val hrvStd = if (summary.hrvBaselineStdDev <= 0 || summary.hrvBaselineStdDev.isNaN()) 6.5 else summary.hrvBaselineStdDev
                    BaselineBandChart(
                        currentValue = summary.hrvRmssd,
                        baselineMean = hrvMean,
                        baselineStdDev = hrvStd,
                        unit = "ms",
                        metricName = "Heart Rate Variability (rMSSD)",
                        lowerIsBetter = false
                    )
                }
            }

            // RHR Baseline Band
            item {
                Spacer(modifier = Modifier.height(12.dp))
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    val rhrMean = if (summary.rhrBaselineMean <= 0 || summary.rhrBaselineMean.isNaN()) 56.0 else summary.rhrBaselineMean
                    BaselineBandChart(
                        currentValue = summary.restingHeartRate.toDouble(),
                        baselineMean = rhrMean,
                        baselineStdDev = 3.0,
                        unit = "bpm",
                        metricName = "Resting Heart Rate",
                        lowerIsBetter = true
                    )
                }
            }

            // 4-Vital Health Monitor Radar (HRV, RHR, Resp Rate, SpO2 + 7d sparklines)
            item {
                Spacer(modifier = Modifier.height(14.dp))
                HealthMonitorGridCard(
                    vitals = analytics.healthMonitorVitals,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Physiological Science Explanation
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkBorder))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "How it works",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "How Verve Calculates Recovery",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Based on Plews & Buchheit sports cardiology research, Verve applies a natural log transformation ln(rMSSD) to normalize raw HRV readings and compares your overnight metrics against your 14-to-30 day baseline.\n\n• HRV (50% weight): Higher parasympathetic activity signals adaptation capacity.\n• RHR (30% weight): Lower sleeping HR reflects cardiovascular efficiency.\n• Sleep & Respiratory Rate (20% weight): Sleep debt and elevated breathing rates indicate immune strain or systemic fatigue.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Ask Coach Quick Button
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF8B5CF6).copy(alpha = 0.15f))
                        .clickable { onOpenAiCoach("Why is my recovery score at ${summary.recoveryScore}% today?") }
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Ask Coach",
                                tint = Color(0xFFA78BFA)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Ask AI: Why is my recovery at ${summary.recoveryScore}%?",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFA78BFA)
                            )
                        }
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
                    CircularProgressIndicator(color = RecoveryGreen)
                }
            }
        }
    }
}
