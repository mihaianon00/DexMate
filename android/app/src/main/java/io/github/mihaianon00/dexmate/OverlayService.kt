package io.github.mihaianon00.dexmate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Point as ScreenPoint
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import io.github.mihaianon00.dexmate.core.Colors
import io.github.mihaianon00.dexmate.core.Corner
import io.github.mihaianon00.dexmate.core.FetchError
import io.github.mihaianon00.dexmate.core.FetchResult
import io.github.mihaianon00.dexmate.core.Level
import io.github.mihaianon00.dexmate.core.NightscoutClient
import io.github.mihaianon00.dexmate.core.Poller
import io.github.mihaianon00.dexmate.core.Settings
import io.github.mihaianon00.dexmate.core.Sgv
import io.github.mihaianon00.dexmate.core.boxOrigin
import io.github.mihaianon00.dexmate.core.boxSizePx
import io.github.mihaianon00.dexmate.core.boxState
import io.github.mihaianon00.dexmate.core.formatValue
import io.github.mihaianon00.dexmate.core.levelOf
import io.github.mihaianon00.dexmate.core.shiftFor
import io.github.mihaianon00.dexmate.core.shouldAlert
import io.github.mihaianon00.dexmate.core.toUnit
import io.github.mihaianon00.dexmate.core.GlucoseUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the glucose box on top of every app: polls Nightscout every 30 s, redraws, raises the
 * high/low banner. Settings are reloaded on every start command (the settings screen sends one).
 */
class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = NightscoutClient()
    private lateinit var store: SettingsStore
    private lateinit var settings: Settings
    private lateinit var wm: WindowManager

    private var boxView: GlucoseBoxView? = null
    private var bannerView: TextView? = null
    private var pollJob: Job? = null
    private var tickJob: Job? = null
    private var bannerJob: Job? = null

    private var entries: List<Sgv> = emptyList()
    private var lastPollFailed = false
    private var secretRejected = false
    private var credentialsKey: Pair<String?, String?>? = null
    private var lastAlertedReadingMs: Long? = null

    private val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this)
        wm = getSystemService(WindowManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        if (!OverlayGate.canDraw(this)) {
            StatusBus.set(getString(R.string.permission_missing))
            stopSelf()
            return START_NOT_STICKY
        }
        settings = store.load()
        val key = settings.url to settings.secret
        if (key != credentialsKey) {
            // New address or secret: forget what the old ones gave
            credentialsKey = key
            secretRejected = false
            entries = emptyList()
            lastPollFailed = false
        }
        ensureWindows()
        render()
        if (pollJob?.isActive != true) {
            pollJob = scope.launch { Poller(fetch = ::fetch, onResult = ::onResult).run() }
        } else {
            scope.launch { onResult(fetch()) }  // settings changed: read again now
        }
        if (tickJob?.isActive != true) {
            tickJob = scope.launch {
                while (isActive) {
                    delay(15_000)
                    render()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        boxView?.let { wm.removeView(it) }
        bannerView?.let { wm.removeView(it) }
        boxView = null
        bannerView = null
        super.onDestroy()
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.app_name), NotificationManager.IMPORTANCE_MIN)
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    private suspend fun fetch(): FetchResult {
        val s = settings
        val rejected = secretRejected
        return withContext(Dispatchers.IO) { client.fetch(s.url.orEmpty(), s.secret, rejected) }
    }

    private fun onResult(result: FetchResult) {
        when (result) {
            is FetchResult.Ok -> {
                entries = result.entries
                secretRejected = result.secretRejected
                lastPollFailed = false
                val latest = result.entries.first()
                val shown = formatValue(toUnit(latest.mgdl, settings.unit), settings.unit)
                val last = getString(R.string.status_last, "$shown ${unitLabel()}", hhmm.format(Date(latest.timeMs)))
                StatusBus.set(if (secretRejected) getString(R.string.status_secret_wrong) + "\n" + last else last)
                maybeAlert(latest)
            }
            is FetchResult.Failed -> {
                lastPollFailed = true
                Log.w(TAG, "Nightscout fetch failed: ${result.error}")  // data-object names survive R8
                StatusBus.set(statusText(result.error))
            }
        }
        render()
    }

    private fun statusText(e: FetchError): String = when (e) {
        FetchError.NoUrl -> getString(R.string.status_no_url)
        FetchError.InsecureUrl -> getString(R.string.status_insecure)
        FetchError.AccessDenied -> getString(R.string.status_denied)
        is FetchError.Http -> getString(R.string.status_http, e.code)
        FetchError.NoReadings -> getString(R.string.status_no_readings)
        FetchError.BadResponse -> getString(R.string.status_bad_response)
        FetchError.Network -> getString(R.string.status_network)
    }

    private fun unitLabel() = getString(if (settings.unit == GlucoseUnit.MGDL) R.string.unit_mgdl else R.string.unit_mmol)

    private fun maybeAlert(latest: Sgv) {
        val level = levelOf(latest.mgdl, settings.range, settings.unit)
        // Snooze may have been set since this service last loaded its settings
        val snoozedUntil = store.load().snoozedUntilMs
        val now = System.currentTimeMillis()
        if (!shouldAlert(latest.timeMs, level, lastAlertedReadingMs, snoozedUntil, now)) return
        lastAlertedReadingMs = latest.timeMs
        val shown = formatValue(toUnit(latest.mgdl, settings.unit), settings.unit)
        val text = getString(if (level == Level.LOW) R.string.alert_low else R.string.alert_high, shown, unitLabel())
        showBanner(text, if (level == Level.LOW) Colors.LOW else Colors.HIGH)
        if (settings.sound) beep()
    }

    private fun beep() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 600)
            scope.launch {
                delay(1_000)
                tone.release()
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Alert sound unavailable: ${e::class.simpleName}")
        }
    }

    private fun showBanner(text: String, color: Int) {
        val banner = bannerView ?: return
        banner.text = text
        banner.setTextColor(color)
        banner.visibility = View.VISIBLE
        bannerJob?.cancel()
        bannerJob = scope.launch {
            delay(BANNER_MS)
            banner.visibility = View.GONE
        }
        place()
    }

    private fun overlayParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Never focusable: the remote keeps controlling the app underneath.
        // (FLAG_NOT_TOUCHABLE would make Android dim the box to 80 %; a TV has no touch anyway.)
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun ensureWindows() {
        if (boxView == null) {
            boxView = GlucoseBoxView(this).also { wm.addView(it, overlayParams()) }
        }
        if (bannerView == null) {
            bannerView = TextView(this).apply {
                visibility = View.GONE
                background = GradientDrawable().apply {
                    setColor(Colors.BG)
                    setStroke(2, Colors.OUTLINE)
                    cornerRadius = 16f
                }
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }.also { wm.addView(it, overlayParams()) }
        }
    }

    private fun screenSize(): ScreenPoint =
        if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics.bounds.let { ScreenPoint(it.width(), it.height()) }
        } else {
            @Suppress("DEPRECATION")
            ScreenPoint().also { wm.defaultDisplay.getRealSize(it) }
        }

    /** Size and position both windows for the current settings and burn-in shift. */
    private fun place() {
        val box = boxView ?: return
        val banner = bannerView ?: return
        val screen = screenSize()
        val (w, h) = boxSizePx(settings.size, screen.y)
        val (x, y) = boxOrigin(settings.corner, w, h, screen.x, screen.y, shiftFor(System.currentTimeMillis()))
        box.visibility = if (settings.visible) View.VISIBLE else View.GONE
        wm.updateViewLayout(box, (box.layoutParams as WindowManager.LayoutParams).apply {
            width = w; height = h; this.x = x; this.y = y
        })

        val pad = h / 8
        banner.setPadding(pad * 2, pad, pad * 2, pad)
        banner.setTextSize(TypedValue.COMPLEX_UNIT_PX, h * 0.22f)
        banner.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val bw = banner.measuredWidth
        val bh = banner.measuredHeight
        val right = settings.corner == Corner.TOP_RIGHT || settings.corner == Corner.BOTTOM_RIGHT
        val top = settings.corner == Corner.TOP_LEFT || settings.corner == Corner.TOP_RIGHT
        val bx = if (right) x + w - bw else x
        val gap = h / 10
        // Beside the box (below for top corners, above for bottom ones); alone in the corner when the box is hidden
        val by = when {
            !settings.visible -> if (top) y else y + h - bh
            top -> y + h + gap
            else -> y - bh - gap
        }
        wm.updateViewLayout(banner, (banner.layoutParams as WindowManager.LayoutParams).apply {
            this.x = bx; this.y = by
        })
    }

    private fun render() {
        val box = boxView ?: return
        val now = System.currentTimeMillis()
        val state = boxState(entries, settings, lastPollFailed, now)
        box.clock = hhmm.format(Date(now))
        if (state == null) {
            box.age = "--"
            box.ageWarn = lastPollFailed
            box.value = "--"
            box.valueColor = Colors.FG
            box.arrow = ""
            box.delta = ""
            box.prediction = ""
            box.readingTime = ""
        } else {
            box.age = if (state.ageMinutes <= 0) getString(R.string.age_now) else getString(R.string.age_min, state.ageMinutes)
            box.ageWarn = state.warn
            box.value = state.value
            box.valueColor = state.valueColor
            box.arrow = state.arrow
            box.arrowColor = state.arrowColor
            box.delta = state.delta
            box.prediction = when (state.prediction) {
                null -> ""
                "" -> getString(R.string.prediction_none)
                else -> getString(R.string.prediction, state.prediction)
            }
            box.readingTime = getString(R.string.at_time, hhmm.format(Date(state.readingTimeMs)))
        }
        place()
        box.invalidate()
    }

    private companion object {
        const val TAG = "DexMate"
        const val CHANNEL = "overlay"
        const val NOTIFICATION_ID = 1
        const val BANNER_MS = 10_000L
    }
}
