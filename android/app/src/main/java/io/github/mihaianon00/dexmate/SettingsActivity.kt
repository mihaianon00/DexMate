package io.github.mihaianon00.dexmate

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import io.github.mihaianon00.dexmate.core.BoxSize
import io.github.mihaianon00.dexmate.core.Corner
import io.github.mihaianon00.dexmate.core.GlucoseUnit
import io.github.mihaianon00.dexmate.core.Settings
import io.github.mihaianon00.dexmate.core.normalizeUrl
import io.github.mihaianon00.dexmate.core.parseRange
import io.github.mihaianon00.dexmate.core.rangeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The app's own screen on the Google TV home: settings and status, all reachable with the D-pad. */
class SettingsActivity : Activity() {
    private lateinit var store: SettingsStore
    private lateinit var settings: Settings
    private var shownUnit = GlucoseUnit.MGDL
    private var scope: CoroutineScope? = null

    private val unitIds = mapOf(GlucoseUnit.MGDL to R.id.unit_mgdl, GlucoseUnit.MMOL to R.id.unit_mmol)
    private val cornerIds = mapOf(
        Corner.TOP_LEFT to R.id.corner_tl, Corner.TOP_RIGHT to R.id.corner_tr,
        Corner.BOTTOM_LEFT to R.id.corner_bl, Corner.BOTTOM_RIGHT to R.id.corner_br,
    )
    private val sizeIds = mapOf(BoxSize.SMALL to R.id.size_small, BoxSize.MEDIUM to R.id.size_medium, BoxSize.LARGE to R.id.size_large)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        store = SettingsStore(this)
        settings = store.load()
        fill(settings)
        findViewById<RadioGroup>(R.id.unit).setOnCheckedChangeListener { _, id -> onUnitChanged(key(unitIds, id)) }
        findViewById<View>(R.id.save).setOnClickListener { save() }
        findViewById<View>(R.id.snooze).setOnClickListener { chooseSnooze() }
        findViewById<View>(R.id.url).requestFocus()
        if (settings.url != null) startOverlay(this)
    }

    override fun onResume() {
        super.onResume()
        findViewById<View>(R.id.permission).visibility =
            if (OverlayGate.canDraw(this)) View.GONE else View.VISIBLE
        scope = CoroutineScope(Dispatchers.Main + Job()).also { s ->
            s.launch { StatusBus.status.collect { findViewById<TextView>(R.id.status).text = it } }
        }
    }

    override fun onPause() {
        scope?.cancel()
        scope = null
        super.onPause()
    }

    private fun fill(s: Settings) {
        text(R.id.url, s.url.orEmpty())
        text(R.id.secret, s.secret.orEmpty())
        shownUnit = s.unit
        findViewById<RadioGroup>(R.id.unit).check(unitIds.getValue(s.unit))
        showRange(rangeText(s.range, s.unit))
        findViewById<RadioGroup>(R.id.corner).check(cornerIds.getValue(s.corner))
        findViewById<RadioGroup>(R.id.size).check(sizeIds.getValue(s.size))
        findViewById<Switch>(R.id.visible).isChecked = s.visible
        findViewById<Switch>(R.id.sound).isChecked = s.sound
        findViewById<Switch>(R.id.prediction).isChecked = s.prediction
    }

    /** The range fields follow the unit; the stored range is unchanged until Save. */
    private fun onUnitChanged(unit: GlucoseUnit) {
        if (unit == shownUnit) return
        parseRange(text(R.id.low), text(R.id.high), shownUnit)?.let { showRange(rangeText(it, unit)) }
        shownUnit = unit
    }

    private fun save() {
        val range = parseRange(text(R.id.low), text(R.id.high), shownUnit)
        if (range == null) {
            Toast.makeText(this, R.string.error_range, Toast.LENGTH_LONG).show()
            return
        }
        settings = settings.copy(
            url = normalizeUrl(text(R.id.url)),
            secret = text(R.id.secret).trim().ifEmpty { null },
            unit = shownUnit,
            range = range,
            corner = key(cornerIds, findViewById<RadioGroup>(R.id.corner).checkedRadioButtonId),
            size = key(sizeIds, findViewById<RadioGroup>(R.id.size).checkedRadioButtonId),
            visible = findViewById<Switch>(R.id.visible).isChecked,
            sound = findViewById<Switch>(R.id.sound).isChecked,
            prediction = findViewById<Switch>(R.id.prediction).isChecked,
        )
        store.save(settings)
        text(R.id.url, settings.url.orEmpty())
        startOverlay(this)
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
    }

    private fun chooseSnooze() {
        val minutes = intArrayOf(15, 30, 60, 120)
        val labels = minutes.map { getString(R.string.snooze_minutes, it) } + getString(R.string.snooze_cancel)
        AlertDialog.Builder(this)
            .setTitle(R.string.btn_snooze)
            .setItems(labels.toTypedArray()) { _, which ->
                val until = if (which < minutes.size) System.currentTimeMillis() + minutes[which] * 60_000L else 0L
                settings = store.load().copy(snoozedUntilMs = until)
                store.save(settings)
                if (until > 0) {
                    val at = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(until))
                    Toast.makeText(this, getString(R.string.snooze_until, at), Toast.LENGTH_LONG).show()
                }
                startOverlay(this)
            }
            .show()
    }

    private fun showRange(range: Pair<String, String>) {
        text(R.id.low, range.first)
        text(R.id.high, range.second)
    }

    private fun text(id: Int): String = findViewById<EditText>(id).text.toString()
    private fun text(id: Int, value: String) = findViewById<EditText>(id).setText(value)
    private fun <K> key(ids: Map<K, Int>, id: Int): K = ids.entries.first { it.value == id }.key

    companion object {
        /** Start the overlay service, or make the running one reload its settings. */
        fun startOverlay(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }
    }
}
