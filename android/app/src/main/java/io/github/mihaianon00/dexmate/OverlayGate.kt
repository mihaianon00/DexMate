package io.github.mihaianon00.dexmate

import android.content.Context
import android.provider.Settings

/** Whether the one-time "draw over other apps" grant (adb appops) is in place. */
object OverlayGate {
    fun canDraw(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)
}
