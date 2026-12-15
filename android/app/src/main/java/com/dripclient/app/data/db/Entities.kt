package com.dripclient.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A user-created (or duplicated) sensitivity preset. Built-ins are never stored (domain/BuiltInPresets.kt). */
@Entity(
    tableName = "presets",
    indices = [Index(value = ["name"], unique = false)],
)
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val general: Int,
    val redDot: Int,
    val x2Scope: Int,
    val x4Scope: Int,
    val awmScope: Int,
    val freeLook: Int,
    val createdAtEpochSeconds: Long,
)

/** One manual match-log entry (docs/PRODUCT_SPEC.md 5.8). */
@Entity(tableName = "matches", indices = [Index(value = ["playedAtEpochSeconds"])])
data class MatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playedAtEpochSeconds: Long,
    val mode: String,
    val kills: Int,
    val headshots: Int?,
    val damage: Int?,
    val placement: Int?,
    val outcome: String?,
    val notes: String,
)

/** One finished aim-training session (docs/PRODUCT_SPEC.md 5.2). */
@Entity(tableName = "training_sessions", indices = [Index(value = ["startedAtEpochSeconds"])])
data class TrainingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAtEpochSeconds: Long,
    val difficulty: String,
    val score: Int,
    val accuracyPercent: Int,
    val hits: Int,
    val misses: Int,
    val averageReactionMs: Int,
    val bestReactionMs: Int,
    val durationSeconds: Int,
)

/** Completed guide lesson (docs/PRODUCT_SPEC.md 5.3). */
@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val completedAtEpochSeconds: Long,
)
