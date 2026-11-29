package com.fincip.nativeapp.data

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure logic for the "Vault dial" lock: a safe-style combination. The dial has [TICKS] notches and the code is
 * [STEPS] numbers entered by turning it clockwise, then counter-clockwise, and so on, each time past at least
 * [MIN_TURN] degrees. The code is just the numbers joined by dashes; AppLock hashes it like any other secret.
 */
object VaultDial {
    const val TICKS = 60
    const val STEPS = 4
    const val MIN_TURN = 120f

    /** Notch under the pointer for a dial rotated [deg] degrees clockwise. */
    fun numberAt(deg: Float): Int {
        val n = (deg / 360f * TICKS).roundToInt() % TICKS
        return if (n < 0) n + TICKS else n
    }

    /** Step 0 (and every even step) must be turned clockwise, odd steps counter-clockwise. */
    fun clockwise(step: Int) = step % 2 == 0

    /** [turned] = signed degrees since the last lock-in (clockwise positive). */
    fun directionOk(step: Int, turned: Float): Boolean =
        abs(turned) >= MIN_TURN && (turned > 0) == clockwise(step)

    fun encode(numbers: List<Int>): String = numbers.joinToString("-")

    fun valid(code: String): Boolean {
        val n = code.split("-").mapNotNull { it.toIntOrNull() }
        return n.size == STEPS && n.all { it in 0 until TICKS }
    }

    /** Shortest signed angle from [a] to [b] in degrees, in (-180, 180]. */
    fun angleDelta(a: Float, b: Float): Float {
        var d = (b - a) % 360f
        if (d > 180f) d -= 360f
        if (d <= -180f) d += 360f
        return d
    }
}
