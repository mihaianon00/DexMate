package io.github.mihaianon00.dexmate.core

enum class Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

enum class BoxSize { SMALL, MEDIUM, LARGE }

data class Settings(
    val url: String?,
    val secret: String?,
    val unit: GlucoseUnit = GlucoseUnit.MGDL,
    val range: Range = Range(),
    val corner: Corner = Corner.TOP_RIGHT,
    val size: BoxSize = BoxSize.MEDIUM,
    val visible: Boolean = true,
    val sound: Boolean = true,
    val prediction: Boolean = true,
    val snoozedUntilMs: Long = 0,
)

/** Range typed in [unit] ("," or "." as decimal mark); null unless two numbers with low < high. */
fun parseRange(lowText: String, highText: String, unit: GlucoseUnit): Range? {
    val low = lowText.trim().replace(',', '.').toDoubleOrNull() ?: return null
    val high = highText.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (low >= high) return null
    val factor = if (unit == GlucoseUnit.MGDL) MGDL_PER_MMOL else 1.0
    return Range(low / factor, high / factor)
}

/** The range as the settings fields show it in [unit]. */
fun rangeText(range: Range, unit: GlucoseUnit): Pair<String, String> {
    val (low, high) = range.inUnit(unit)
    return formatValue(low, unit) to formatValue(high, unit)
}
