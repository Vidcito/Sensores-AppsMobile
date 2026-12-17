package com.example.sensores

import kotlin.math.sqrt

class FallDetectorLogic(
    private val freeFallThreshold: Float = 3f,
    private val impactThreshold: Float = 20f,
    private val minFreeFallMs: Long = 60,
    private val impactWindowMs: Long = 1000,
    private val cooldownMs: Long = 5000,
    private val onFall: () -> Unit
) {
    private var start: Long? = null   // inicio de la caída libre
    private var ended: Long? = null   // fin de la caída libre
    private var lastFall: Long? = null

    fun process(x: Float, y: Float, z: Float, timeMs: Long) {
        lastFall?.let { if (timeMs - it < cooldownMs) return }
        val mag = sqrt(x * x + y * y + z * z)

        if (mag < freeFallThreshold) {
            if (start == null || ended != null) { start = timeMs; ended = null }
            return
        }

        val s = start ?: return
        if (ended == null) {
            if (timeMs - s < minFreeFallMs) { start = null; return }
            ended = timeMs
        }
        if (timeMs - (ended ?: timeMs) > impactWindowMs) {
            start = null; ended = null; return
        }
        if (mag > impactThreshold) {
            start = null; ended = null
            lastFall = timeMs
            onFall()
        }
    }
}