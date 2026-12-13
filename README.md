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

Android is not supported yet: the app is built with Tkinter, which does not run on Android; a separate Android app is planned.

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
packaging/linux/build-deb.sh 2.1.0                 # Linux: .deb from dist/DexMate
packaging/linux/build-appimage.sh 2.1.0            # Linux: AppImage from dist/DexMate
iscc /DAppVersion=2.1.0 /DSourceDir=%CD%\dist\DexMate packaging\windows\dexmate.iss   # Windows installer (Inno Setup 6)
```

Pushing a tag `v<version>` (matching `VERSION` in `DexMate.py`) makes GitHub Actions test and build all three and create a draft release.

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
