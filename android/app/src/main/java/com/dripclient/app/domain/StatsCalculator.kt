package com.dripclient.app.domain

/** Match logbook domain (docs/PRODUCT_SPEC.md 5.8). All aggregation is pure and unit-tested. */
enum class MatchMode(val label: String, val usesPlacement: Boolean) {
    BR_RANKED("BR Ranked", true),
    BR_CASUAL("BR Casual", true),
    CLASH_SQUAD("Clash Squad", false),
    LONE_WOLF("Lone Wolf", false),
    OTHER("Other", false),
}

enum class MatchOutcome(val label: String) {
    WIN("Win"),
    LOSS("Loss"),
}

data class MatchRecord(
    val id: Long = 0L,
    val playedAtEpochSeconds: Long,
    val mode: MatchMode,
    val kills: Int,
    val headshots: Int? = null,
    val damage: Int? = null,
    val placement: Int? = null,
    val outcome: MatchOutcome? = null,
    val notes: String = "",
) {
    val isWin: Boolean
        get() = when {
            mode.usesPlacement -> placement == 1
            else -> outcome == MatchOutcome.WIN
        }
}

data class StatsSummary(
    val matches: Int,
    val wins: Int,
    val deaths: Int,
    val winRatePercent: Int,
    val kills: Int,
    val kdRatio: Double,
    val averageKills: Double,
    val averageDamage: Double,
    val headshotRatePercent: Int,
    val killsTrend: List<Int>,
)

enum class TrendWindow(val label: String, val days: Int?) {
    SEVEN_DAYS("7 days", 7),
    THIRTY_DAYS("30 days", 30),
    ALL("All", null),
}

object StatsCalculator {
    const val TREND_SIZE = 20
    private const val SECONDS_PER_DAY = 86_400L

    fun filter(
        matches: List<MatchRecord>,
        mode: MatchMode?,
        window: TrendWindow,
        nowEpochSeconds: Long,
    ): List<MatchRecord> {
        val cutoff = window.days?.let { nowEpochSeconds - it * SECONDS_PER_DAY }
        return matches.filter { match ->
            (mode == null || match.mode == mode) && (cutoff == null || match.playedAtEpochSeconds >= cutoff)
        }
    }

    fun summarize(matches: List<MatchRecord>): StatsSummary {
        val count = matches.size
        val wins = matches.count { it.isWin }
        val deaths = (count - wins).coerceAtLeast(0)
        val kills = matches.sumOf { it.kills.coerceAtLeast(0) }
        val damageLogged = matches.mapNotNull { it.damage }
        val headshotMatches = matches.filter { it.headshots != null }
        val headshotKills = headshotMatches.sumOf { it.kills.coerceAtLeast(0) }
        val headshots = headshotMatches.sumOf { (it.headshots ?: 0).coerceAtLeast(0) }

        return StatsSummary(
            matches = count,
            wins = wins,
            deaths = deaths,
            winRatePercent = if (count == 0) 0 else percent(wins, count),
            kills = kills,
            kdRatio = if (count == 0) 0.0 else round2(kills.toDouble() / maxOf(1, deaths).toDouble()),
            averageKills = if (count == 0) 0.0 else round2(kills.toDouble() / count.toDouble()),
            averageDamage = if (damageLogged.isEmpty()) 0.0 else round2(damageLogged.average()),
            headshotRatePercent = if (headshotKills == 0) 0 else percent(headshots, headshotKills),
            killsTrend = matches
                .sortedBy { it.playedAtEpochSeconds }
                .takeLast(TREND_SIZE)
                .map { it.kills.coerceAtLeast(0) },
        )
    }

    fun toCsv(matches: List<MatchRecord>): String {
        val header = "date,time,mode,kills,headshots,damage,placement,result,notes"
        val rows = matches.sortedBy { it.playedAtEpochSeconds }.map { match ->
            val (date, time) = splitIsoUtc(match.playedAtEpochSeconds)
            listOf(
                date,
                time,
                match.mode.label,
                match.kills.toString(),
                match.headshots?.toString() ?: "",
                match.damage?.toString() ?: "",
                match.placement?.toString() ?: "",
                match.outcome?.label ?: "",
                escapeCsv(match.notes),
            ).joinToString(",")
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    private fun percent(part: Int, whole: Int): Int =
        ((part.toDouble() / whole.toDouble()) * 100.0).toInt().coerceIn(0, 100)

    private fun round2(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0

    private fun escapeCsv(value: String): String {
        if (value.isEmpty()) return ""
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' }
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun splitIsoUtc(epochSeconds: Long): Pair<String, String> {
        val total = epochSeconds
        val days = Math.floorDiv(total, SECONDS_PER_DAY)
        val secondsOfDay = Math.floorMod(total, SECONDS_PER_DAY)
        val date = civilDateFromEpochDay(days)
        val hh = (secondsOfDay / 3600).toString().padStart(2, '0')
        val mm = ((secondsOfDay % 3600) / 60).toString().padStart(2, '0')
        return date to "$hh:$mm"
    }

    /** Howard Hinnant's civil_from_days, so the CSV does not depend on the device time zone. */
    private fun civilDateFromEpochDay(epochDay: Long): String {
        var z = epochDay + 719_468
        val era = Math.floorDiv(z, 146_097)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val year = if (m <= 2) y + 1 else y
        z = 0
        return "${year.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }
}
