package com.example.data.model

enum class DashboardTileSize(val badgeLabel: String) {
    SMALL("HALF TILE"),
    LARGE("HERO TILE")
}

enum class DashboardViewDensity(val label: String, val description: String) {
    STANDARD("Standard View", "Clean KPIs, progress rings & core graphs"),
    EXPANDED("Expanded View", "7-day averages, target bands & micro-trends")
}

enum class DashboardTileId(
    val key: String,
    val title: String,
    val libraryDescription: String,
    val size: DashboardTileSize,
    val metricType: MetricType,
    val categoryLabel: String
) {
    READINESS_RINGS(
        key = "readiness_rings",
        title = "Daily Readiness Rings",
        libraryDescription = "Concentric Recovery, Strain & Sleep rings with Target Strain bar",
        size = DashboardTileSize.LARGE,
        metricType = MetricType.RECOVERY,
        categoryLabel = "Readiness"
    ),
    STEPS(
        key = "steps",
        title = "Steps",
        libraryDescription = "Daily step count toward your 7k–12k goal",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.STEPS,
        categoryLabel = "Activity"
    ),
    CAL_BURNED(
        key = "cal_burned",
        title = "Cal Burned",
        libraryDescription = "Active calories vs personalized BMR expenditure",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.ACTIVE_CALORIES,
        categoryLabel = "Activity"
    ),
    DISTANCE(
        key = "distance",
        title = "Distance",
        libraryDescription = "Daily kilometers traveled across runs & walks",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.DISTANCE,
        categoryLabel = "Activity"
    ),
    ZONE_MINUTES(
        key = "zone_min",
        title = "Zone Min",
        libraryDescription = "Cardio minutes spent in HR Zones 2 through 5",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.ZONE_MINUTES,
        categoryLabel = "Cardio"
    ),
    WEEKLY_CARDIO_LOAD(
        key = "weekly_cardio_load",
        title = "Weekly Cardio Load",
        libraryDescription = "Cardio Load gauge comparing 7d Acute & 28d Chronic fitness",
        size = DashboardTileSize.LARGE,
        metricType = MetricType.CARDIO_LOAD,
        categoryLabel = "Cardio"
    ),
    ENERGY_BANK(
        key = "energy_bank",
        title = "Energy Bank",
        libraryDescription = "Real-time hourly energy reserve curve & workout drain windows",
        size = DashboardTileSize.LARGE,
        metricType = MetricType.ENERGY_BANK,
        categoryLabel = "Readiness"
    ),
    SLEEP_SUMMARY(
        key = "sleep_summary",
        title = "Sleep Summary",
        libraryDescription = "Sleep Performance score, stage proportions & debt impact",
        size = DashboardTileSize.LARGE,
        metricType = MetricType.SLEEP_PERFORMANCE,
        categoryLabel = "Sleep"
    ),
    STRESS_MOVEMENT(
        key = "stress_movement",
        title = "Stress & Movement",
        libraryDescription = "24-hour autonomic stress vs physical movement timeline",
        size = DashboardTileSize.LARGE,
        metricType = MetricType.STRESS_MOVEMENT,
        categoryLabel = "Stress"
    ),
    VITALS_HRV(
        key = "vitals_hrv",
        title = "HRV Vitals",
        libraryDescription = "Overnight HRV (ms) & autonomic recovery baseline",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.HRV,
        categoryLabel = "Vitals"
    ),
    RESTING_HR(
        key = "resting_hr",
        title = "Resting HR",
        libraryDescription = "Morning lowest sustained pulse (bpm)",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.RESTING_HR,
        categoryLabel = "Vitals"
    ),
    RESP_RATE(
        key = "resp_rate",
        title = "Resp Rate",
        libraryDescription = "Overnight breaths per minute (brpm)",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.RESP_RATE,
        categoryLabel = "Vitals"
    ),
    SPO2(
        key = "spo2",
        title = "SpO2 Oxygen",
        libraryDescription = "Overnight blood oxygen saturation (%)",
        size = DashboardTileSize.SMALL,
        metricType = MetricType.SPO2,
        categoryLabel = "Vitals"
    ),
    SLEEP_CONSISTENCY(
        key = "sleep_consistency",
        title = "Sleep Consistency",
        libraryDescription = "7-day circadian alignment & social jetlag stability",
        size = DashboardTileSize.LARGE,
        metricType = MetricType.SLEEP_CONSISTENCY,
        categoryLabel = "Sleep"
    );

    companion object {
        fun fromKey(key: String?): DashboardTileId? =
            entries.firstOrNull { it.key == key }
    }
}

sealed class DashboardGridRow {
    data class LargeTile(val tile: DashboardTileId) : DashboardGridRow()
    data class SmallPair(val left: DashboardTileId, val right: DashboardTileId?) : DashboardGridRow()
}

data class TodayDashboardConfig(
    val activeTiles: List<DashboardTileId> = DEFAULT_ACTIVE_TILES,
    val viewDensity: DashboardViewDensity = DashboardViewDensity.STANDARD
) {
    val availableTilesToAdd: List<DashboardTileId>
        get() = DashboardTileId.entries.filter { it !in activeTiles }

    val gridRows: List<DashboardGridRow>
        get() = groupTilesIntoRows(activeTiles)

    fun withTileAdded(tile: DashboardTileId): TodayDashboardConfig {
        if (tile in activeTiles) return this
        return copy(activeTiles = activeTiles + tile)
    }

    fun withTileRemoved(tile: DashboardTileId): TodayDashboardConfig {
        if (activeTiles.size <= 1) return this
        return copy(activeTiles = activeTiles.filter { it != tile })
    }

    fun withTileMoved(fromIndex: Int, toIndex: Int): TodayDashboardConfig {
        if (fromIndex !in activeTiles.indices || toIndex !in activeTiles.indices || fromIndex == toIndex) {
            return this
        }
        val mutable = activeTiles.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return copy(activeTiles = mutable)
    }

    companion object {
        val DEFAULT_ACTIVE_TILES: List<DashboardTileId> = listOf(
            DashboardTileId.READINESS_RINGS,
            DashboardTileId.STEPS,
            DashboardTileId.CAL_BURNED,
            DashboardTileId.DISTANCE,
            DashboardTileId.ZONE_MINUTES,
            DashboardTileId.WEEKLY_CARDIO_LOAD,
            DashboardTileId.ENERGY_BANK,
            DashboardTileId.SLEEP_SUMMARY,
            DashboardTileId.STRESS_MOVEMENT
        )

        fun groupTilesIntoRows(tiles: List<DashboardTileId>): List<DashboardGridRow> {
            val rows = mutableListOf<DashboardGridRow>()
            var idx = 0
            while (idx < tiles.size) {
                val current = tiles[idx]
                if (current.size == DashboardTileSize.LARGE) {
                    rows.add(DashboardGridRow.LargeTile(current))
                    idx++
                } else {
                    val next = tiles.getOrNull(idx + 1)
                    if (next != null && next.size == DashboardTileSize.SMALL) {
                        rows.add(DashboardGridRow.SmallPair(current, next))
                        idx += 2
                    } else {
                        rows.add(DashboardGridRow.SmallPair(current, null))
                        idx++
                    }
                }
            }
            return rows
        }

        fun encodeTileKeys(tiles: List<DashboardTileId>): String =
            tiles.joinToString(",") { it.key }

        fun decodeTileKeys(raw: String?): List<DashboardTileId> {
            if (raw.isNullOrBlank()) return DEFAULT_ACTIVE_TILES
            val parsed = raw.split(",")
                .mapNotNull { DashboardTileId.fromKey(it.trim()) }
                .distinct()
            return parsed.ifEmpty { DEFAULT_ACTIVE_TILES }
        }
    }
}
