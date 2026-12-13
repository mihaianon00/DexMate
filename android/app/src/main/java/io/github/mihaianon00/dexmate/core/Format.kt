package io.github.mihaianon00.dexmate.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Glucose value as shown: whole mg/dL, one decimal for mmol/L. */
fun formatValue(v: Double, unit: GlucoseUnit): String =
    if (unit == GlucoseUnit.MGDL) v.roundToInt().toString() else String.format(Locale.US, "%.1f", v)

/** Change since the previous reading, e.g. "-2" (mg/dL) or "+0.3" (mmol/L); zero carries no sign. */
fun formatDelta(d: Double?, unit: GlucoseUnit): String {
    if (d == null) return ""
    if (unit == GlucoseUnit.MGDL) {
        val r = d.roundToInt()
        return if (r == 0) "0" else String.format(Locale.US, "%+d", r)
    }
    val r = (d * 10).roundToInt() / 10.0
    return if (abs(r) < 0.05) "0.0" else String.format(Locale.US, "%+.1f", r)
}

/** Whole minutes since the reading; never negative (uploader clock ahead of ours). */
fun ageMinutes(readingMs: Long, nowMs: Long): Int =
    ((nowMs - readingMs) / 60_000).coerceAtLeast(0).toInt()

private val ARROWS = mapOf(
    "DoubleUp" to "↑↑",
    "SingleUp" to "↑",
    "FortyFiveUp" to "↗",
    "Flat" to "→",
    "FortyFiveDown" to "↘",
    "SingleDown" to "↓",
    "DoubleDown" to "↓↓",
)

/** Trend arrow for a Nightscout `direction`; "?" when it is missing or not computable. */
fun arrowFor(direction: String?): String = ARROWS[direction] ?: "?"

/** The desktop widget's colours (dexmate_view.py), as ARGB. */
object Colors {
    const val BG = 0xFF141414.toInt()
    const val OUTLINE = 0xFF3A3A3A.toInt()
    const val FG = 0xFFFFFFFF.toInt()
    const val HIGH = 0xFFFF9F1A.toInt()
    const val LOW = 0xFFFF4D4D.toInt()
    const val MUTED = 0xFF9A9A9A.toInt()
}

fun valueColor(v: Double, low: Double, high: Double): Int = when {
    v < low -> Colors.LOW
    v > high -> Colors.HIGH
    else -> Colors.FG
}

fun trendColor(arrow: String): Int = when (arrow) {
    "↑↑", "↓↓" -> Colors.LOW
    "↑", "↓" -> Colors.HIGH
    "→", "↗", "↘" -> Colors.FG
    else -> Colors.MUTED
}
