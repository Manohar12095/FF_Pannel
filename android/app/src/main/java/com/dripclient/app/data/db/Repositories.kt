package com.dripclient.app.data.db

import androidx.room.withTransaction
import com.dripclient.app.data.settings.SettingsRepository
import com.dripclient.app.domain.BuiltInPresets
import com.dripclient.app.domain.LessonCompletionPoint
import com.dripclient.app.domain.MatchMode
import com.dripclient.app.domain.MatchOutcome
import com.dripclient.app.domain.MatchRecord
import com.dripclient.app.domain.PresetValidator
import com.dripclient.app.domain.PresetValues
import com.dripclient.app.domain.SensitivityField
import com.dripclient.app.domain.SensitivityPreset
import com.dripclient.app.domain.TrainingSessionPoint
import com.dripclient.app.util.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

enum class PresetSaveError { EMPTY_NAME, NAME_TOO_LONG, LIMIT_REACHED, DUPLICATE_NAME, NOT_FOUND }

/** Custom presets in Room; built-ins come from [BuiltInPresets] and are never stored. */
class PresetRepository(
    private val dao: PresetDao,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    fun observeAll(): Flow<List<SensitivityPreset>> =
        combine(dao.observeAll(), settings.settings) { rows, state ->
            val custom = rows.map { it.toDomain(isActive = it.id == state.activePresetId) }
            val builtIns = BuiltInPresets.all.map { preset ->
                preset.copy(isActive = preset.id == state.activePresetId)
            }
            builtIns + custom
        }

    suspend fun customPresets(): List<SensitivityPreset> =
        dao.all().map { it.toDomain(isActive = false) }

    suspend fun byId(id: Long): SensitivityPreset? {
        BuiltInPresets.find(id)?.let { return it }
        return dao.byId(id)?.toDomain(isActive = false)
    }

    suspend fun create(name: String, values: PresetValues): Result<Long> = runCatching {
        val error = validate(name, excludeId = 0L, checkingLimit = true)
        if (error != null) throw PresetValidationException(error)
        dao.insert(
            PresetEntity(
                name = name.trim(),
                general = values[SensitivityField.GENERAL],
                redDot = values[SensitivityField.RED_DOT],
                x2Scope = values[SensitivityField.X2_SCOPE],
                x4Scope = values[SensitivityField.X4_SCOPE],
                awmScope = values[SensitivityField.AWM_SCOPE],
                freeLook = values[SensitivityField.FREE_LOOK],
                createdAtEpochSeconds = clock.nowEpochSeconds(),
            ),
        )
    }

    suspend fun update(id: Long, name: String, values: PresetValues): Result<Unit> = runCatching {
        val existing = dao.byId(id) ?: throw PresetValidationException(PresetSaveError.NOT_FOUND)
        val error = validate(name, excludeId = id, checkingLimit = false)
        if (error != null) throw PresetValidationException(error)
        dao.update(
            existing.copy(
                name = name.trim(),
                general = values[SensitivityField.GENERAL],
                redDot = values[SensitivityField.RED_DOT],
                x2Scope = values[SensitivityField.X2_SCOPE],
                x4Scope = values[SensitivityField.X4_SCOPE],
                awmScope = values[SensitivityField.AWM_SCOPE],
                freeLook = values[SensitivityField.FREE_LOOK],
            ),
        )
    }

    suspend fun delete(id: Long) {
        dao.byId(id)?.let { dao.delete(it) }
        settings.update { s -> if (s.activePresetId == id) s.copy(activePresetId = BuiltInPresets.all.first().id) else s }
    }

    suspend fun setActive(id: Long) {
        settings.update { it.copy(activePresetId = id) }
    }

    /** Copy a built-in (or any preset) into an editable custom preset. */
    suspend fun duplicate(source: SensitivityPreset, name: String): Result<Long> =
        create(name.ifBlank { source.name }, source.values)

    private suspend fun validate(name: String, excludeId: Long, checkingLimit: Boolean): PresetSaveError? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> PresetSaveError.EMPTY_NAME
            trimmed.length > PresetValidator.MAX_NAME_LENGTH -> PresetSaveError.NAME_TOO_LONG
            checkingLimit && !PresetValidator.canAdd(dao.count()) -> PresetSaveError.LIMIT_REACHED
            dao.countWithName(trimmed, excludeId) > 0 -> PresetSaveError.DUPLICATE_NAME
            else -> null
        }
    }

    private fun PresetEntity.toDomain(isActive: Boolean): SensitivityPreset = SensitivityPreset(
        id = id,
        name = name,
        values = PresetValues.of(
            SensitivityField.GENERAL to general,
            SensitivityField.RED_DOT to redDot,
            SensitivityField.X2_SCOPE to x2Scope,
            SensitivityField.X4_SCOPE to x4Scope,
            SensitivityField.AWM_SCOPE to awmScope,
            SensitivityField.FREE_LOOK to freeLook,
        ),
        isBuiltIn = false,
        isActive = isActive,
    )
}

class PresetValidationException(val error: PresetSaveError) : Exception(error.name)

/** Manual match logbook. */
class MatchRepository(
    private val dao: MatchDao,
    private val clock: Clock,
) {
    fun observeAll(): Flow<List<MatchRecord>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun all(): List<MatchRecord> = dao.all().map { it.toDomain() }

    suspend fun byId(id: Long): MatchRecord? = dao.byId(id)?.toDomain()

    suspend fun save(record: MatchRecord): Long {
        val entity = record.toEntity()
        return if (record.id == 0L) {
            dao.insert(entity.copy(playedAtEpochSeconds = entity.playedAtEpochSeconds.orFallbackIfUnset(clock.nowEpochSeconds())))
        } else {
            dao.update(entity.copy(id = record.id, playedAtEpochSeconds = record.playedAtEpochSeconds))
            record.id
        }
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    private fun Long.orFallbackIfUnset(fallback: Long): Long = if (this <= 0L) fallback else this

    private fun MatchEntity.toDomain(): MatchRecord = MatchRecord(
        id = id,
        playedAtEpochSeconds = playedAtEpochSeconds,
        mode = MatchMode.entries.firstOrNull { it.name == mode } ?: MatchMode.OTHER,
        kills = kills,
        headshots = headshots,
        damage = damage,
        placement = placement,
        outcome = outcome?.let { name -> MatchOutcome.entries.firstOrNull { it.name == name } },
        notes = notes,
    )

    private fun MatchRecord.toEntity(): MatchEntity = MatchEntity(
        id = id,
        playedAtEpochSeconds = playedAtEpochSeconds,
        mode = mode.name,
        kills = kills,
        headshots = headshots,
        damage = damage,
        placement = placement,
        outcome = outcome?.name,
        notes = notes,
    )
}

/** Training sessions. */
class TrainingRepository(
    private val dao: TrainingSessionDao,
    private val clock: Clock,
) {
    fun observePoints(): Flow<List<TrainingSessionPoint>> = dao.observeAll().map { rows ->
        rows.map {
            TrainingSessionPoint(
                startedAtEpochSeconds = it.startedAtEpochSeconds,
                score = it.score,
                bestReactionMs = it.bestReactionMs,
                durationSeconds = it.durationSeconds,
            )
        }
    }

    suspend fun points(): List<TrainingSessionPoint> = dao.all().map {
        TrainingSessionPoint(
            startedAtEpochSeconds = it.startedAtEpochSeconds,
            score = it.score,
            bestReactionMs = it.bestReactionMs,
            durationSeconds = it.durationSeconds,
        )
    }

    suspend fun save(
        difficulty: String,
        score: Int,
        accuracyPercent: Int,
        hits: Int,
        misses: Int,
        averageReactionMs: Int,
        bestReactionMs: Int,
        durationSeconds: Int,
        startedAtEpochSeconds: Long = clock.nowEpochSeconds(),
    ) {
        dao.insert(
            TrainingSessionEntity(
                startedAtEpochSeconds = startedAtEpochSeconds,
                difficulty = difficulty,
                score = score,
                accuracyPercent = accuracyPercent,
                hits = hits,
                misses = misses,
                averageReactionMs = averageReactionMs,
                bestReactionMs = bestReactionMs,
                durationSeconds = durationSeconds,
            ),
        )
    }

    suspend fun personalBestScore(): Int = dao.personalBestScore() ?: 0

    suspend fun bestReactionMs(): Int = dao.bestReactionMs() ?: 0
}

/** Completed guide lessons. */
class LessonRepository(private val dao: LessonProgressDao) {
    fun observeCompleted(): Flow<Set<String>> = dao.observeAll().map { rows -> rows.map { it.lessonId }.toSet() }

    fun observePoints(): Flow<List<LessonCompletionPoint>> = dao.observeAll().map { rows ->
        rows.map { LessonCompletionPoint(lessonId = it.lessonId, completedAtEpochSeconds = it.completedAtEpochSeconds) }
    }

    suspend fun completed(): List<LessonCompletionPoint> = dao.all().map {
        LessonCompletionPoint(lessonId = it.lessonId, completedAtEpochSeconds = it.completedAtEpochSeconds)
    }

    suspend fun markComplete(lessonId: String, atEpochSeconds: Long) {
        dao.markComplete(LessonProgressEntity(lessonId, atEpochSeconds))
    }

    suspend fun clear(lessonId: String) = dao.clear(lessonId)
}

/** Kept for call sites that need a transaction across DAOs. */
suspend fun DripDatabase.inTransaction(block: suspend () -> Unit) {
    withTransaction { block() }
}
