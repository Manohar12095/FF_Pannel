package com.dripclient.app.data.guide

import android.content.Context
import android.util.Log
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GuideDrill(
    val title: String,
    val checklist: List<String>,
)

@Serializable
data class GuideLesson(
    val id: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val drill: GuideDrill,
    val estimatedMinutes: Int,
)

@Serializable
private data class GuideFile(
    @SerialName("format") val format: String = FORMAT,
    val lessons: List<GuideLesson> = emptyList(),
) {
    companion object {
        const val FORMAT = "drip.guide.v1"
        const val MIN_STEPS = 3
        const val MAX_STEPS = 5
        const val MAX_SUMMARY = 280
    }
}

/**
 * Lessons come from `assets/guide/headshot_guide.json` (docs/ARCHITECTURE.md 5).
 * Invalid or missing content never crashes the app: it logs and yields an empty list.
 */
class GuideRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cache: List<GuideLesson>? = null

    fun lessons(): List<GuideLesson> {
        cache?.let { return it }
        val loaded = load()
        cache = loaded
        return loaded
    }

    fun lesson(id: String): GuideLesson? = lessons().firstOrNull { it.id == id }

    private fun load(): List<GuideLesson> = try {
        val text = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        val file = json.decodeFromString(GuideFile.serializer(), text)
        val valid = file.lessons.filter { lesson ->
            lesson.id.isNotBlank() &&
                lesson.title.isNotBlank() &&
                lesson.summary.length <= GuideFile.MAX_SUMMARY &&
                lesson.steps.size in GuideFile.MIN_STEPS..GuideFile.MAX_STEPS &&
                lesson.drill.checklist.isNotEmpty() &&
                lesson.estimatedMinutes > 0
        }
        if (valid.size != file.lessons.size) {
            Log.w(TAG, "guide: dropped ${file.lessons.size - valid.size} invalid lesson(s)")
        }
        valid
    } catch (error: Exception) {
        Log.e(TAG, "guide asset unreadable", error)
        emptyList()
    }

    private companion object {
        const val TAG = "DripGuide"
        const val ASSET = "guide/headshot_guide.json"
    }
}
