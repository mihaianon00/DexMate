"""Task 4: GlucoseWidget renders through the compact view."""
import concurrent.futures
import ctypes
import datetime
import json
import os
import sys
import time
import tkinter as tk
from ctypes import wintypes

import pytest

from conftest import dexmate
from dexmate_view import FG, HIGH, LOW


def visible_title_bar_windows():
    """Visible top-level windows of this process that still have a title bar."""
    user32 = ctypes.windll.user32
    pid, found = os.getpid(), []

    @ctypes.WINFUNCTYPE(wintypes.BOOL, wintypes.HWND, wintypes.LPARAM)
    def visit(hwnd, _):
        owner = wintypes.DWORD()
        user32.GetWindowThreadProcessId(hwnd, ctypes.byref(owner))
        if (owner.value == pid and user32.IsWindowVisible(hwnd)
                and user32.GetWindowLongW(hwnd, -16) & 0x00C00000 == 0x00C00000):
            found.append(hwnd)
        return True

    user32.EnumWindows(visit, 0)
    return found


def monitor_work_area(x, y, width, height):
    """Work area (left, top, right, bottom) of the monitor under that rectangle,
    or None when the rectangle is on no monitor at all."""
    user32 = ctypes.WinDLL("user32")  # private instance: argtypes do not leak

    class MONITORINFO(ctypes.Structure):
        _fields_ = [("cbSize", wintypes.DWORD), ("rcMonitor", wintypes.RECT),
                    ("rcWork", wintypes.RECT), ("dwFlags", wintypes.DWORD)]

    user32.MonitorFromRect.restype = wintypes.HMONITOR
    user32.MonitorFromRect.argtypes = [ctypes.POINTER(wintypes.RECT), wintypes.DWORD]
    user32.GetMonitorInfoW.argtypes = [wintypes.HMONITOR, ctypes.POINTER(MONITORINFO)]
    rect = wintypes.RECT(x, y, x + width, y + height)
    monitor = user32.MonitorFromRect(ctypes.byref(rect), 0)  # MONITOR_DEFAULTTONULL
    if not monitor:
        return None
    info = MONITORINFO()
    info.cbSize = ctypes.sizeof(MONITORINFO)
    user32.GetMonitorInfoW(monitor, ctypes.byref(info))
    work = info.rcWork
    return (work.left, work.top, work.right, work.bottom)


def saved_settings(tmp_path):
    return json.loads((tmp_path / "settings.json").read_text())


def switch_unit(app, unit, low, high):
    """Settings → pick the unit, type the range in it, Save."""
    app.open_settings()
    app.unit_var.set(unit)
    for entry, value in ((app.new_min_entry, low), (app.new_max_entry, high)):
        entry.delete(0, "end")
        entry.insert(0, str(value))
    app.save_settings()


def set_prediction(app, enabled):
    app.open_settings()
    app.prediction_var.set(enabled)
    app.save_settings()


def deliver(app, bg, status):
    """Hand the app a finished fetch, as the worker thread would (after the
    offline startup fetch has landed, so the two cannot race)."""
    deadline = time.monotonic() + 5
    while app._fetch_in_flight and time.monotonic() < deadline:
        app.root.update()
        time.sleep(0.01)
    future = concurrent.futures.Future()
    future.set_result((app._config_gen, bg, status, False))
    app._results.put(future)
    app._drain_results()


class Reading:
    def __init__(self, value, when, trend="steady"):
        self.value = value
        self.datetime = when
        self.trend_description = trend


def ago(minutes):
    return datetime.datetime.now() - datetime.timedelta(minutes=minutes, seconds=1)


def menu_index(app, label):
    menu = app.view.menu
    return next(i for i in range(menu.index("end") + 1)
                if menu.type(i) != "separator" and menu.entrycget(i, "label") == label)


def test_reading_rendered_like_photo(make_app):
    app = make_app({"data_source": "Nightscout"})
    when = ago(1)
    app._apply_reading(Reading(91, when, "falling quickly"))
    before = datetime.datetime.now().strftime("%H:%M")
    app.update_time_label()
    after = datetime.datetime.now().strftime("%H:%M")
    v = app.view
    assert v.item_text("value") == "91"
    assert app.glucose_value.get() == "91"
    assert v.item_color("value") == FG
    assert v.item_text("arrow") == "↓↓"
    assert v.item_color("arrow") == LOW
    assert v.item_text("age") == "1 min ago"
    assert v.item_text("clock") in (before, after)
    assert v.item_text("time") == "at " + when.strftime("%H:%M")
    assert v.item_text("pred") == "15′: –"


def test_stale_reading_warns(make_app):
    app = make_app({"data_source": "Nightscout"})
    app._apply_reading(Reading(120, ago(20)))
    app.update_time_label()
    assert app.view.item_color("age") == HIGH


def test_status_goes_to_tooltip_and_warns(make_app):
    app = make_app({"data_source": "Nightscout"})
    app._apply_reading(Reading(120, ago(1)))
    app._set_status("Nightscout unreachable – retrying")
    assert app._status_text == "Nightscout unreachable – retrying"
    assert app.view.item_color("age") == HIGH
    app._set_status("")
    assert app.view.item_color("age") == FG


def test_note_with_fresh_reading_does_not_warn(make_app):
    app = make_app({"data_source": "Nightscout"})
    note = "Saved API secret is wrong – reading as public site"
    deliver(app, Reading(120, ago(1)), note)
    assert app.view.item_text("value") == "120"
    assert app._status_text == note          # still explained in the tooltip
    assert app.view.item_color("age") == FG  # but the fresh reading is not flagged
    deliver(app, None, "Nightscout unreachable – retrying")
    assert app.view.item_color("age") == HIGH


WINDOWS = sys.platform == "win32"  # Tk reports -topmost back only there
windows_only = pytest.mark.skipif(not WINDOWS, reason="uses the Windows window APIs")


@windows_only
def test_no_title_bar_window_flashes_at_startup(make_app, monkeypatch):
    seen = []

    class SpyView(dexmate.CompactView):
        def __init__(self, root, menu_items, **kwargs):
            seen.append(len(visible_title_bar_windows()))  # just before it turns borderless
            super().__init__(root, menu_items, **kwargs)

    monkeypatch.setattr(dexmate, "CompactView", SpyView)
    app = make_app({"data_source": "Nightscout"}, show=True)
    app.root.update()
    assert seen == [0]
    assert app.root.winfo_ismapped()
    assert visible_title_bar_windows() == []


def test_pin_from_menu_without_settings_window(make_app):
    app = make_app({"data_source": "Nightscout"})
    i = menu_index(app, "Pin on Top")
    app.view.menu.invoke(i)
    assert app.is_pinned is True and app.pin_var.get() is True
    if WINDOWS:
        assert int(app.root.wm_attributes("-topmost")) == 1
    app.view.menu.invoke(i)
    assert app.is_pinned is False and app.pin_var.get() is False
    if WINDOWS:
        assert int(app.root.wm_attributes("-topmost")) == 0


def test_prediction_disabled_hides_pred(make_app):
    app = make_app({"data_source": "Nightscout"})
    for minutes, value in ((10, 130), (5, 125), (0, 120)):
        app._apply_reading(Reading(value, ago(minutes)))
    assert app.view.item_text("pred").startswith("15′: ")
    assert app.view.item_text("pred") != "15′: –"
    app.open_settings()
    app.prediction_var.set(False)
    app.save_settings()
    assert app.view.item_text("pred") == ""
    assert app.view.item_text("time").startswith("at ")


@windows_only
def test_offscreen_position_clamped(make_app):
    app = make_app({"data_source": "Nightscout",
                    "last_position": {"x": 9000, "y": 9000, "is_pinned": False}}, show=True)
    app.root.update()
    m = ctypes.windll.user32.GetSystemMetrics
    left, top, width, height = m(76), m(77), m(78), m(79)
    x, y = app.root.winfo_x(), app.root.winfo_y()
    w, h = app.root.winfo_width(), app.root.winfo_height()
    assert left <= x and x + w <= left + width
    assert top <= y and y + h <= top + height
    # ...and on an actual monitor, clear of the taskbar
    work = monitor_work_area(x, y, w, h)
    assert work is not None
    assert work[0] <= x and x + w <= work[2]
    assert work[1] <= y and y + h <= work[3]


def test_pin_choice_survives_restart(make_app):
    app = make_app({"data_source": "Nightscout", "is_pinned": True})  # pinned earlier via Settings
    assert app.pin_var.get() is True
    app.view.menu.invoke(menu_index(app, "Pin on Top"))              # unpin from the menu
    app = make_app()                                                 # restart, same data folder
    assert app.pin_var.get() is False
    if WINDOWS:
        assert int(app.root.wm_attributes("-topmost")) == 0
    app.view.menu.invoke(menu_index(app, "Pin on Top"))              # pin from the menu
    app = make_app()
    assert app.pin_var.get() is True
    if WINDOWS:
        assert int(app.root.wm_attributes("-topmost")) == 1


def test_pin_kept_where_topmost_is_not_reported_back(make_app, tmp_path, monkeypatch):
    """X11 never reports -topmost back for a borderless window (always 0):
    the pin choice must still survive a restart and a Settings save."""
    real = tk.Wm.wm_attributes

    def x11_like(self, *args, **kwargs):
        if args == ("-topmost",):
            return 0
        return real(self, *args, **kwargs)

    monkeypatch.setattr(tk.Wm, "wm_attributes", x11_like)
    app = make_app({"data_source": "Nightscout"})
    app.view.menu.invoke(menu_index(app, "Pin on Top"))  # pin
    app = make_app()                                     # restart, same data folder
    assert app.pin_var.get() is True
    app.open_settings()
    app.save_settings()                                  # Save in Settings keeps it
    assert app.is_pinned is True
    assert saved_settings(tmp_path)["is_pinned"] is True


def test_dragged_position_is_saved(make_app, tmp_path):
    app = make_app({"data_source": "Nightscout"}, show=True)
    c = app.view.canvas
    x0, y0 = app.root.winfo_x(), app.root.winfo_y()
    c.event_generate("<ButtonPress-1>", x=10, y=10, rootx=x0 + 10, rooty=y0 + 10)
    c.event_generate("<B1-Motion>", x=40, y=30, rootx=x0 + 40, rooty=y0 + 30)
    c.event_generate("<ButtonRelease-1>", x=40, y=30, rootx=x0 + 40, rooty=y0 + 30)
    app.root.update()
    pos = saved_settings(tmp_path)["last_position"]
    assert (pos["x"], pos["y"]) == (x0 + 30, y0 + 20)


def test_change_location_is_saved(make_app, tmp_path):
    app = make_app({"data_source": "Nightscout"}, show=True)
    app.view.menu.invoke(menu_index(app, "Change Location"))  # top-left → bottom-left
    app.root.update()
    pos = saved_settings(tmp_path)["last_position"]
    assert (pos["x"], pos["y"]) == (app.root.winfo_x(), app.root.winfo_y())
    assert pos["y"] > 0


def test_unit_change_clears_the_old_value(make_app):
    app = make_app({"data_source": "Nightscout"})
    app._apply_reading(Reading(91, ago(1), "falling quickly"))
    switch_unit(app, "mmol", 3.9, 12.0)
    assert app.glucose_value.get() == "--"
    assert app.view.item_text("value") == "--"
    for name in ("arrow", "delta", "pred", "time"):
        assert app.view.item_text(name) == ""
    assert app.view.item_text("age") == "--"


def test_same_reading_alerts_once_across_unit_change(make_app, monkeypatch):
    app = make_app({"data_source": "Nightscout"})
    sent = []
    monkeypatch.setattr(app, "trigger_notification", lambda value: sent.append(value))
    when = ago(1)
    app._apply_reading(Reading(250, when))
    switch_unit(app, "mmol", 3.9, 12.0)
    app._apply_reading(Reading(250, when))  # the same reading, fetched again (shown in mmol)
    assert app.view.item_text("value") == "13.9"
    assert len(sent) == 1


def test_reenabled_prediction_starts_fresh(make_app):
    app = make_app({"data_source": "Nightscout"})
    for minutes, value in ((15, 130), (10, 120), (5, 110)):
        app._apply_reading(Reading(value, ago(minutes)))
    assert app.view.item_text("pred") not in ("", "15′: –")
    set_prediction(app, False)
    app._apply_reading(Reading(210, ago(0)))
    set_prediction(app, True)
    assert app.view.item_text("pred") == "15′: –"


def test_logout_clears_view(make_app):
    app = make_app({"data_source": "Nightscout"})
    app._apply_reading(Reading(120, ago(1)))
    app.reset_ui_after_logout()
    assert app.view.item_text("value") == "--"
    assert app.view.item_text("time") == ""
