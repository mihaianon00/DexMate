package io.github.mihaianon00.dexmate.core

/** mg/dL per mmol/L, as on desktop. */
const val MGDL_PER_MMOL = 18.0

enum class GlucoseUnit { MGDL, MMOL }

/** A value in mg/dL expressed in [unit]. */
fun toUnit(mgdl: Double, unit: GlucoseUnit): Double =
    if (unit == GlucoseUnit.MGDL) mgdl else mgdl / MGDL_PER_MMOL
