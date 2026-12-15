package com.dripclient.app.domain

/**
 * License key format, mirroring the backend rules in `backend/src/domain/keys.ts`
 * (docs/PRODUCT_SPEC.md section 6): Crockford base32, no I, L, O, U.
 */
object KeyFormat {
    const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    const val PREFIX = "DRIP"
    const val GROUPS = 4
    const val GROUP_LENGTH = 4
    const val KEY_LENGTH = GROUPS * GROUP_LENGTH

    private val normalizedRegex = Regex("^DRIP(-[0-9A-HJKMNP-TV-Z]{4}){4}$")

    /**
     * Normalizes user input: case, spaces, dashes, O→0, I/L→1.
     * Returns null when the result cannot be a license key.
     */
    fun normalize(input: String): String? {
        val cleaned = input
            .uppercase()
            .filter { it in '0'..'9' || it in 'A'..'Z' }
            .removePrefix(PREFIX)
            .replace('O', '0')
            .replace('I', '1')
            .replace('L', '1')
        if (cleaned.length != KEY_LENGTH) return null
        if (cleaned.any { it !in ALPHABET }) return null
        val groups = (0 until GROUPS).map { index ->
            cleaned.substring(index * GROUP_LENGTH, (index + 1) * GROUP_LENGTH)
        }
        return "DRIP-${groups.joinToString("-")}"
    }

    fun isValid(input: String): Boolean = normalize(input) != null

    fun isValidNormalized(input: String): Boolean = normalizedRegex.matches(input)

    /** Live formatting for the activation text field; never throws away typed characters. */
    fun formatWhileTyping(input: String): String {
        val cleaned = input
            .uppercase()
            .filter { it in '0'..'9' || it in 'A'..'Z' }
            .replace('O', '0')
            .replace('I', '1')
            .replace('L', '1')
            .removePrefix(PREFIX)
            .take(KEY_LENGTH)
        if (cleaned.isEmpty()) return ""
        return buildString {
            append(PREFIX)
            cleaned.chunked(GROUP_LENGTH).forEach { group ->
                append('-')
                append(group)
            }
        }
    }
}
