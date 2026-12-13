"""Task 3: the drawn compact widget."""
import sys
import tkinter as tk

import pytest

from dexmate_view import BG, FG, HIGH, KEY, LOW, CompactView


@pytest.fixture
def win(tk_root):
    top = tk.Toplevel(tk_root)
    top.geometry("+50+50")
    yield top
    top.destroy()


def make(win, items=None):
    view = CompactView(win, items or [])
    win.update()
    return view


def test_show_reading_sets_texts_and_colors(win):
    view = make(win)
    view.show_reading("91", FG, "↓↓", LOW, "-2")
    assert view.item_text("value") == "91"
    assert view.item_color("value") == FG
    assert view.item_text("arrow") == "↓↓"
    assert view.item_color("arrow") == LOW
    assert view.item_text("delta") == "-2"
    assert view.item_color("delta") == LOW


def test_side_and_top_row(win):
    view = make(win)
    view.show_side("15′: 84", "at 02:25")
    view.set_age("1 min ago", False)
    view.set_clock("02:26")
    assert view.item_text("pred") == "15′: 84"
    assert view.item_text("time") == "at 02:25"
    assert view.item_text("age") == "1 min ago"
    assert view.item_text("clock") == "02:26"
    assert view.item_color("age") == FG
    view.set_age("1 min ago", True)
    assert view.item_color("age") == HIGH


def test_clear(win):
    view = make(win)
    view.show_reading("91", FG, "↓↓", LOW, "-2")
    view.show_side("15′: 84", "at 02:25")
    view.clear()
    assert view.item_text("value") == "--"
    for name in ("arrow", "delta", "pred", "time"):
        assert view.item_text(name) == ""


def test_tooltip_before_any_reading(win):
    view = make(win)
    view.set_status("Nightscout unreachable – retrying")
    view.canvas.event_generate("<Enter>", x=5, y=5)
    win.update()
    assert view.tooltip_text() == "Nightscout unreachable – retrying"
    view.canvas.event_generate("<Leave>")
    win.update()
    assert view.tooltip_text() is None
    view.set_status("")
    view.canvas.event_generate("<Enter>", x=5, y=5)
    win.update()
    assert view.tooltip_text() is None


def test_set_status_empty_closes_open_tooltip(win):
    view = make(win)
    view.set_status("offline")
    view.canvas.event_generate("<Enter>", x=5, y=5)
    win.update()
    view.set_status("")
    win.update()
    assert view.tooltip_text() is None


def test_menu_items(win):
    calls = []
    var = tk.BooleanVar(master=win, value=False)
    view = make(win, [("Update Now", lambda: calls.append("update")), None,
                      ("Pin on Top", lambda: calls.append("pin"), var)])
    assert view.menu.entrycget(0, "label") == "Update Now"
    assert view.menu.type(1) == "separator"
    assert view.menu.type(2) == "checkbutton"
    view.menu.invoke(0)
    assert calls == ["update"]


def test_drag_moves_window(win):
    view = make(win)
    x0, y0 = win.winfo_x(), win.winfo_y()
    view.canvas.event_generate("<ButtonPress-1>", x=10, y=10, rootx=x0 + 10, rooty=y0 + 10)
    view.canvas.event_generate("<B1-Motion>", x=40, y=30, rootx=x0 + 40, rooty=y0 + 30)
    win.update()
    assert abs(win.winfo_x() - (x0 + 30)) <= 1
    assert abs(win.winfo_y() - (y0 + 20)) <= 1


def test_drag_release_reports_a_move_but_not_a_click(win):
    moved = []
    view = CompactView(win, [], on_moved=lambda: moved.append(True))
    win.update()
    x0, y0 = win.winfo_x(), win.winfo_y()
    c = view.canvas
    c.event_generate("<ButtonPress-1>", x=10, y=10, rootx=x0 + 10, rooty=y0 + 10)
    c.event_generate("<ButtonRelease-1>", x=10, y=10, rootx=x0 + 10, rooty=y0 + 10)
    assert moved == []
    c.event_generate("<ButtonPress-1>", x=10, y=10, rootx=x0 + 10, rooty=y0 + 10)
    c.event_generate("<B1-Motion>", x=40, y=30, rootx=x0 + 40, rooty=y0 + 30)
    c.event_generate("<ButtonRelease-1>", x=40, y=30, rootx=x0 + 40, rooty=y0 + 30)
    assert moved == [True]


def test_builds_where_tk_has_no_transparent_colour(win, monkeypatch):
    """Linux/macOS Tk has no -transparentcolor: the widget must still start
    (dark square corners instead of see-through rounded ones)."""
    real = win.wm_attributes

    def without_transparency(*args):
        if "-transparentcolor" in args:
            raise tk.TclError('bad attribute "-transparentcolor"')
        return real(*args)

    monkeypatch.setattr(win, "wm_attributes", without_transparency)
    view = make(win)
    view.show_reading("91", FG, "↓↓", LOW, "-2")
    assert view.item_text("value") == "91"
    assert win.cget("bg") == BG
    assert view.canvas.cget("bg") == BG


def test_borderless(win):
    make(win)
    assert win.overrideredirect()
    if sys.platform == "win32":  # only Windows Tk has a transparent colour
        assert str(win.wm_attributes("-transparentcolor")) == KEY
