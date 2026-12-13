Ready-to-install builds of this fork of DexMate.

| System | File | How to install |
|---|---|---|
| Windows 10/11 (64-bit) | `DexMate-Setup-…-windows.exe` | Run it. Windows may say "Windows protected your PC" because the installer is not code-signed: click **More info → Run anyway**. No administrator rights needed. |
| Ubuntu / Debian (64-bit) | `dexmate_…_linux_amd64.deb` | Double-click it, or `sudo apt install ./dexmate_…_linux_amd64.deb`. DexMate then appears in the app menu. |
| Any other Linux (64-bit) | `DexMate-…-linux-x86_64.AppImage` | `chmod +x DexMate-…AppImage`, then run it. Nothing to install. |
| Google TV / Android TV | `DexMate-…-android.apk` | Sideload it (Downloader app or `adb install`), then once from a computer: `adb shell appops set io.github.mihaianon00.dexmate SYSTEM_ALERT_WINDOW allow`. See the README, section "Google TV". |

New in 2.2.0: the Google TV app — the glucose box in a corner of the TV, on top of whatever is playing, with high/low banners. The desktop apps are unchanged since 2.1.0.

Your settings and login are kept in the `DexMateData` folder in your home folder; they survive upgrades and uninstalling.
See the README for what changed in this fork.
