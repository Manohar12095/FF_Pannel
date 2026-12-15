package com.dripclient.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PresetEntity::class,
        MatchEntity::class,
        TrainingSessionEntity::class,
        LessonProgressEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class DripDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun matchDao(): MatchDao
    abstract fun trainingSessionDao(): TrainingSessionDao
    abstract fun lessonProgressDao(): LessonProgressDao

    companion object {
        private const val NAME = "drip.db"

        fun build(context: Context): DripDatabase = Room.databaseBuilder(
            context.applicationContext,
            DripDatabase::class.java,
            NAME,
        ).build()
    }
}
