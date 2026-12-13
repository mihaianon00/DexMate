package io.github.mihaianon00.dexmate.core

/** One reading for the prediction: time (epoch ms) and value in mg/dL. */
data class Point(val timeMs: Long, val mgdl: Double)

private const val MAX_POINTS = 6
private const val MAX_GAP_MS = 15 * 60_000L
private const val HORIZON_MIN = 15.0
/** Desktop discards predictions outside 2–25 mmol/L (36–450 mg/dL). */
private val PLAUSIBLE_MGDL = 36.0..450.0

/**
 * Glucose 15 minutes after the newest reading, in mg/dL, or null when it cannot be computed.
 * Port of DexMate.py predict_glucose: an ordinary least-squares line through the newest run of
 * readings (at most 6) with no gap over 15 minutes; at least 3 readings are needed. Implausible
 * results (outside 36–450 mg/dL) are discarded, as on desktop.
 */
fun predict15(points: List<Point>): Double? {
    val newest = points.sortedBy { it.timeMs }.takeLast(MAX_POINTS)
    if (newest.isEmpty()) return null
    val segment = ArrayDeque<Point>().apply { addFirst(newest.last()) }
    for (i in newest.size - 2 downTo 0) {
        if (segment.first().timeMs - newest[i].timeMs > MAX_GAP_MS) break
        segment.addFirst(newest[i])
    }
    if (segment.size < 3) return null

    val base = segment.last().timeMs
    val xs = segment.map { (it.timeMs - base) / 60_000.0 }
    val ys = segment.map { it.mgdl }
    val meanX = xs.average()
    val meanY = ys.average()
    val sxx = xs.sumOf { (it - meanX) * (it - meanX) }
    val sxy = xs.indices.sumOf { (xs[it] - meanX) * (ys[it] - meanY) }
    val slope = if (sxx != 0.0) sxy / sxx else 0.0
    val intercept = meanY - slope * meanX
    return (slope * HORIZON_MIN + intercept).takeIf { it in PLAUSIBLE_MGDL }
}
