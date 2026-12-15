package com.dripclient.app.util

import java.time.ZoneId

/** Injectable time source so license and progress rules can be unit-tested. */
interface Clock {
    fun nowEpochSeconds(): Long
    fun zone(): ZoneId
}

object SystemClock : Clock {
    override fun nowEpochSeconds(): Long = System.currentTimeMillis() / 1000L
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
