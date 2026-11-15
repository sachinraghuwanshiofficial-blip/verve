package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

enum class SleepStageType {
    AWAKE,
    LIGHT,
    DEEP,
    REM
}

data class SleepStageInterval(
    val stage: SleepStageType,
    val startTime: Instant,
    val endTime: Instant,
    val durationMinutes: Int
)

data class SleepHeartRatePoint(
    val timestampMillis: Long,
    val bpm: Int
)

data class SleepContinuityMetrics(
    val latencyMinutes: Int = 0,
    val wasoMinutes: Int = 0,
    val fullInterruptionsCount: Int = 0,
    val fullInterruptionsMinutes: Int = 0,
    val briefWakeUpsCount: Int = 0,
    val briefWakeUpsMinutes: Int = 0
)

data class DetailedSleepSession(
    val id: String,
    val startTime: Instant,
    val endTime: Instant,
    val totalSleepMinutes: Int,
    val timeInBedMinutes: Int,
    val sleepEfficiency: Int,
    val stages: List<SleepStageInterval>,
    val deepMinutes: Int,
    val remMinutes: Int,
    val lightMinutes: Int,
    val awakeMinutes: Int,
    val napMinutes: Int = 0,
    val napCount: Int = 0,
    val continuity: SleepContinuityMetrics = SleepContinuityMetrics(),
    val hrCurve: List<SleepHeartRatePoint> = emptyList(),
    val lowestOvernightHr: Int = 0,
    val avgSleepingHr: Int = 0,
    val overnightHrDipPercent: Double = 0.0,
    val deepPercentage: Int = 0,
    val remPercentage: Int = 0,
    val lightPercentage: Int = 0,
    val awakePercentage: Int = 0,
    val interruptionsCount: Int = 0,
    val isSamplePreview: Boolean = false
)

object SleepTimelineSerializer {
    fun encodeStages(stages: List<SleepStageInterval>): String {
        val arr = JSONArray()
        for (item in stages) {
            arr.put(JSONObject().apply {
                put("stage", item.stage.name)
                put("start", item.startTime.toEpochMilli())
                put("end", item.endTime.toEpochMilli())
                put("mins", item.durationMinutes)
            })
        }
        return arr.toString()
    }

    fun decodeStages(json: String): List<SleepStageInterval> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val type = SleepStageType.valueOf(obj.getString("stage"))
                    val start = Instant.ofEpochMilli(obj.getLong("start"))
                    val end = Instant.ofEpochMilli(obj.getLong("end"))
                    val mins = obj.optInt("mins", 0)
                    add(SleepStageInterval(type, start, end, mins))
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun encodeHrCurve(points: List<SleepHeartRatePoint>): String {
        val arr = JSONArray()
        for (p in points) {
            arr.put(JSONObject().apply {
                put("t", p.timestampMillis)
                put("bpm", p.bpm)
            })
        }
        return arr.toString()
    }

    fun decodeHrCurve(json: String): List<SleepHeartRatePoint> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(SleepHeartRatePoint(obj.getLong("t"), obj.getInt("bpm")))
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
