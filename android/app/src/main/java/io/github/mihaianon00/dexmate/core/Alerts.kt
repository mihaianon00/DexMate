package io.github.mihaianon00.dexmate.core

import kotlin.math.roundToInt

/** Target range, stored in mmol/L like desktop (default 3.9–12.0). */
data class Range(val lowMmol: Double = 3.9, val highMmol: Double = 12.0) {
    /** The range in [u]: whole numbers in mg/dL (70–216 by default), one decimal in mmol/L. */
    fun inUnit(u: GlucoseUnit): Pair<Double, Double> = when (u) {
        GlucoseUnit.MGDL -> (lowMmol * MGDL_PER_MMOL).roundToInt().toDouble() to (highMmol * MGDL_PER_MMOL).roundToInt().toDouble()
        GlucoseUnit.MMOL -> round1(lowMmol) to round1(highMmol)
    }
}

enum class Level { LOW, HIGH }

private fun round1(v: Double) = (v * 10).roundToInt() / 10.0

/** Below or above the range, judged on the value as shown in [unit]; null when in range. */
fun levelOf(mgdl: Double, range: Range, unit: GlucoseUnit): Level? {
    val shown = toUnit(mgdl, unit).let { if (unit == GlucoseUnit.MGDL) it.roundToInt().toDouble() else round1(it) }
    val (low, high) = range.inUnit(unit)
    return when {
        shown < low -> Level.LOW
        shown > high -> Level.HIGH
        else -> null
    }
}

/** One alert per out-of-range reading (as desktop's _last_alert_time), none while snoozed. */
fun shouldAlert(readingMs: Long, level: Level?, lastAlertedReadingMs: Long?, snoozedUntilMs: Long, nowMs: Long): Boolean =
    level != null && readingMs != lastAlertedReadingMs && nowMs >= snoozedUntilMs
