package io.github.mihaianon00.dexmate

import android.content.Context
import io.github.mihaianon00.dexmate.core.BoxSize
import io.github.mihaianon00.dexmate.core.Corner
import io.github.mihaianon00.dexmate.core.GlucoseUnit
import io.github.mihaianon00.dexmate.core.Range
import io.github.mihaianon00.dexmate.core.Settings

/** Settings in app-private storage (not backed up: android:allowBackup="false"). */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("dexmate", Context.MODE_PRIVATE)

    fun load(): Settings {
        val d = Settings(url = null, secret = null)
        return Settings(
            url = prefs.getString(URL, null),
            secret = prefs.getString(SECRET, null),
            unit = enumOr(prefs.getString(UNIT, null), d.unit),
            range = Range(
                prefs.getFloat(LOW, d.range.lowMmol.toFloat()).toDouble(),
                prefs.getFloat(HIGH, d.range.highMmol.toFloat()).toDouble(),
            ),
            corner = enumOr(prefs.getString(CORNER, null), d.corner),
            size = enumOr(prefs.getString(SIZE, null), d.size),
            visible = prefs.getBoolean(VISIBLE, d.visible),
            sound = prefs.getBoolean(SOUND, d.sound),
            prediction = prefs.getBoolean(PREDICTION, d.prediction),
            snoozedUntilMs = prefs.getLong(SNOOZE, d.snoozedUntilMs),
        )
    }

    fun save(s: Settings) {
        prefs.edit()
            .putString(URL, s.url)
            .putString(SECRET, s.secret)
            .putString(UNIT, s.unit.name)
            .putFloat(LOW, s.range.lowMmol.toFloat())
            .putFloat(HIGH, s.range.highMmol.toFloat())
            .putString(CORNER, s.corner.name)
            .putString(SIZE, s.size.name)
            .putBoolean(VISIBLE, s.visible)
            .putBoolean(SOUND, s.sound)
            .putBoolean(PREDICTION, s.prediction)
            .putLong(SNOOZE, s.snoozedUntilMs)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val URL = "url"
        const val SECRET = "secret"
        const val UNIT = "unit"
        const val LOW = "low_mmol"
        const val HIGH = "high_mmol"
        const val CORNER = "corner"
        const val SIZE = "size"
        const val VISIBLE = "visible"
        const val SOUND = "sound"
        const val PREDICTION = "prediction"
        const val SNOOZE = "snoozed_until"
    }
}
