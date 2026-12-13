package io.github.mihaianon00.dexmate

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** The app's own screen on the Google TV home: settings and status. */
class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startForegroundService(Intent(this, OverlayService::class.java))
    }
}
