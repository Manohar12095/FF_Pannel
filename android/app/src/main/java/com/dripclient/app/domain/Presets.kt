package com.dripclient.app.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Sensitivity fields are data-driven from this single list (docs/PRODUCT_SPEC.md 5.1). */
enum class SensitivityField(val label: String, val jsonName: String) {
    GENERAL("General", "general"),
    RED_DOT("Red Dot", "redDot"),
    X2_SCOPE("2x Scope", "x2Scope"),
    X4_SCOPE("4x Scope", "x4Scope"),
    AWM_SCOPE("AWM Scope", "awmScope"),
    FREE_LOOK("Free Look", "freeLook"),
}

data class PresetValues(private val byField: Map<SensitivityField, Int>) {
    operator fun get(field: SensitivityField): Int = byField[field] ?: DEFAULT_VALUE

    fun asMap(): Map<SensitivityField, Int> = SensitivityField.entries.associateWith { this[it] }

    companion object {
        const val DEFAULT_VALUE = 50

        fun of(vararg pairs: Pair<SensitivityField, Int>): PresetValues {
            val map = pairs.associate { (field, value) -> field to value.coerceIn(0, 100) }
            return PresetValues(map)
        }
    }
}

data class SensitivityPreset(
    val id: Long,
    val name: String,
    val values: PresetValues,
    val isBuiltIn: Boolean,
    val isActive: Boolean,
)

/** Built-in starter profiles, read-only and labelled "Starter profile" (docs/PRODUCT_SPEC.md 5.1). */
object BuiltInPresets {
    val all: List<SensitivityPreset> = listOf(
        SensitivityPreset(
            id = -1L,
            name = "Balanced",
            values = PresetValues.of(
                SensitivityField.GENERAL to 60,
                SensitivityField.RED_DOT to 55,
                SensitivityField.X2_SCOPE to 50,
                SensitivityField.X4_SCOPE to 45,
                SensitivityField.AWM_SCOPE to 40,
                SensitivityField.FREE_LOOK to 50,
            ),
            isBuiltIn = true,
            isActive = false,
        ),
        SensitivityPreset(
            id = -2L,
            name = "Precision",
            values = PresetValues.of(
                SensitivityField.GENERAL to 45,
                SensitivityField.RED_DOT to 40,
                SensitivityField.X2_SCOPE to 38,
                SensitivityField.X4_SCOPE to 34,
                SensitivityField.AWM_SCOPE to 30,
                SensitivityField.FREE_LOOK to 40,
            ),
            isBuiltIn = true,
            isActive = false,
        ),
        SensitivityPreset(
            id = -3L,
            name = "Fast Flick",
            values = PresetValues.of(
                SensitivityField.GENERAL to 78,
                SensitivityField.RED_DOT to 72,
                SensitivityField.X2_SCOPE to 66,
                SensitivityField.X4_SCOPE to 60,
                SensitivityField.AWM_SCOPE to 52,
                SensitivityField.FREE_LOOK to 60,
            ),
            isBuiltIn = true,
            isActive = false,
        ),
        SensitivityPreset(
            id = -4L,
            name = "Scope Focus",
            values = PresetValues.of(
                SensitivityField.GENERAL to 55,
                SensitivityField.RED_DOT to 50,
                SensitivityField.X2_SCOPE to 56,
                SensitivityField.X4_SCOPE to 52,
                SensitivityField.AWM_SCOPE to 48,
                SensitivityField.FREE_LOOK to 45,
            ),
            isBuiltIn = true,
            isActive = false,
        ),
    )

    fun find(id: Long): SensitivityPreset? = all.firstOrNull { it.id == id }
}

@Serializable
private data class PresetJson(
    val format: String = PresetValidator.FORMAT,
    val name: String,
    @SerialName("values") val values: PresetValuesJson,
)

@Serializable
private data class PresetValuesJson(
    val general: Int = PresetValues.DEFAULT_VALUE,
    val redDot: Int = PresetValues.DEFAULT_VALUE,
    val x2Scope: Int = PresetValues.DEFAULT_VALUE,
    val x4Scope: Int = PresetValues.DEFAULT_VALUE,
    val awmScope: Int = PresetValues.DEFAULT_VALUE,
    val freeLook: Int = PresetValues.DEFAULT_VALUE,
)

sealed interface ImportResult {
    data class Success(val name: String, val values: PresetValues) : ImportResult
    data class Failure(val reason: String) : ImportResult
}

/**
 * Preset math and import/export. Invalid JSON must never crash the app (docs/PRODUCT_SPEC.md 5.1 AC).
 */
object PresetValidator {
    const val FORMAT = "drip.preset.v1"
    const val MAX_PRESETS = 50
    const val MAX_NAME_LENGTH = 24

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun clampValue(value: Int): Int = value.coerceIn(0, 100)

    fun nameProblem(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Enter a name."
            trimmed.length > MAX_NAME_LENGTH -> "Use at most $MAX_NAME_LENGTH characters."
            else -> null
        }
    }

    fun canAdd(existingCustomCount: Int): Boolean = existingCustomCount < MAX_PRESETS

    fun exportJson(name: String, values: PresetValues): String {
        val payload = PresetJson(
            name = name.trim().take(MAX_NAME_LENGTH),
            values = PresetValuesJson(
                general = clampValue(values[SensitivityField.GENERAL]),
                redDot = clampValue(values[SensitivityField.RED_DOT]),
                x2Scope = clampValue(values[SensitivityField.X2_SCOPE]),
                x4Scope = clampValue(values[SensitivityField.X4_SCOPE]),
                awmScope = clampValue(values[SensitivityField.AWM_SCOPE]),
                freeLook = clampValue(values[SensitivityField.FREE_LOOK]),
            ),
        )
        return json.encodeToString(PresetJson.serializer(), payload)
    }

    fun importJson(text: String): ImportResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ImportResult.Failure("Paste a preset JSON first.")
        val payload = try {
            json.decodeFromString(PresetJson.serializer(), trimmed)
        } catch (error: Exception) {
            return ImportResult.Failure("That is not a DRIP preset JSON.")
        }
        if (!payload.format.equals(FORMAT, ignoreCase = true) && payload.format.isNotBlank()) {
            return ImportResult.Failure("Unsupported preset format.")
        }
        val nameProblem = nameProblem(payload.name)
        if (nameProblem != null) return ImportResult.Failure(nameProblem)
        val values = PresetValues.of(
            SensitivityField.GENERAL to payload.values.general,
            SensitivityField.RED_DOT to payload.values.redDot,
            SensitivityField.X2_SCOPE to payload.values.x2Scope,
            SensitivityField.X4_SCOPE to payload.values.x4Scope,
            SensitivityField.AWM_SCOPE to payload.values.awmScope,
            SensitivityField.FREE_LOOK to payload.values.freeLook,
        )
        return ImportResult.Success(payload.name.trim(), values)
    }
}
