package com.dripclient.app.domain

/** Crosshair parameter ranges (docs/PRODUCT_SPEC.md 5.5). Pure, unit-tested. */
object CrosshairSpec {
    const val SIZE_MIN_DP = 8
    const val SIZE_MAX_DP = 96
    const val SIZE_DEFAULT_DP = 32

    const val THICKNESS_MIN_DP = 1
    const val THICKNESS_MAX_DP = 6
    const val THICKNESS_DEFAULT_DP = 2

    const val GAP_MIN_DP = 0
    const val GAP_MAX_DP = 20
    const val GAP_DEFAULT_DP = 4

    const val OPACITY_MIN = 0.2f
    const val OPACITY_MAX = 0.8f
    const val OPACITY_DEFAULT = 0.8f

    const val OFFSET_MIN_DP = -40
    const val OFFSET_MAX_DP = 40

    const val DEFAULT_COLOR = 0xFFB026FF.toInt()

    /** Eight preset swatches + CUSTOM. */
    val PRESET_COLORS: List<Int> = listOf(
        0xFFB026FF.toInt(), // Neon Purple
        0xFF00E5FF.toInt(), // Cyan
        0xFF39FF14.toInt(), // Lime
        0xFFFF3B30.toInt(), // Red
        0xFFFFD60A.toInt(), // Yellow
        0xFFFFFFFF.toInt(), // White
        0xFF00FF9D.toInt(), // Mint
        0xFFFF4FD8.toInt(), // Magenta
    )

    fun clampSize(value: Int): Int = value.coerceIn(SIZE_MIN_DP, SIZE_MAX_DP)

    fun clampThickness(value: Int): Int = value.coerceIn(THICKNESS_MIN_DP, THICKNESS_MAX_DP)

    fun clampGap(value: Int): Int = value.coerceIn(GAP_MIN_DP, GAP_MAX_DP)

    fun clampOpacity(value: Float): Float = value.coerceIn(OPACITY_MIN, OPACITY_MAX)

    fun clampOffset(value: Int): Int = value.coerceIn(OFFSET_MIN_DP, OFFSET_MAX_DP)

    /** `#RRGGBB` or `#AARRGGBB` (the leading `#` is required); returns null for anything else. */
    fun parseHexColor(text: String): Int? {
        val trimmed = text.trim()
        if (!trimmed.startsWith("#")) return null
        val cleaned = trimmed.removePrefix("#")
        if (cleaned.isEmpty() || cleaned.any { it !in "0123456789abcdefABCDEF" }) return null
        return when (cleaned.length) {
            6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
            8 -> cleaned.toLong(16).toInt()
            else -> null
        }
    }

    fun toHex(color: Int): String = "#%06X".format(color and 0xFFFFFF)

    /** Hue/saturation/brightness (0..1 each) to ARGB, fully opaque. */
    fun hsvToColor(hue: Float, saturation: Float, brightness: Float): Int {
        val hsv = floatArrayOf(
            (hue.coerceIn(0f, 1f)) * 360f,
            saturation.coerceIn(0f, 1f),
            brightness.coerceIn(0f, 1f),
        )
        return android.graphics.Color.HSVToColor(0xFF, hsv)
    }

    /** ARGB to hue/saturation/brightness triple (0..1 each). */
    fun colorToHsv(color: Int): FloatArray {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        return floatArrayOf(hsv[0] / 360f, hsv[1], hsv[2])
    }
}
