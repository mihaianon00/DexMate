# DexMate for Google TV: always-on-top glucose overlay — design

Date: 2026-12-13. Status: draft for the owner's approval.

## Intent

The owner watches Netflix, YouTube, Nuvio and Stremio on a **Chromecast with Google TV**
(the model with a remote, runs Android TV / Google TV). They want their glucose shown on
the TV the way the DexMate desktop widget shows it on the laptop: a small dark box in a
corner, **always on top of whatever is playing**, updated live from their Nightscout site,
plus a visible high/low alert. The Tkinter desktop app cannot run on Android, so this is a
new native app in the same fork, shipped as an APK on the fork's GitHub Releases page.

Success: the owner installs the APK on the Chromecast, enters their Nightscout address once,
and from then on sees live readings in a corner over every app, including after the TV or
Chromecast restarts.

## Goals

- Overlay box that looks and reads like the laptop widget (see `dexmate_view.py`):
  - top row: age of the reading ("now", "N min ago"; orange when older than 15 min or when
    the last poll failed) and the current clock (HH:MM);
  - main: glucose value (whole mg/dL; one decimal in mmol/L), trend arrow, delta since the
    previous reading (signed; "0" without sign);
  - right column: 15-minute prediction ("15′: 150", "15′: –" when not computable) and the
    reading time ("at 21:32").
  - colours as on desktop: background `#141414`, thin outline `#3a3a3a`, value white in range,
    `#ff9f1a` (orange) above, `#ff4d4d` (red) below; arrow colour: double arrows red, single
    arrows orange, flat/diagonal white, unknown grey.
- Shown over every app (Netflix, YouTube, Nuvio, Stremio, the Google TV home) at all times
  while enabled; it never takes focus or remote-control input.
- Starts by itself when the Chromecast boots; keeps running in the background.
- Polls Nightscout every 30 s (as desktop, `POLL_INTERVAL_MS`).
- Alerts: when a **new** reading (new timestamp) is below or above the target range, show a
  banner next to the box for ~10 s, e.g. "Glicemie scăzută: 65 mg/dL" / "Glicemie ridicată:
  250 mg/dL", with a short sound (on by default, can be turned off). One alert per
  out-of-range reading, i.e. about every 5 min while out of range — same rule as desktop
  (`_last_alert_time`). Snooze for a chosen number of minutes (desktop: 1–120).
- A settings screen (the app's own launcher entry on the Google TV home), navigable with the
  D-pad remote:
  - Nightscout URL, optional API secret / access token;
  - unit (mg/dL default, mmol/L);
  - target range (default 70–216 mg/dL = desktop's 3.9–12.0 mmol/L; stored in mmol like
    desktop and shown in the current unit);
  - corner (four corners; default top-right) and size (small / medium / large);
  - show/hide overlay; alert sound on/off; prediction on/off; snooze alerts;
  - current status line (last reading, last error) so problems can be read there.
- Signed release APK `DexMate-<version>-android.apk` attached to the GitHub release by the
  existing `.github/workflows/release.yml` on a `v*` tag.

## Non-goals

- Phone app or phone home-screen widget (dropped: the target is the TV).
- Dexcom Share as a data source (the owner uses Nightscout).
- Google Play distribution; in-app update check (later, if wanted).
- Old Chromecasts without a remote (Cast-only; cannot install apps).
- Charts / history graph.

## Anti-goals (would make it a failure even if it "works")

- The overlay steals focus or remote key presses from Netflix/YouTube/etc.
- The Nightscout URL or API secret appears in logs, crash output, the repo, CI logs or
  release notes.
- A wrong API secret blocks readings on a publicly readable site (desktop falls back to
  public read; so must this).
- A static box burns into an OLED TV.
- Silent staleness: an old value shown as if current.

## Constraints and facts

- Device: Chromecast with Google TV (Android TV 12, API 31; the 4K model may be on Android 14,
  API 34). minSdk 31 is enough; my call: **minSdk 26** (costs nothing, also covers other
  Android TV boxes), **targetSdk 35**.
- Google TV shows no pop-up notifications from third-party apps over video; they land
  silently in the notification panel. So the alert banner is drawn by the overlay itself.
- Drawing over other apps needs `SYSTEM_ALERT_WINDOW`. Google TV has no settings UI to grant
  it, so it is granted once from the laptop over the network:
  `adb shell appops set <package> SYSTEM_ALERT_WINDOW allow`. The owner enables Developer
  options + network debugging on the Chromecast; Claude runs adb from the laptop. The app
  must detect a missing grant (`Settings.canDrawOverlays`) and show on its settings screen
  what to do instead of crashing.
- Background running: a foreground service (type `specialUse`, which Android 15 still allows
  to start from `BOOT_COMPLETED`) holds the overlay window and the poll loop; started from the
  settings screen and from a `BOOT_COMPLETED` receiver. It needs a (silent, low-importance)
  notification channel; on TV that notification is not shown over video.
- TV safe area: keep the box inside ~5% margins from the screen edges (overscan).
- Nightscout fetch, ported from `get_nightscout_reading` in `DexMate.py`:
  - `GET {url}/api/v1/entries/sgv.json?count=N` (sgv.json, never entries.json: calibration
    records without `sgv` caused false lows on desktop);
  - secret matching `.+-[0-9a-f]{16}` → access token as `token` query parameter; otherwise
    header `api-secret: sha1hex(secret)`;
  - on HTTP 401 *with* credentials: retry once without them; if that succeeds, remember the
    secret is rejected (until the settings change), keep reading publicly and show "API
    secret is wrong – reading as public site" on the settings screen (not as a warning on
    the box);
  - 401 without credentials → "access denied – check the API secret"; other non-2xx →
    "Nightscout error (HTTP n)"; network errors → reported, retried on the next poll;
  - timeouts: connect 5 s, read 15 s (desktop `HTTP_TIMEOUT`);
  - trailing `/` and spaces trimmed from the URL.
- Trend arrow from Nightscout `direction`: DoubleUp ↑↑, SingleUp ↑, FortyFiveUp ↗, Flat →,
  FortyFiveDown ↘, SingleDown ↓, DoubleDown ↓↓, anything else (NOT COMPUTABLE, RATE OUT OF
  RANGE, missing) "?".
- Delta: latest sgv minus the previous entry's sgv (mg/dL; /18 for mmol/L).
- Prediction (port of `predict_glucose`): take the latest readings, walk back from the newest
  while the gap to the segment's oldest reading is ≤ 15 min (desktop keeps up to 6 readings);
  need ≥ 3 readings; ordinary least-squares line over minutes-relative-to-newest; predict at
  +15 min; mg/dL → /18 for mmol. Desktop builds its history poll by poll; here each poll
  fetches the last 6 sgv entries, which gives the same segment without local history.
- mg/dL ↔ mmol/L factor 18.0 (as desktop).
- Credentials stored only in app-private storage; `android:allowBackup="false"`; never
  logged (log only error types, as desktop does).
- Commits authored as `mihaianon00 <72220186+mihaianon00@users.noreply.github.com>`;
  nothing pushed to upstream `damianjanuch/DexMate`; push and publish only on the owner's
  go-ahead.

## Approaches considered

1. **Native Kotlin app (chosen).** The overlay window, boot start and foreground service are
   native Android APIs; small APK (a few MB); ~150 lines of Python logic to port.
2. Flutter / React Native: the overlay still needs native code; bigger APK, no gain.
3. Reuse the Python code via Kivy/python-for-android: reuses little, tens of MB, fragile
   overlay through pyjnius.

The owner picked the recommended approach 1 and the always-on-top overlay ("A") over a
full-screen-only app/screensaver ("B").

## Decided with the owner

- Target: Chromecast with Google TV, overlay on top of everything, always, in a corner,
  "like on the laptop".
- Alerts: yes, like desktop: a notification-like banner on high/low.
- Signing: Claude generates a release keystore on the laptop, stores it (base64) plus its
  passwords as GitHub Actions secrets in `mihaianon00/DexMate`, and keeps a backup copy in
  the owner's `~/DexMateData` folder. Losing it means future updates need an uninstall.

## Claude's calls (owner may override)

- Package id `io.github.mihaianon00.dexmate`; app name "DexMate"; Google TV launcher banner
  (320×180) and icon from `logo_png.png`.
- Nightscout only; alert sound on by default; default corner top-right; burn-in protection by
  shifting the box a few pixels every few minutes.
- Snooze choices on TV: 15 / 30 / 60 / 120 min (easier with a remote than typing a number).
- Hiding/moving the box is done in the app's settings screen (the overlay cannot take input).
- Version shared with desktop: `versionName` = `VERSION` in `DexMate.py`, `versionCode`
  = major·10000 + minor·100 + patch. Consequence: a release made only for Android (e.g.
  2.2.0) also makes the desktop apps offer an update to an identical desktop build; the
  release notes say so.
- Code lives in `android/` in the fork (Gradle Kotlin DSL, Gradle wrapper committed).
  Plain Android Views for the overlay; the settings screen may use Views or Compose — the
  builder's choice, as long as it works with the D-pad.
- Release workflow: a new `android` job (ubuntu-latest, JDK 17) that runs the JVM unit tests,
  builds `assembleRelease`, signs with the keystore from secrets, uploads
  `DexMate-<version>-android.apk`; the `release` job attaches it. On `releases`-branch pushes
  and manual runs without secrets available the job still builds and tests (signing may be
  skipped there).
- First install for testing: via adb over the network from the laptop, before any release.
  README + release notes get an "Android TV / Google TV" row explaining sideloading (e.g. the
  "Downloader" app) and the one-time adb permission step.

- Nightscout site: the owner's site is a hosted, publicly readable `https://` site with a
  normal certificate (the address itself is never written down). No cleartext-HTTP or
  custom-certificate support is needed; an `http://` URL is rejected with a clear message.
- Hiding the box hides only the box: polling, high/low banners and sound continue (a hidden
  box must not silence a low). Alerts are silenced only by snooze or by turning the sound off.
  With the box hidden, the banner shows alone in the chosen corner.
- Language: Romanian for all on-screen text (the owner reads Romanian), e.g. "acum",
  "acum 5 min", "la 21:32", "Glicemie scăzută / ridicată"; strings in Android resources so an
  English version is cheap later. Code, logs and tests in English.
- Range edges: comparisons in mg/dL use whole numbers: default low 70, high 216; a reading is
  low when `< low` and high when `> high` (70 is in range). In mmol/L, 3.9 and 12.0 as desktop.
- First build step after scaffolding: verify on the owner's Chromecast that an overlay granted
  over adb draws on top of Netflix and YouTube. If it does not, stop and bring the fallback
  (full-screen app/screensaver) back to the owner before building the rest.

## Left to the builder

- Exact sizes/fonts per size option and the banner layout (beside or below the box), within
  the look above.
- Pause polling while the device is in standby, if it saves anything (must resume on wake).
- Test layout: JVM unit tests for URL/secret handling, response parsing, arrows, delta,
  prediction, formatting, colours, alert decision (new reading + out of range + not snoozed).
