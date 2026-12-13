# DexMate

DexMate is a lightweight desktop widget for Dexcom users, providing real-time glucose data directly on your desktop.

It works on Windows, macOS, and Linux, with a clean and customizable interface designed to stay simple and useful.

## About this fork

This fork keeps the original app and adds:

- **Compact dark widget**: a borderless 250×90 window with the value, trend arrow and delta, the 15-minute prediction and the time of the last reading. Everything else is in the right-click menu (Update Now, Settings…, Pin on Top, Snooze Alerts…, Change Location, Exit). Drag it anywhere; its position and the pin are remembered, and it is always brought back onto a real monitor. Problems turn "N min ago" orange, with the details on hover.
- **No freezes**: network calls run on a background thread (one poll every 30 s) instead of every second on the UI thread. A wrong Nightscout API secret falls back to public read access instead of blocking the window.
- **Smaller and faster**: the prediction is a plain least-squares fit, so scikit-learn, NumPy and SciPy are no longer needed.
- **mg/dL by default** when no unit was ever chosen.
- A rotating log file (`dexmate.log`) in the DexMate data folder.

Tested on Windows 11. On Linux and macOS the widget falls back to square corners (Tk has no transparent colour there); it has not been tested on those systems yet.

### Run from source

```bash
git clone https://github.com/mihaianon00/DexMate.git
cd DexMate
pip install -r requirements.txt   # on Debian/Ubuntu also: sudo apt install python3-tk
python DexMate.py
```

### Build the Windows app

```bash
pip install pyinstaller
pyinstaller --windowed --onedir --name DexMate --icon version_1.0/US/mgdl/logo_ico.ico --add-data "logo_png.png;." DexMate.py
```

### Tests (Windows)

```bash
pip install pytest
python -m pytest tests -q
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
