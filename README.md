# DexMate

DexMate is a lightweight desktop widget for Dexcom users, providing real-time glucose data directly on your desktop.

It works on Windows, macOS, and Linux, with a clean and customizable interface designed to stay simple and useful.

## About this fork

### Download

Ready-to-install builds are on the [Releases page](https://github.com/mihaianon00/DexMate/releases/latest):

| System | File | How to install |
|---|---|---|
| Windows 10/11 (64-bit) | `DexMate-Setup-<version>-windows.exe` | Run it; no administrator rights needed. The installer is not code-signed, so Windows may show "Windows protected your PC": click **More info → Run anyway**. It can start DexMate when you sign in, and it upgrades an existing DexMate install. |
| Ubuntu / Debian (64-bit) | `dexmate_<version>_linux_amd64.deb` | Double-click it, or `sudo apt install ./dexmate_<version>_linux_amd64.deb`. DexMate then appears in the app menu. |
| Other Linux (64-bit) | `DexMate-<version>-linux-x86_64.AppImage` | `chmod +x` the file, then run it. Nothing to install. |
| Google TV / Android TV (e.g. Chromecast with Google TV) | `DexMate-<version>-android.apk` | See [Google TV](#google-tv) below. |

#### Google TV

A separate small app (in `android/`) shows the same box in a corner of the TV, on top of whatever is playing (Netflix, YouTube, Stremio, …), and shows a "Glicemie scăzută / ridicată" banner with a short beep when a new reading is out of range. It reads Nightscout only (an `https://` address), starts with the TV and polls every 30 s. Its screens are in Romanian.

1. On the TV: **Settings → System → About**, click **Android TV OS build** 7 times; then in **Settings → System → Developer options** turn on **USB debugging** (or **Wireless debugging**).
2. Install the APK: with the "Downloader" app on the TV (open the APK link from the Releases page), or from a computer with [adb](https://developer.android.com/tools/releases/platform-tools): `adb connect <TV-IP>` (for wireless debugging pair first: `adb pair <IP>:<port> <code>`), then `adb install DexMate-<version>-android.apk`.
3. Once, from the computer, allow it to draw over other apps (Google TV has no menu for this):
   `adb shell appops set io.github.mihaianon00.dexmate SYSTEM_ALERT_WINDOW allow`
4. Open **DexMate** on the TV, enter the Nightscout address (the API secret is optional) and press **Salvează**. Corner, size, unit, target range, sound and prediction are on the same screen; **Amână alertele** snoozes the banners.

Other Android devices (phones) are not supported: the app is made for a TV screen and remote.

Settings, history and the saved login are kept in the `DexMateData` folder in your home folder; upgrading or uninstalling does not remove them. The app checks this fork for newer releases.

This fork keeps the original app and adds:

- **Compact dark widget**: a borderless 250×90 window with the value, trend arrow and delta, the 15-minute prediction and the time of the last reading. Everything else is in the right-click menu (Update Now, Settings…, Pin on Top, Snooze Alerts…, Change Location, Exit). Drag it anywhere; its position and the pin are remembered, and it is always brought back onto a real monitor. Problems turn "N min ago" orange, with the details on hover.
- **No freezes**: network calls run on a background thread (one poll every 30 s) instead of every second on the UI thread. A wrong Nightscout API secret falls back to public read access instead of blocking the window.
- **Smaller and faster**: the prediction is a plain least-squares fit, so scikit-learn, NumPy and SciPy are no longer needed.
- **mg/dL by default** when no unit was ever chosen.
- A rotating log file (`dexmate.log`) in the DexMate data folder.

Tested on Windows 11 and Ubuntu 26.04 (GNOME). On Linux and macOS the widget falls back to square corners (Tk has no transparent colour there); macOS has not been tested.

### Run from source

```bash
git clone https://github.com/mihaianon00/DexMate.git
cd DexMate
pip install -r requirements.txt   # on Debian/Ubuntu also: sudo apt install python3-tk
python DexMate.py
```

### Build

```bash
pip install pyinstaller
python packaging/build.py                          # the app, in dist/DexMate
packaging/linux/build-deb.sh 2.2.0                 # Linux: .deb from dist/DexMate
packaging/linux/build-appimage.sh 2.2.0            # Linux: AppImage from dist/DexMate
iscc /DAppVersion=2.2.0 /DSourceDir=%CD%\dist\DexMate packaging\windows\dexmate.iss   # Windows installer (Inno Setup 6)
```

Google TV app (JDK 17 and the Android SDK; `versionName` comes from `VERSION` in `DexMate.py`):

```bash
cd android
./gradlew assembleDebug          # android/app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # signed when DEXMATE_KEYSTORE, DEXMATE_KEYSTORE_PASSWORD, DEXMATE_KEY_ALIAS, DEXMATE_KEY_PASSWORD are set
```

Pushing a tag `v<version>` (matching `VERSION` in `DexMate.py`) makes GitHub Actions test and build all four and create a draft release. The APK is signed with the key in the repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`; every update must use that same key.

### Tests

```bash
pip install pytest
python -m pytest tests -q          # on Linux without a desktop: xvfb-run -a python -m pytest tests -q
```

## Preview

![DexMate Screenshot](Pictures/dexmate_preview.png)

## Features

- Cross-platform support for Windows, macOS, and Linux
- Real-time glucose data, trend and delta
- Lightweight and intuitive design
- Customizable settings
- Alerts and notifications
- Nightscout integration
- Glucose prediction

Learn more at [dex-mate.com](https://dex-mate.com)

## Download

Visit the official website for downloads and more information:  
[https://dex-mate.com/](https://dex-mate.com/)

## Development

To work with the source code:

```bash
git clone https://github.com/rpimaster/DexMate.git
cd DexMate
```

## Contributing

DexMate is an open-source project, and contributions are welcome.

If you'd like to contribute:
1. Fork the repository
2. Create a new branch
3. Make your changes
4. Test everything properly
5. Open a pull request with a clear description

## Important

DexMate is an open-source community project and is not a medical device.  
Do not rely on it as your only source of glucose information or treatment decisions.

## Contact

For questions, feedback, or support:  
[dexmate.contact@gmail.com](mailto:dexmate.contact@gmail.com)
