package com.dripclient.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One training session as needed by progress math (score, best reaction, duration). */
data class TrainingSessionPoint(
    val startedAtEpochSeconds: Long,
    val score: Int,
    val bestReactionMs: Int,
    val durationSeconds: Int,
)

/** One completed guide lesson. */
data class LessonCompletionPoint(
    val lessonId: String,
    val completedAtEpochSeconds: Long,
)

data class DayBar(val date: LocalDate, val minutes: Int, val sessions: Int)

data class ProgressSnapshot(
    val xp: Int,
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNextLevel: Int,
    val streakDays: Int,
    val bestReactionMs: Int,
    val sessionsThisWeek: Int,
    val minutesThisWeek: Int,
    val weeklyGoalMinutes: Int,
    val weekBars: List<DayBar>,
    val totalSessions: Int,
    val totalLessons: Int,
)

/**
 * Training progress math (docs/PRODUCT_SPEC.md 5.9).
 * XP = score/10 per session + 25 per completed lesson; level = floor(xp/200) + 1.
 * Day boundaries are computed in the caller's [ZoneId], so tests can pin any time zone.
 */
object ProgressCalculator {
    const val XP_PER_LEVEL = 200
    const val XP_PER_LESSON = 25
    const val DEFAULT_WEEKLY_GOAL_MINUTES = 60
    const val WEEK_BAR_DAYS = 7

    fun xpForSessions(sessions: List<TrainingSessionPoint>): Int =
        sessions.sumOf { it.score.coerceAtLeast(0) / 10 }

    fun xpForLessons(lessons: List<LessonCompletionPoint>): Int =
        lessons.distinctBy { it.lessonId }.size * XP_PER_LESSON

    fun totalXp(sessions: List<TrainingSessionPoint>, lessons: List<LessonCompletionPoint>): Int =
        xpForSessions(sessions) + xpForLessons(lessons)

    fun levelFor(xp: Int): Int = (xp.coerceAtLeast(0) / XP_PER_LEVEL) + 1

    fun xpIntoLevel(xp: Int): Int = xp.coerceAtLeast(0) % XP_PER_LEVEL

    /** Days (as epoch days in [zone]) where at least one training session or lesson happened. */
    fun activeEpochDays(
        sessions: List<TrainingSessionPoint>,
        lessons: List<LessonCompletionPoint>,
        zone: ZoneId,
    ): Set<Long> {
        val days = mutableSetOf<Long>()
        sessions.forEach { days += epochDay(it.startedAtEpochSeconds, zone) }
        lessons.forEach { days += epochDay(it.completedAtEpochSeconds, zone) }
        return days
    }

    /**
     * Consecutive active days ending today (or yesterday when today has no activity yet,
     * so the streak is not shown as broken before the user trains).
     */
    fun streakDays(activeDays: Set<Long>, nowEpochSeconds: Long, zone: ZoneId): Int {
        if (activeDays.isEmpty()) return 0
        val today = epochDay(nowEpochSeconds, zone)
        var cursor = if (today in activeDays) today else today - 1
        var streak = 0
        while (cursor in activeDays) {
            streak += 1
            cursor -= 1
        }
        return streak
    }

    fun bestReactionMs(sessions: List<TrainingSessionPoint>): Int =
        sessions.filter { it.bestReactionMs > 0 }.minOfOrNull { it.bestReactionMs } ?: 0

    /** Monday-based local week start, as an epoch day. */
    fun weekStartEpochDay(nowEpochSeconds: Long, zone: ZoneId): Long {
        val date = dateOf(nowEpochSeconds, zone)
        return date.minusDays((date.dayOfWeek.value - 1).toLong()).toEpochDay()
    }

    fun sessionsThisWeek(sessions: List<TrainingSessionPoint>, nowEpochSeconds: Long, zone: ZoneId): Int {
        val start = weekStartEpochDay(nowEpochSeconds, zone)
        return sessions.count { epochDay(it.startedAtEpochSeconds, zone) >= start }
    }

    fun minutesThisWeek(sessions: List<TrainingSessionPoint>, nowEpochSeconds: Long, zone: ZoneId): Int {
        val start = weekStartEpochDay(nowEpochSeconds, zone)
        return sessions
            .filter { epochDay(it.startedAtEpochSeconds, zone) >= start }
            .sumOf { (it.durationSeconds.coerceAtLeast(0) + 59) / 60 }
    }

    /** Last [WEEK_BAR_DAYS] days ending today, oldest first. */
    fun weekBars(sessions: List<TrainingSessionPoint>, nowEpochSeconds: Long, zone: ZoneId): List<DayBar> {
        val today = dateOf(nowEpochSeconds, zone)
        val byDay = sessions.groupBy { epochDay(it.startedAtEpochSeconds, zone) }
        return (WEEK_BAR_DAYS - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val daySessions = byDay[date.toEpochDay()].orEmpty()
            DayBar(
                date = date,
                minutes = daySessions.sumOf { (it.durationSeconds.coerceAtLeast(0) + 59) / 60 },
                sessions = daySessions.size,
            )
        }
    }

    fun snapshot(
        sessions: List<TrainingSessionPoint>,
        lessons: List<LessonCompletionPoint>,
        nowEpochSeconds: Long,
        zone: ZoneId,
        weeklyGoalMinutes: Int = DEFAULT_WEEKLY_GOAL_MINUTES,
    ): ProgressSnapshot {
        val xp = totalXp(sessions, lessons)
        return ProgressSnapshot(
            xp = xp,
            level = levelFor(xp),
            xpIntoLevel = xpIntoLevel(xp),
            xpForNextLevel = XP_PER_LEVEL,
            streakDays = streakDays(activeEpochDays(sessions, lessons, zone), nowEpochSeconds, zone),
            bestReactionMs = bestReactionMs(sessions),
            sessionsThisWeek = sessionsThisWeek(sessions, nowEpochSeconds, zone),
            minutesThisWeek = minutesThisWeek(sessions, nowEpochSeconds, zone),
            weeklyGoalMinutes = weeklyGoalMinutes.coerceIn(5, 600),
            weekBars = weekBars(sessions, nowEpochSeconds, zone),
            totalSessions = sessions.size,
            totalLessons = lessons.map { it.lessonId }.distinct().size,
        )
    }

    private fun dateOf(epochSeconds: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate()

    private fun epochDay(epochSeconds: Long, zone: ZoneId): Long =
        dateOf(epochSeconds, zone).toEpochDay()
}
