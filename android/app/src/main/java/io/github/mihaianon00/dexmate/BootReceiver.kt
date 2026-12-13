package io.github.mihaianon00.dexmate

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Brings the box back after the Chromecast restarts (once an address has been saved). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (SettingsStore(context).load().url == null) return
        SettingsActivity.startOverlay(context)
    }
}
