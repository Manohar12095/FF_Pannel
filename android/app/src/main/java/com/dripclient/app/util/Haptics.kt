package com.dripclient.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Short confirmation tap. Never throws: vibration is a nice-to-have, not a feature. */
object Haptics {
    private const val LIGHT_MS = 12L
    private const val HIT_MS = 18L

    fun light(context: Context, enabled: Boolean) = vibrate(context, enabled, LIGHT_MS, 90)

    fun hit(context: Context, enabled: Boolean) = vibrate(context, enabled, HIT_MS, 130)

    private fun vibrate(context: Context, enabled: Boolean, durationMs: Long, amplitude: Int) {
        if (!enabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Ignore: haptics must never break a tap.
        }
    }
}
