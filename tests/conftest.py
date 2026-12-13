"""Shared fixtures: load DexMate.py offline, with a throwaway data folder."""
import importlib.util
import json
import os
import sys
import tempfile
import tkinter as tk

import pytest
import requests

APP_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, APP_DIR)

# Never touch the user's real ~/DexMateData, never hit the network.
os.environ["DEXMATE_DATA_PATH"] = tempfile.mkdtemp(prefix="dexmate_tests_")


def _offline(self, method, url, **kw):
    raise requests.ConnectionError("offline test")


requests.sessions.Session.request = _offline
import notifypy  # noqa: E402

notifypy.Notify.send = lambda self, block=True: True

_spec = importlib.util.spec_from_file_location("dexmate_app", os.path.join(APP_DIR, "DexMate.py"))
dexmate = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(dexmate)
for _name in ("showerror", "showwarning", "showinfo"):
    setattr(dexmate.messagebox, _name, lambda *a, **k: None)


@pytest.fixture(scope="session")
def tk_root():
    """One Tcl interpreter per test session: re-creating tk.Tk() in one process
    intermittently fails on Windows ("Can't find a usable init.tcl")."""
    root = tk.Tk()
    root.withdraw()
    yield root
    root.destroy()


@pytest.fixture
def make_app(tmp_path, monkeypatch, tk_root):
    """make_app(settings: dict | None, show=False) -> GlucoseWidget on a fresh Toplevel."""
    created = []

    def factory(settings=None, show=False):
        monkeypatch.setattr(dexmate, "app_support_dir", str(tmp_path))
        if settings is not None:
            (tmp_path / "settings.json").write_text(json.dumps(settings))
        monkeypatch.setattr(dexmate.GlucoseWidget, "get_saved_credentials",
                            lambda self: {"Nightscout": {"url": "https://x.example", "api_secret": ""}})
        monkeypatch.setattr(dexmate.GlucoseWidget, "check_for_updates", lambda self: None)
        root = tk.Toplevel(tk_root)
        if not show:
            root.withdraw()
        app = dexmate.GlucoseWidget(root)
        root.update()
        created.append((root, app))
        return app

    yield factory
    for root, app in created:
        app._closing = True
        app._executor.shutdown(wait=False, cancel_futures=True)
        try:
            root.destroy()
        except tk.TclError:
            pass
