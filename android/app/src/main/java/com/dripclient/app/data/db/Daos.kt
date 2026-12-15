package com.dripclient.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY createdAtEpochSeconds ASC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets ORDER BY createdAtEpochSeconds ASC")
    suspend fun all(): List<PresetEntity>

    @Query("SELECT * FROM presets WHERE id = :id")
    suspend fun byId(id: Long): PresetEntity?

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM presets WHERE LOWER(name) = LOWER(:name) AND id != :excludeId")
    suspend fun countWithName(name: String, excludeId: Long): Int

    @Insert
    suspend fun insert(entity: PresetEntity): Long

    @Update
    suspend fun update(entity: PresetEntity)

    @Delete
    suspend fun delete(entity: PresetEntity)
}

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches ORDER BY playedAtEpochSeconds DESC")
    fun observeAll(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches ORDER BY playedAtEpochSeconds DESC")
    suspend fun all(): List<MatchEntity>

    @Query("SELECT * FROM matches WHERE id = :id")
    suspend fun byId(id: Long): MatchEntity?

    @Insert
    suspend fun insert(entity: MatchEntity): Long

    @Update
    suspend fun update(entity: MatchEntity)

    @Query("DELETE FROM matches WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface TrainingSessionDao {
    @Query("SELECT * FROM training_sessions ORDER BY startedAtEpochSeconds ASC")
    fun observeAll(): Flow<List<TrainingSessionEntity>>

    @Query("SELECT * FROM training_sessions ORDER BY startedAtEpochSeconds ASC")
    suspend fun all(): List<TrainingSessionEntity>

    @Query("SELECT MAX(score) FROM training_sessions")
    suspend fun personalBestScore(): Int?

    @Query("SELECT MIN(bestReactionMs) FROM training_sessions WHERE bestReactionMs > 0")
    suspend fun bestReactionMs(): Int?

    @Insert
    suspend fun insert(entity: TrainingSessionEntity): Long
}

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress")
    fun observeAll(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    suspend fun all(): List<LessonProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markComplete(entity: LessonProgressEntity)

    @Query("DELETE FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun clear(lessonId: String)
}
