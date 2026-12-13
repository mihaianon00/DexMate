package io.github.mihaianon00.dexmate.core

/** Minutes after which a reading counts as old (desktop STALE_MINUTES). */
const val STALE_MINUTES = 15

/** What the box shows, ready to draw. Localised texts (age, "la HH:mm") are made by the view. */
data class BoxState(
    val value: String,
    val valueColor: Int,
    val arrow: String,
    val arrowColor: Int,
    val delta: String,
    /** null: prediction turned off; "": not computable now (shown as "15′: –"). */
    val prediction: String?,
    val readingTimeMs: Long,
    val ageMinutes: Int,
    /** Age shown in orange: the reading is old or the last poll failed. */
    val warn: Boolean,
)

/** Box contents for [entries] (newest first); null when there is no reading. */
fun boxState(entries: List<Sgv>, settings: Settings, lastPollFailed: Boolean, nowMs: Long): BoxState? {
    val latest = entries.firstOrNull() ?: return null
    val unit = settings.unit
    val (low, high) = settings.range.inUnit(unit)
    val shownValue = formatValue(toUnit(latest.mgdl, unit), unit)
    val arrow = arrowFor(latest.direction)
    val prediction = if (!settings.prediction) null else
        predict15(entries.map { Point(it.timeMs, it.mgdl) })?.let { formatValue(toUnit(it, unit), unit) } ?: ""
    val age = ageMinutes(latest.timeMs, nowMs)
    return BoxState(
        value = shownValue,
        valueColor = valueColor(shownValue.toDouble(), low, high),
        arrow = arrow,
        arrowColor = trendColor(arrow),
        delta = formatDelta(deltaMgdl(entries)?.let { toUnit(it, unit) }, unit),
        prediction = prediction,
        readingTimeMs = latest.timeMs,
        ageMinutes = age,
        warn = lastPollFailed || age > STALE_MINUTES,
    )
}
