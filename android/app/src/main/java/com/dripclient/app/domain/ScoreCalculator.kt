package com.dripclient.app.domain

/** Aim-training outcome and the score formula from docs/PRODUCT_SPEC.md 5.2. */
data class TrainingResult(
    val hits: Int,
    val misses: Int,
    val score: Int,
    val accuracyPercent: Int,
    val averageReactionMs: Int,
    val bestReactionMs: Int,
) {
    val totalShots: Int get() = hits + misses
}

object ScoreCalculator {
    const val TARGET_BUDGET_MS = 600
    const val REACTION_DIVISOR = 6
    const val HIT_BONUS = 100
    const val MISS_PENALTY = 20

    /**
     * Score = hits*100 + sum(max(0, 600 - reactionMs)/6) - misses*20, floored at 0.
     * The reaction term is integer division per hit, exactly as specified.
     */
    fun score(hitReactionMs: List<Int>, misses: Int): Int {
        val safeMisses = misses.coerceAtLeast(0)
        val reactionPoints = hitReactionMs.sumOf { reaction ->
            val remaining = TARGET_BUDGET_MS - reaction.coerceAtLeast(0)
            if (remaining <= 0) 0 else remaining / REACTION_DIVISOR
        }
        val raw = hitReactionMs.size * HIT_BONUS + reactionPoints - safeMisses * MISS_PENALTY
        return raw.coerceAtLeast(0)
    }

    fun accuracyPercent(hits: Int, misses: Int): Int {
        val shots = hits + misses
        if (shots <= 0) return 0
        return ((hits.toDouble() / shots.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    fun result(hitReactionMs: List<Int>, misses: Int): TrainingResult {
        val safeMisses = misses.coerceAtLeast(0)
        val best = if (hitReactionMs.isEmpty()) 0 else hitReactionMs.min()
        val average = if (hitReactionMs.isEmpty()) 0 else hitReactionMs.average().toInt()
        return TrainingResult(
            hits = hitReactionMs.size,
            misses = safeMisses,
            score = score(hitReactionMs, safeMisses),
            accuracyPercent = accuracyPercent(hitReactionMs.size, safeMisses),
            averageReactionMs = average,
            bestReactionMs = best,
        )
    }
}

enum class TrainingDifficulty(val label: String, val radiusDp: Int, val lifetimeMs: Long) {
    EASY("Easy", 36, 1_400L),
    NORMAL("Normal", 28, 1_000L),
    HARD("Hard", 20, 700L),
}
