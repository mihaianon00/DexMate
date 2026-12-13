# DexMate for Google TV — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A sideloadable Android TV app that draws the DexMate glucose box (live from Nightscout) on top of every app on the owner's Chromecast with Google TV, with high/low banners, shipped as a signed APK on the fork's GitHub release.

**Architecture:** One Gradle app module in `android/`. Package `io.github.mihaianon00.dexmate.core` is plain Kotlin (no `android.*` imports) holding everything testable on the JVM: Nightscout client, parsing, prediction, formatting, colours, alert decision, overlay placement. The Android layer is a foreground service that owns a `TYPE_APPLICATION_OVERLAY` window and a 30 s poll loop, a boot receiver, and a D-pad settings activity backed by `SharedPreferences`.

**Tech Stack:** Kotlin 2.1.0, Android Gradle Plugin 8.7.3, Gradle 8.11.1 (wrapper), JDK 17, compileSdk/targetSdk 35, minSdk 26, kotlinx-coroutines-android 1.9.0, kotlinx-serialization-json 1.7.3 (parsing), JUnit 4.13.2 + okhttp3 mockwebserver 4.12.0 (tests only). HTTP via `HttpURLConnection` (no OkHttp at runtime).

**Spec:** `docs/superpowers/specs/2026-12-13-android-tv-overlay-design.md`

## Global Constraints

- Package / applicationId: `io.github.mihaianon00.dexmate`; app label `DexMate`.
- minSdk 26, targetSdk 35; `android:allowBackup="false"`; `uses-feature android.software.leanback required=false`, `android.hardware.touchscreen required=false`; launcher activity has `LEANBACK_LAUNCHER` and a 320×180 `android:banner`.
- Never log, print, commit or put in CI output the Nightscout URL or API secret; log only error types.
- Nightscout only; endpoint `{url}/api/v1/entries/sgv.json?count=6`; connect timeout 5 s, read timeout 15 s; poll every 30 s.
- mg/dL ↔ mmol/L factor 18.0. Default unit mg/dL. Range stored in mmol (3.9, 12.0); in mg/dL compared as whole numbers 70 / 216; low = `< low`, high = `> high`.
- Stale after 15 min. Prediction horizon 15 min, ≥ 3 readings, segment gaps ≤ 15 min, at most 6 readings.
- Colours: BG `#141414`, OUTLINE `#3a3a3a`, FG `#ffffff`, HIGH `#ff9f1a`, LOW `#ff4d4d`, MUTED `#9a9a9a`.
- All on-screen text Romanian, in `res/values/strings.xml` (exact strings in Task 3 and Task 7). Code, logs, tests in English.
- Commits: `mihaianon00 <72220186+mihaianon00@users.noreply.github.com>`, ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. No push to `damianjanuch/DexMate`. Push / tag / publish only on the owner's go-ahead.
- `versionName` = `VERSION` in `DexMate.py` (read by Gradle); `versionCode` = major·10000 + minor·100 + patch.

## Review Focus

1. Chromecast standby / Wi-Fi loss and return: the poll loop must survive exceptions, show the age in orange while failing, and recover on the next successful poll (Task 8 test: a failing then succeeding fetcher).
2. Nightscout answers `[]`, one entry, entries without `direction`, or `sgv` as a float: no crash; `[]` → NoReadings; one entry → reading without delta; missing direction → "?" (Task 5 tests).
3. URL typed with a remote: spaces, trailing `/`, no scheme, `http://`: trimmed, `https://` added when no scheme, `http://` refused with InsecureUrl (Task 5 tests).
4. Overlay permission missing or revoked: service must not crash; settings screen shows the adb instruction (Task 8 test on `OverlayGate`).
5. Device clock behind the uploader: reading timestamp in the future → age shows "acum", never negative (Task 3 test).

---

### Task 1: Toolchain and project skeleton

**Files:**
- Create: `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/gradle.properties`, `android/gradle/wrapper/*`, `android/gradlew`, `android/gradlew.bat`, `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/java/io/github/mihaianon00/dexmate/SettingsActivity.kt` (empty screen for now), `android/app/src/main/res/values/strings.xml`, `android/app/src/main/res/drawable/banner.png` (320×180, logo on `#141414`), launcher icons from `logo_png.png`
- Test: `android/app/src/test/java/io/github/mihaianon00/dexmate/core/VersionTest.kt`
- Modify: `.gitignore` (add `android/.gradle/`, `android/build/`, `android/app/build/`, `android/local.properties`, `*.jks`, `*.keystore`)

**Interfaces:**
- Produces: `core.versionCodeOf(version: String): Int` (also used by Gradle logic duplicated inline in `app/build.gradle.kts`), `BuildConfig.VERSION_NAME` = DexMate.py VERSION.

- [ ] **Step 1:** Install on the laptop: Temurin JDK 17 (`winget install EclipseAdoptium.Temurin.17.JDK`), Android command-line tools from Google into `%LOCALAPPDATA%\Android\Sdk`, then `sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"` and accept licences. Expected: `adb version` and `java -version` (17) print.
- [ ] **Step 2: Write the failing test**

```kotlin
class VersionTest {
    @Test fun versionCode() {
        assertEquals(20200, versionCodeOf("2.2.0"))
        assertEquals(20113, versionCodeOf("2.1.13"))
    }
}
```

- [ ] **Step 3:** Run `android\gradlew.bat -p android test` → FAIL (`versionCodeOf` unresolved).
- [ ] **Step 4:** Implement `fun versionCodeOf(version: String): Int` in `core/Version.kt`; in `app/build.gradle.kts` read `VERSION = "x.y.z"` from `../../DexMate.py` with a regex for `versionName`/`versionCode`; manifest per Global Constraints.
- [ ] **Step 5:** Run `android\gradlew.bat -p android test assembleDebug` → BUILD SUCCESSFUL, `app/build/outputs/apk/debug/app-debug.apk` exists.
- [ ] **Step 6:** Commit `Android TV app: project skeleton`.

### Task 2: Overlay spike on the owner's Chromecast (gate)

Throwaway-quality code is fine here; Task 8 replaces it.

**Files:**
- Create: `android/app/src/main/java/io/github/mihaianon00/dexmate/OverlayService.kt` (foreground service `specialUse`, draws a fixed dark box "123 →" top-right via `WindowManager` with `TYPE_APPLICATION_OVERLAY`, flags `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN`)
- Modify: manifest (`SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, service with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="glucose overlay"/>`), `SettingsActivity` starts the service.

- [ ] **Step 1:** Owner enables Developer options (Settings → System → About → click "Android TV OS build" 7×) and USB debugging / Wireless debugging; reads the IP from Settings → Network.
- [ ] **Step 2:** `adb connect <ip>:5555` (or pair for wireless debugging); owner accepts the prompt on the TV. Expected: `adb devices` lists it as `device`.
- [ ] **Step 3:** `adb install -r app-debug.apk`; `adb shell appops set io.github.mihaianon00.dexmate SYSTEM_ALERT_WINDOW allow`; open DexMate from the Google TV home.
- [ ] **Step 4:** Owner opens Netflix, YouTube, Stremio, Nuvio. Expected: the box stays visible top-right over each, and remote control of those apps is unaffected. Record the Android version (`adb shell getprop ro.build.version.release`).
- [ ] **Step 5:** If the box does not show over any of them: STOP and bring the result to the owner (fallback: full-screen app / screensaver). Otherwise commit `Overlay spike works on Chromecast with Google TV`.

### Task 3: Units, formatting, colours, arrows

**Files:**
- Create: `core/Glucose.kt`, `core/Format.kt`
- Test: `core/FormatTest.kt`

**Interfaces:**
- Produces:
  - `enum class GlucoseUnit { MGDL, MMOL }`; `fun toUnit(mgdl: Double, unit: GlucoseUnit): Double`
  - `fun formatValue(v: Double, unit: GlucoseUnit): String` (MGDL whole number, MMOL one decimal, decimal point `.`)
  - `fun formatDelta(d: Double?, unit: GlucoseUnit): String` ("" for null, "+3", "-2", "0"; MMOL "+0.3", "0.0")
  - `fun ageMinutes(readingMs: Long, nowMs: Long): Int` (floor, never < 0)
  - `fun arrowFor(direction: String?): String` (map in spec; else "?")
  - `object Colors { BG, OUTLINE, FG, HIGH, LOW, MUTED: Int }` (ARGB ints)
  - `fun valueColor(v: Double, low: Double, high: Double): Int`; `fun trendColor(arrow: String): Int`
  - Romanian text lives in strings.xml, not here: `age_now`="acum", `age_min`="acum %d min", `at_time`="la %s", `prediction`="15′: %s", `prediction_none`="15′: –".

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun values() { assertEquals("142", formatValue(142.4, GlucoseUnit.MGDL)); assertEquals("7.9", formatValue(142.0/18, GlucoseUnit.MMOL)) }
@Test fun deltas() { assertEquals("", formatDelta(null, GlucoseUnit.MGDL)); assertEquals("+3", formatDelta(3.0, GlucoseUnit.MGDL)); assertEquals("0", formatDelta(0.4, GlucoseUnit.MGDL)); assertEquals("-0.3", formatDelta(-5.0/18, GlucoseUnit.MMOL)) }
@Test fun ageNeverNegative() { assertEquals(0, ageMinutes(readingMs = 1_000_000, nowMs = 900_000)); assertEquals(5, ageMinutes(0, 5 * 60_000 + 59_000)) }
@Test fun arrows() { assertEquals("↑↑", arrowFor("DoubleUp")); assertEquals("↘", arrowFor("FortyFiveDown")); assertEquals("?", arrowFor("RATE OUT OF RANGE")); assertEquals("?", arrowFor(null)) }
@Test fun colours() { assertEquals(Colors.LOW, valueColor(69.0, 70.0, 216.0)); assertEquals(Colors.FG, valueColor(70.0, 70.0, 216.0)); assertEquals(Colors.HIGH, valueColor(217.0, 70.0, 216.0)); assertEquals(Colors.LOW, trendColor("↓↓")); assertEquals(Colors.HIGH, trendColor("↑")); assertEquals(Colors.FG, trendColor("↗")); assertEquals(Colors.MUTED, trendColor("?")) }
```

- [ ] **Step 2:** `gradlew -p android test --tests '*FormatTest'` → FAIL (unresolved).
- [ ] **Step 3:** Implement the Produces list.
- [ ] **Step 4:** Same command → PASS.
- [ ] **Step 5:** Commit `Android: units, formatting, colours`.

### Task 4: Prediction

**Files:** Create `core/Prediction.kt`; Test `core/PredictionTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `data class Point(val timeMs: Long, val mgdl: Double)`; `fun predict15(points: List<Point>): Double?` (mg/dL; null when not computable).

Algorithm (port of `predict_glucose`): sort by time; start from the newest; walk older while `(segmentOldest - candidate) ≤ 15 min`; keep at most the newest 6; need ≥ 3; x = minutes relative to newest; OLS `slope = Sxy/Sxx` (0 when Sxx = 0), `intercept = meanY - slope*meanX`; return `slope*15 + intercept`.

- [ ] **Step 1: Write the failing tests**

```kotlin
private fun pts(vararg mg: Double, stepMin: Long = 5) = mg.mapIndexed { i, v -> Point(i * stepMin * 60_000, v) }
@Test fun linearRise() = assertEquals(130.0, predict15(pts(100.0, 105.0, 110.0, 115.0))!!, 1e-9)
@Test fun flat() = assertEquals(120.0, predict15(pts(120.0, 120.0, 120.0))!!, 1e-9)
@Test fun tooFew() = assertNull(predict15(pts(100.0, 110.0)))
@Test fun gapBreaksSegment() = assertNull(predict15(listOf(Point(0, 100.0), Point(5*60_000, 105.0), Point(30*60_000, 110.0), Point(35*60_000, 112.0))))
@Test fun usesAtMostSix() = assertEquals(160.0, predict15(pts(300.0, 300.0, 120.0, 125.0, 130.0, 135.0, 140.0, 145.0))!!, 1e-9)
```

- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS. **Step 5:** Commit `Android: 15-minute prediction`.

### Task 5: Nightscout client

**Files:** Create `core/Nightscout.kt`; Test `core/NightscoutTest.kt` (MockWebServer; tests call `NightscoutClient` with `allowHttpForTests = true` since MockWebServer is http).

**Interfaces:**
- Consumes: nothing.
- Produces:
  - `data class Sgv(val timeMs: Long, val mgdl: Double, val direction: String?)`
  - `sealed interface FetchResult { data class Ok(val entries: List<Sgv>, val secretRejected: Boolean) : FetchResult; data class Failed(val error: FetchError) : FetchResult }`
  - `sealed interface FetchError { object InsecureUrl; object AccessDenied; data class Http(val code: Int); object NoReadings; object BadResponse; object Network }` (all `: FetchError`)
  - `fun normalizeUrl(raw: String): String?` (trim, strip trailing `/`, add `https://` if no scheme; null for empty)
  - `class NightscoutClient(private val allowHttpForTests: Boolean = false) { fun fetch(url: String, secret: String?, secretRejectedBefore: Boolean): FetchResult }` — entries newest first; entries without numeric `sgv` skipped.
  - `fun deltaMgdl(entries: List<Sgv>): Double?` (entries[0] − entries[1], null if < 2)
- Rules: secret matching `.+-[0-9a-f]{16}` → `token` query param; other non-blank secret → header `api-secret: sha1hex(secret)`; skip credentials when `secretRejectedBefore`; 401 with credentials → one retry without, `secretRejected = true` if that is 2xx; 401 otherwise → AccessDenied; other non-2xx → Http(code); IOException → Network; JSON error → BadResponse; `http://` URL → InsecureUrl without any request.

- [ ] **Step 1: Write the failing tests** (names and assertions):
  - `requestsSgvJsonWithCount6`: path == `/api/v1/entries/sgv.json?count=6`
  - `hashesPlainSecret`: header `api-secret` == `sha1hex("hunter2")` = `"f3bbbd66a63d4bf1747940578ec3d0103530e21d"`, no `token`
  - `sendsAccessTokenAsQuery`: secret `"reader-0123456789abcdef"` → query has `token=reader-0123456789abcdef`, no header
  - `fallsBackToPublicOn401`: responses 401 then 200 `[{"date":1,"sgv":100,"direction":"Flat"}]` → `Ok(secretRejected=true)`, second request has no `api-secret`
  - `skipsSecretWhenRejectedBefore`: one request, no header
  - `deniedWithoutSecret`: 401 → `Failed(AccessDenied)`
  - `httpError`: 503 → `Failed(Http(503))`
  - `emptyArray`: `[]` → `Failed(NoReadings)`
  - `oneEntryNoDirectionFloatSgv`: `[{"date":5,"sgv":101.0}]` → `Ok`, one Sgv with direction null, `deltaMgdl == null`
  - `skipsEntriesWithoutSgv`: `[{"date":2,"mbg":90},{"date":1,"sgv":100}]` → one entry
  - `badJson`: `"<html>"` → `Failed(BadResponse)`
  - `networkError`: server shut down → `Failed(Network)`
  - `normalizesUrl`: `" example.org/ "` → `"https://example.org"`; `"https://a.b//"` → `"https://a.b"`; `""` → null
  - `refusesHttp`: client with `allowHttpForTests=false`, `"http://a.b"` → `Failed(InsecureUrl)`
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement (SHA-1 via `MessageDigest`). **Step 4:** Run → PASS. **Step 5:** Commit `Android: Nightscout client with public-read fallback`.

### Task 6: Alert decision and target range

**Files:** Create `core/Alerts.kt`; Test `core/AlertsTest.kt`

**Interfaces:**
- Consumes: `GlucoseUnit`, `toUnit` (Task 3).
- Produces:
  - `data class Range(val lowMmol: Double = 3.9, val highMmol: Double = 12.0) { fun inUnit(u: GlucoseUnit): Pair<Double, Double> }` — MGDL returns `round(low*18)`, `round(high*18)` → (70, 216).
  - `enum class Level { LOW, HIGH }`; `fun levelOf(mgdl: Double, range: Range, unit: GlucoseUnit): Level?` (compares in the display unit)
  - `fun shouldAlert(readingMs: Long, level: Level?, lastAlertedReadingMs: Long?, snoozedUntilMs: Long, nowMs: Long): Boolean`
  - Banner strings: `alert_low`="Glicemie scăzută: %1$s %2$s", `alert_high`="Glicemie ridicată: %1$s %2$s".
- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun defaultRangeMgdl() = assertEquals(70.0 to 216.0, Range().inUnit(GlucoseUnit.MGDL))
@Test fun edges() { assertNull(levelOf(70.0, Range(), GlucoseUnit.MGDL)); assertEquals(Level.LOW, levelOf(69.0, Range(), GlucoseUnit.MGDL)); assertNull(levelOf(216.0, Range(), GlucoseUnit.MGDL)); assertEquals(Level.HIGH, levelOf(217.0, Range(), GlucoseUnit.MGDL)); assertEquals(Level.LOW, levelOf(3.8*18, Range(), GlucoseUnit.MMOL)) }
@Test fun oncePerReading() { assertTrue(shouldAlert(1000, Level.LOW, null, 0, 2000)); assertFalse(shouldAlert(1000, Level.LOW, 1000, 0, 2000)); assertTrue(shouldAlert(301_000, Level.LOW, 1000, 0, 302_000)) }
@Test fun snoozeAndInRange() { assertFalse(shouldAlert(1000, Level.HIGH, null, snoozedUntilMs = 5000, nowMs = 2000)); assertFalse(shouldAlert(1000, null, null, 0, 2000)) }
```

- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS. **Step 5:** Commit `Android: alert rule and target range`.

### Task 7: Settings store and D-pad settings screen

**Files:**
- Create: `SettingsStore.kt`, `res/layout/activity_settings.xml`, `res/values/strings.xml` entries, `res/values/themes.xml` (dark)
- Modify: `SettingsActivity.kt`
- Test: `core/SettingsModelTest.kt`

**Interfaces:**
- Produces:
  - `enum class Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }` (default TOP_RIGHT); `enum class BoxSize { SMALL, MEDIUM, LARGE }` (default MEDIUM) — in `core/Settings.kt`
  - `data class Settings(val url: String?, val secret: String?, val unit: GlucoseUnit = GlucoseUnit.MGDL, val range: Range = Range(), val corner: Corner = Corner.TOP_RIGHT, val size: BoxSize = BoxSize.MEDIUM, val visible: Boolean = true, val sound: Boolean = true, val prediction: Boolean = true, val snoozedUntilMs: Long = 0)` in `core/Settings.kt`
  - `fun parseRange(lowText: String, highText: String, unit: GlucoseUnit): Range?` (accepts `,` or `.`; null if not numbers or low ≥ high)
  - `class SettingsStore(context: Context) { fun load(): Settings; fun save(s: Settings); val changes: Flow<Settings> }` (app-private prefs `dexmate`)
  - Status shared from service: `object StatusBus { val status: StateFlow<String> }` (Romanian text set by the service)
- Screen (top to bottom, all focusable with D-pad, first focus on URL): "Adresa Nightscout", "Cheie API (opțional)" (password field), unit radio "mg/dL" / "mmol/L", "Interval țintă" low/high fields, "Colț" (4 choices), "Mărime" (Mică/Medie/Mare), switches "Afișează caseta", "Sunet la alertă", "Predicție 15 min", buttons "Salvează", "Amână alertele" (dialog 15/30/60/120 min), status line, and when overlay permission is missing the text: "Lipsește permisiunea de afișare peste alte aplicații. De pe laptop: adb shell appops set io.github.mihaianon00.dexmate SYSTEM_ALERT_WINDOW allow". Save → `SettingsStore.save`, (re)start the service.
- Unit switch converts the shown range fields; range stays stored in mmol.
- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun parsesCommaAndDot() { assertEquals(Range(70/18.0, 180/18.0), parseRange("70", "180", GlucoseUnit.MGDL)); assertEquals(Range(4.0, 10.5), parseRange("4,0", "10.5", GlucoseUnit.MMOL)) }
@Test fun rejectsBadRange() { assertNull(parseRange("180", "70", GlucoseUnit.MGDL)); assertNull(parseRange("x", "70", GlucoseUnit.MGDL)) }
```

- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement model + store + screen. **Step 4:** Run tests → PASS; `assembleDebug`, install on the Chromecast, owner checks every field is reachable and editable with the remote. **Step 5:** Commit `Android: settings screen`.

### Task 8: Overlay box, banner, service loop, boot start

**Files:**
- Create: `core/Placement.kt`, `GlucoseBoxView.kt` (custom `View` drawing box + banner on Canvas), `BootReceiver.kt`, `OverlayGate.kt`
- Modify: `OverlayService.kt` (replace spike), manifest (`RECEIVE_BOOT_COMPLETED`, receiver)
- Test: `core/PlacementTest.kt`, `core/PollerTest.kt`

**Interfaces:**
- Consumes: Tasks 3–7.
- Produces:
  - `fun boxSizePx(size: BoxSize, screenH: Int): Pair<Int, Int>` — width:height 25:9 (laptop 250×90); height = 9%, 12%, 15% of screen height for SMALL/MEDIUM/LARGE.
  - `fun boxOrigin(corner: Corner, boxW: Int, boxH: Int, screenW: Int, screenH: Int, shift: Int): Pair<Int, Int>` — 5% safe margin from each edge, then `shift` (0..8 px) applied towards the screen centre.
  - `fun shiftFor(nowMs: Long): Int` — changes every 3 min, cycles 0,2,4,6,8,6,4,2.
  - `class Poller(fetch: suspend () -> FetchResult, onResult: (FetchResult) -> kotlin.Unit, intervalMs: Long = 30_000)` with `suspend fun run()`; an exception from `fetch` is reported as `Failed(Network)` and the loop continues.
  - `object OverlayGate { fun canDraw(ctx: Context): Boolean }` — service calls it before `addView`; if false it stops itself without crashing and sets StatusBus text to the permission message.
- Behaviour: service builds the box state from the latest `Ok` (value, arrow, delta, prediction via `predict15` when enabled, reading time `HH:mm`, clock), redraws every 30 s for age/clock; age orange when > 15 min or last poll failed; `visible=false` hides only the box; banner shown 10 s beside the box (below for top corners, above for bottom corners; alone in the corner when hidden) when `shouldAlert`; sound via `ToneGenerator(STREAM_NOTIFICATION).startTone(TONE_PROP_BEEP2)` when `sound`; StatusBus texts: "Cheia API e greșită – citesc ca site public", "Nightscout: acces refuzat – verifică cheia API", "Eroare Nightscout (HTTP %d)", "Nightscout: nicio citire recentă", "Nightscout: răspuns neașteptat", "Fără conexiune – reîncerc", "Adresa trebuie să înceapă cu https://", "Ultima citire: %s la %s". Secret-rejected flag resets when URL or secret change. `BootReceiver` starts the service on `BOOT_COMPLETED` when a URL is saved.
- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun mediumSize() = assertEquals(300 to 108, boxSizePx(BoxSize.MEDIUM, 900))   // 12% of 900 = 108, ×25/9 = 300
@Test fun topRightSafeArea() = assertEquals((1920 - 96 - 300) to 54, boxOrigin(Corner.TOP_RIGHT, 300, 108, 1920, 1080, 0))
@Test fun shiftMovesInward() = assertEquals((1920 - 96 - 300 - 4) to (54 + 4), boxOrigin(Corner.TOP_RIGHT, 300, 108, 1920, 1080, 4))
@Test fun shiftCycle() { assertEquals(0, shiftFor(0)); assertEquals(2, shiftFor(3 * 60_000)); assertEquals(2, shiftFor(21 * 60_000)) }
@Test fun pollerSurvivesFailures() = runTest { /* fetch throws once then returns Ok; collect two results: Failed(Network), Ok */ }
```

- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Tests PASS; install on the Chromecast; owner confirms over Netflix/YouTube/Stremio/Nuvio: live value, arrow, delta, prediction, times; corner/size/hide changes apply; a reboot of the Chromecast (`adb reboot`) brings the box back. Alert check: set range high to below the current value → banner + beep within 30 s; snooze silences it. **Step 5:** Commit `Android: live overlay, alerts, start at boot`.

### Task 9: Signing, release workflow, docs

**Files:**
- Modify: `android/app/build.gradle.kts` (release `signingConfig` from env `DEXMATE_KEYSTORE`, `DEXMATE_KEYSTORE_PASSWORD`, `DEXMATE_KEY_ALIAS`, `DEXMATE_KEY_PASSWORD`; release built unsigned when absent; R8 minify on), `.github/workflows/release.yml`, `README.md`, `packaging/release-notes.md`, `DexMate.py` (`VERSION = "2.2.0"`)
- [ ] **Step 1:** Generate the keystore with JDK `keytool -genkeypair -storetype PKCS12 -keyalg RSA -keysize 4096 -validity 10000 -alias dexmate -dname "CN=DexMate" -keystore %USERPROFILE%\DexMateData\android-signing\dexmate-release.p12` with a random password; write the password into `android-signing\README.txt` next to it; set secrets with `gh secret set` (`ANDROID_KEYSTORE_BASE64` from base64 of the file, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`=dexmate, `ANDROID_KEY_PASSWORD`) piping values via stdin, never echoing them. Expected: `gh secret list` shows the four names.
- [ ] **Step 2:** Workflow: new job `android` (`needs: version`, ubuntu-latest, `actions/setup-java@v4` temurin 17, `android-actions/setup-android@v3`), steps: `./gradlew -p android test`; if `ANDROID_KEYSTORE_BASE64` is set decode it to `$RUNNER_TEMP/release.p12` and export the four env vars; `./gradlew -p android assembleRelease`; on a tag fail when no keystore; rename to `dist/DexMate-$VERSION-android.apk`; `apksigner verify` when signed; upload artifact `android`. `release` job: `needs` adds `android`, download artifact `android`, add the APK to `gh release create`.
- [ ] **Step 3:** README: Download table row "Android TV / Google TV (Chromecast with Google TV)" — install with the Downloader app or `adb install`, then the one-time `adb shell appops set io.github.mihaianon00.dexmate SYSTEM_ALERT_WINDOW allow`; replace "Android is not supported yet" in README and release notes; release notes mention that 2.2.0 changes nothing on desktop.
- [ ] **Step 4:** Local: `gradlew -p android test assembleRelease` with the env vars set → `apksigner verify --print-certs` shows `CN=DexMate`; desktop `python -m pytest -q` still passes after the VERSION bump.
- [ ] **Step 5:** Commit `Release: signed Android TV APK; version 2.2.0`.
- [ ] **Step 6 (owner's go-ahead required):** push `main`; run the workflow on the `releases` branch or by hand; then tag `v2.2.0` → draft release with four files; install the release APK on the Chromecast over the debug build (`adb uninstall` first, since signatures differ; re-grant appops; re-enter URL), owner confirms live readings; `gh release edit v2.2.0 --draft=false`.
