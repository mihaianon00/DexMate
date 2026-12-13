package io.github.mihaianon00.dexmate.core

import kotlin.math.roundToInt

/** Width:height of the desktop widget (250x90). */
private const val ASPECT = 250.0 / 90.0
private const val SAFE_MARGIN = 0.05
private const val SHIFT_PERIOD_MS = 3 * 60_000L
private val SHIFTS = intArrayOf(0, 2, 4, 6, 8, 6, 4, 2)

/** Box size in pixels: 9 / 12 / 15 % of the screen height, desktop proportions. */
fun boxSizePx(size: BoxSize, screenH: Int): Pair<Int, Int> {
    val share = when (size) {
        BoxSize.SMALL -> 0.09
        BoxSize.MEDIUM -> 0.12
        BoxSize.LARGE -> 0.15
    }
    val h = (screenH * share).roundToInt()
    return (h * ASPECT).roundToInt() to h
}

/** Top-left pixel of the box: inside the TV safe area (5 % margins), moved [shift] px towards the centre. */
fun boxOrigin(corner: Corner, boxW: Int, boxH: Int, screenW: Int, screenH: Int, shift: Int): Pair<Int, Int> {
    val mx = (screenW * SAFE_MARGIN).roundToInt()
    val my = (screenH * SAFE_MARGIN).roundToInt()
    val left = corner == Corner.TOP_LEFT || corner == Corner.BOTTOM_LEFT
    val top = corner == Corner.TOP_LEFT || corner == Corner.TOP_RIGHT
    val x = if (left) mx + shift else screenW - mx - boxW - shift
    val y = if (top) my + shift else screenH - my - boxH - shift
    return x to y
}

/** Burn-in protection: a few pixels of offset that change every 3 minutes. */
fun shiftFor(nowMs: Long): Int = SHIFTS[((nowMs / SHIFT_PERIOD_MS) % SHIFTS.size).toInt()]
