package com.dripclient.app.ui.nav

/** All Compose Navigation routes (docs/ARCHITECTURE.md 7). No deep links: only the overlay intent. */
object Routes {
    const val ACTIVATION = "activation"
    const val HOME = "home"
    const val PRESETS = "presets"
    const val PRESET_DETAIL = "preset/{id}"
    const val TRAINING = "training"
    const val GUIDE = "guide"
    const val GUIDE_DETAIL = "guide/{lessonId}"
    const val HUD = "hud"
    const val CROSSHAIR = "crosshair"
    const val DISPLAY = "display"
    const val PROFILE = "profile"
    const val MATCHES = "matches"
    const val MATCH_EDIT = "match/{id}"
    const val PROGRESS = "progress"
    const val SAFETY = "safety"
    const val SETTINGS = "settings"
    const val HELP = "help"

    const val ARG_ID = "id"
    const val ARG_LESSON_ID = "lessonId"

    fun presetDetail(id: Long): String = "preset/$id"

    fun matchEdit(id: Long): String = "match/$id"

    fun guideDetail(lessonId: String): String = "guide/$lessonId"

    /** Routes the overlay panel may ask the Activity to open. */
    val allowedFromOverlay: Set<String> = setOf(
        PRESETS, "preset", TRAINING, GUIDE, "guide", HUD, CROSSHAIR, DISPLAY,
        PROFILE, MATCHES, PROGRESS, SAFETY, HOME, SETTINGS,
    )

    fun sanitize(route: String?): String? {
        if (route.isNullOrBlank()) return null
        val head = route.substringBefore('/')
        return if (head in allowedFromOverlay) route else null
    }
}
