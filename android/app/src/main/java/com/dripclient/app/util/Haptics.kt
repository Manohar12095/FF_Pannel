package com.dripclient.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Short confirmation tap. Never throws: vibration is a nice-to-have, not a feature.
 * The [Vibrator] and both effects are resolved once per process, so a tap allocates nothing.
 */
object Haptics {
    private const val LIGHT_MS = 12L
    private const val HIT_MS = 18L
    private const val LIGHT_AMPLITUDE = 90
    private const val HIT_AMPLITUDE = 130

    @Volatile
    private var cached: Vibrator? = null
    private var lightEffect: VibrationEffect? = null
    private var hitEffect: VibrationEffect? = null

    fun light(context: Context, enabled: Boolean) = vibrate(context, enabled) {
        lightEffect ?: VibrationEffect.createOneShot(LIGHT_MS, LIGHT_AMPLITUDE).also { lightEffect = it }
    }

    fun hit(context: Context, enabled: Boolean) = vibrate(context, enabled) {
        hitEffect ?: VibrationEffect.createOneShot(HIT_MS, HIT_AMPLITUDE).also { hitEffect = it }
    }

    private inline fun vibrate(context: Context, enabled: Boolean, effect: () -> VibrationEffect) {
        if (!enabled) return
        try {
            val vibrator = vibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(effect())
        } catch (_: Exception) {
            // Ignore: haptics must never break a tap.
        }
    }

    private fun vibrator(context: Context): Vibrator? {
        cached?.let { return it }
        val appContext = context.applicationContext
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        cached = resolved
        return resolved
    }
}
