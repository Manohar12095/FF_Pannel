package com.dripclient.app.overlay

import android.content.Context

/**
 * Tiny synchronous store for window geometry (px). Written only when a gesture ends.
 * Keys carry an orientation suffix: _p (portrait) or _l (landscape).
 */
class OverlayGeometryStore(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("overlay_geometry", Context.MODE_PRIVATE)

    fun has(key: String): Boolean = sp.contains(key)

    fun int(key: String, default: Int): Int = sp.getInt(key, default)

    fun putInts(vararg pairs: Pair<String, Int>) {
        val editor = sp.edit()
        pairs.forEach { (k, v) -> editor.putInt(k, v) }
        editor.apply()
    }
}
