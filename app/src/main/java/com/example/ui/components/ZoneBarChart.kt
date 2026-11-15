package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HeartRateZoneDistribution
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.RecoveryGreen
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.StrainOrange
import com.example.ui.theme.StrainRed
import com.example.ui.theme.YellowModerate
import kotlin.math.max

@Composable
fun ZoneBarChart(
    zones: HeartRateZoneDistribution,
    modifier: Modifier = Modifier
) {
    val totalMinutes = max(1, zones.zone1Minutes + zones.zone2Minutes + zones.zone3Minutes + zones.zone4Minutes + zones.zone5Minutes)

    val zoneList = listOf(
        ZoneItem("Zone 5", "Peak (90-100%)", zones.zone5Minutes, StrainRed),
        ZoneItem("Zone 4", "Threshold (80-90%)", zones.zone4Minutes, StrainOrange),
        ZoneItem("Zone 3", "Aerobic (70-80%)", zones.zone3Minutes, YellowModerate),
        ZoneItem("Zone 2", "Fat Burn (60-70%)", zones.zone2Minutes, RecoveryGreen),
        ZoneItem("Zone 1", "Active Recovery (50-60%)", zones.zone1Minutes, SleepCyan)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Stacked horizontal progress bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(DarkBorder)
        ) {
            for (item in zoneList.reversed()) {
                val rawWeight = item.minutes.toFloat() / totalMinutes
                if (rawWeight > 0.001f && !rawWeight.isNaN() && !rawWeight.isInfinite()) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(rawWeight.coerceIn(0.001f, 100f))
                            .background(item.color)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Individual zone breakdown rows
        for (item in zoneList) {
            val pct = ((item.minutes.toFloat() / totalMinutes) * 100).toInt()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(item.color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.intensityRange,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${item.minutes}m",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "($pct%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class ZoneItem(
    val name: String,
    val intensityRange: String,
    val minutes: Int,
    val color: Color
)
