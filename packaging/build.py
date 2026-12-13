"""Build DexMate as a PyInstaller one-folder app in dist/DexMate (Windows or Linux).

Usage, from anywhere:  python packaging/build.py
"""
import os

import PyInstaller.__main__

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def main():
    data_sep = ";" if os.name == "nt" else ":"
    args = [
        os.path.join(ROOT, "DexMate.py"),
        "--noconfirm", "--clean", "--windowed", "--onedir", "--name", "DexMate",
        "--distpath", os.path.join(ROOT, "dist"),
        "--workpath", os.path.join(ROOT, "build", "pyinstaller"),
        "--specpath", os.path.join(ROOT, "build"),
        "--add-data", os.path.join(ROOT, "logo_png.png") + data_sep + ".",
    ]
    if os.name == "nt":
        args += ["--icon", os.path.join(ROOT, "version_1.0", "US", "mgdl", "logo_ico.ico")]
    PyInstaller.__main__.run(args)
    print(os.path.join(ROOT, "dist", "DexMate"))


if __name__ == "__main__":
    main()
