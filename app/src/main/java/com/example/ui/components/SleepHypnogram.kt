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
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.SleepBlue
import com.example.ui.theme.SleepCyan
import com.example.ui.theme.SleepPurple
import com.example.ui.theme.StrainOrange
import kotlin.math.max

@Composable
fun SleepHypnogramBar(
    deepMinutes: Int,
    remMinutes: Int,
    lightMinutes: Int,
    awakeMinutes: Int,
    modifier: Modifier = Modifier
) {
    val total = max(1, deepMinutes + remMinutes + lightMinutes + awakeMinutes).toFloat()

    val stages = listOf(
        SleepStageData("Awake", awakeMinutes, ((awakeMinutes / total) * 100).toInt(), StrainOrange),
        SleepStageData("REM", remMinutes, ((remMinutes / total) * 100).toInt(), SleepPurple),
        SleepStageData("Light", lightMinutes, ((lightMinutes / total) * 100).toInt(), SleepCyan),
        SleepStageData("Deep (SWS)", deepMinutes, ((deepMinutes / total) * 100).toInt(), SleepBlue)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Horizontal stacked bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(DarkBorder)
        ) {
            for (stage in stages) {
                val rawWeight = stage.minutes / total
                if (rawWeight > 0.001f && !rawWeight.isNaN() && !rawWeight.isInfinite()) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(rawWeight.coerceIn(0.001f, 100f))
                            .background(stage.color)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Grid breakdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (stage in stages) {
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(stage.color)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stage.name,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stage.minutes / 60}h ${stage.minutes % 60}m",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${stage.percentage}%",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class SleepStageData(
    val name: String,
    val minutes: Int,
    val percentage: Int,
    val color: Color
)
