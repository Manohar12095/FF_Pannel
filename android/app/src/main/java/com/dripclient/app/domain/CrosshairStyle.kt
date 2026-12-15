package com.dripclient.app.domain

/** Crosshair styles, docs/PRODUCT_SPEC.md 5.5. Pure enum so settings and tests avoid Compose/View types. */
enum class CrosshairStyle(val label: String) {
    DOT("Dot"),
    CROSS("Cross"),
    CROSS_GAP("Cross Gap"),
    CIRCLE("Circle"),
    T_SHAPE("T Shape"),
}
