"""Compact dark desktop widget for DexMate: formatting helpers and the drawn view."""
import math
import tkinter as tk

# Colours
BG = "#141414"       # widget background
OUTLINE = "#3a3a3a"  # thin border around the rounded box
FG = "#ffffff"       # normal text / in-range value
HIGH = "#ff9f1a"     # above range, single-arrow trend
LOW = "#ff4d4d"      # below range, double-arrow trend
MUTED = "#9a9a9a"    # separators, unknown trend
WARN = HIGH          # "something is wrong" tint for the age text
KEY = "#000001"      # transparent colour key (outside the rounded corners)


def _signed(rounded, digits):
    """Signed text for an already-rounded number; zero carries no sign."""
    if rounded == 0:
        return f"{0:.{digits}f}"
    return f"{rounded:+.{digits}f}"


def format_value(value, unit):
    """Glucose value as shown: whole mg/dL, one decimal for mmol/L."""
    return f"{round(value):d}" if unit == "mgdl" else f"{value:.1f}"


def format_delta(delta, unit):
    """Change since the previous reading, e.g. "-2" (mg/dL) or "+0.3" (mmol/L)."""
    if delta is None:
        return ""
    if unit == "mgdl":
        return _signed(round(delta), 0)
    return _signed(round(delta, 1), 1)


def format_prediction(pred, unit):
    """Right-column 15-minute prediction."""
    return "15′: –" if pred is None else f"15′: {format_value(pred, unit)}"


def format_age(minutes):
    """Top-left "time since reading" text."""
    if minutes is None:
        return "--"
    if minutes <= 0:
        return "now"
    return f"{minutes} min ago"


def value_color(value, low, high):
    if value < low:
        return LOW
    if value > high:
        return HIGH
    return FG


def trend_color(arrow):
    if arrow in ("↑↑", "↓↓"):
        return LOW
    if arrow in ("↑", "↓"):
        return HIGH
    if arrow in ("→", "↗", "↘"):
        return FG
    return MUTED


def clamp_position(x, y, width, height, screen):
    """Keep a width x height window fully inside screen = (left, top, width, height)."""
    left, top, screen_w, screen_h = screen
    x = min(max(x, left), left + screen_w - width)
    y = min(max(y, top), top + screen_h - height)
    return x, y


def clamp_to_areas(x, y, width, height, areas):
    """Keep a width x height window fully inside one of areas = [(left, top, width, height)]:
    the one it overlaps most, else the nearest. (The box around all monitors is not
    enough: a spot between two monitors lies on no screen at all.)"""
    def overlap(area):
        left, top, w, h = area
        ox = min(x + width, left + w) - max(x, left)
        oy = min(y + height, top + h) - max(y, top)
        return max(ox, 0) * max(oy, 0)

    def gap(area):
        left, top, w, h = area
        dx = max(left - (x + width), x - (left + w), 0)
        dy = max(top - (y + height), y - (top + h), 0)
        return dx * dx + dy * dy

    best = max(areas, key=lambda area: (overlap(area), -gap(area)))
    return clamp_position(x, y, width, height, best)


def _rounded_rect_points(x0, y0, x1, y1, r, steps=8):
    """Polygon outline of a rectangle with circular corners of radius r."""
    corners = ((x1 - r, y0 + r, -90), (x1 - r, y1 - r, 0), (x0 + r, y1 - r, 90), (x0 + r, y0 + r, 180))
    points = []
    for cx, cy, start in corners:
        for i in range(steps + 1):
            a = math.radians(start + 90 * i / steps)
            points += [cx + r * math.cos(a), cy + r * math.sin(a)]
    return points


class CompactView:
    """Borderless dark widget: age + clock on top, big value with trend arrow and
    delta, a separator, then the 15-minute prediction and the reading time.

    Layout numbers are pixels at 96 dpi, scaled to the screen's real dpi.
    """

    W, H, RADIUS = 250, 90, 12
    SEPARATOR_X = 142

    def __init__(self, root, menu_items, on_moved=None):
        """on_moved() is called after the user has dragged the widget somewhere new."""
        self.root = root
        self._on_moved = on_moved
        s = self._scale = root.winfo_fpixels("1i") / 96.0
        root.overrideredirect(True)
        try:
            root.wm_attributes("-transparentcolor", KEY)  # Windows: see-through rounded corners
            back = KEY
        except tk.TclError:
            back = BG  # Linux/macOS Tk has no transparent colour: dark square corners
        root.configure(bg=back)

        self.canvas = tk.Canvas(root, width=round(self.W * s), height=round(self.H * s),
                                bg=back, highlightthickness=0, bd=0)
        self.canvas.pack()
        c = self.canvas
        c.create_polygon(_rounded_rect_points(1 * s, 1 * s, (self.W - 1) * s, (self.H - 1) * s,
                                              self.RADIUS * s), fill=BG, outline=OUTLINE)

        small = ("Segoe UI", 10, "bold")
        self._items = {
            "age": c.create_text(12 * s, 8 * s, anchor="nw", text="--", fill=FG, font=small),
            "clock": c.create_text((self.W - 12) * s, 8 * s, anchor="ne", text="", fill=FG, font=small),
            "value": c.create_text(12 * s, 57 * s, anchor="w", text="--", fill=FG,
                                   font=("Segoe UI", 30, "bold")),
            "arrow": c.create_text(0, 57 * s, anchor="sw", text="", fill=FG,
                                   font=("Segoe UI", 14, "bold")),
            "delta": c.create_text(0, 57 * s, anchor="nw", text="", fill=FG,
                                   font=("Segoe UI", 11, "bold")),
            "pred": c.create_text((self.SEPARATOR_X + 10) * s, 47 * s, anchor="w", text="",
                                  fill=FG, font=small),
            "time": c.create_text((self.SEPARATOR_X + 10) * s, 69 * s, anchor="w", text="",
                                  fill=MUTED, font=("Segoe UI", 10)),
        }
        c.create_line(self.SEPARATOR_X * s, 36 * s, self.SEPARATOR_X * s, 80 * s, fill=MUTED)
        self._place_trend()

        # Move by dragging anywhere on the widget
        self._drag_offset = None
        self._dragged = False
        c.bind("<ButtonPress-1>", self._start_drag)
        c.bind("<B1-Motion>", self._drag)
        c.bind("<ButtonRelease-1>", self._end_drag)

        # Right-click menu
        self.menu = tk.Menu(root, tearoff=0)
        for item in menu_items:
            if item is None:
                self.menu.add_separator()
            elif len(item) == 3:
                self.menu.add_checkbutton(label=item[0], command=item[1], variable=item[2])
            else:
                self.menu.add_command(label=item[0], command=item[1])
        c.bind("<Button-3>", self._popup_menu)

        # Status tooltip on hover
        self._status = ""
        self._tip = None
        self._tip_label = None
        c.bind("<Enter>", self._show_tip)
        c.bind("<Leave>", self._hide_tip)

    # ---------------------------------------------------------------- content
    def show_reading(self, value_text, value_color, arrow, arrow_color, delta_text):
        self._set("value", value_text, value_color)
        self._set("arrow", arrow, arrow_color)
        self._set("delta", delta_text, arrow_color)
        self._place_trend()

    def show_side(self, prediction_text, reading_time_text):
        self._set("pred", prediction_text)
        self._set("time", reading_time_text)

    def set_age(self, text, warn):
        self._set("age", text, WARN if warn else FG)

    def set_clock(self, text):
        self._set("clock", text)

    def set_status(self, text):
        self._status = text or ""
        if self._tip is not None:
            if self._status:
                self._tip_label.configure(text=self._status)
            else:
                self._hide_tip()

    def clear(self):
        self.show_reading("--", FG, "", FG, "")
        self.show_side("", "")

    # ------------------------------------------------------------- inspection
    def item_text(self, name):
        return self.canvas.itemcget(self._items[name], "text")

    def item_color(self, name):
        return self.canvas.itemcget(self._items[name], "fill")

    def tooltip_text(self):
        if self._tip is not None and self._tip.winfo_exists():
            return self._tip_label.cget("text")
        return None

    # -------------------------------------------------------------- internals
    def _set(self, name, text, color=None):
        options = {"text": text}
        if color is not None:
            options["fill"] = color
        self.canvas.itemconfigure(self._items[name], **options)

    def _place_trend(self):
        """Arrow and delta sit just right of the value, whatever its width."""
        bbox = self.canvas.bbox(self._items["value"])
        x = (bbox[2] if bbox else 12 * self._scale) + 6 * self._scale
        for name in ("arrow", "delta"):
            _, y = self.canvas.coords(self._items[name])
            self.canvas.coords(self._items[name], x, y)

    def _start_drag(self, event):
        self._drag_offset = (event.x_root - self.root.winfo_x(), event.y_root - self.root.winfo_y())
        self._dragged = False

    def _drag(self, event):
        if self._drag_offset is None:
            return
        dx, dy = self._drag_offset
        self.root.geometry(f"+{event.x_root - dx}+{event.y_root - dy}")
        self._dragged = True

    def _end_drag(self, event):
        moved, self._dragged, self._drag_offset = self._dragged, False, None
        if moved and self._on_moved is not None:
            self._on_moved()

    def _popup_menu(self, event):
        try:
            self.menu.tk_popup(event.x_root, event.y_root)
        finally:
            self.menu.grab_release()

    def _show_tip(self, event=None):
        if not self._status or self._tip is not None:
            return
        tip = self._tip = tk.Toplevel(self.root)
        tip.overrideredirect(True)
        tip.wm_attributes("-topmost", True)
        self._tip_label = tk.Label(tip, text=self._status, bg="#2a2a2a", fg=FG,
                                   font=("Segoe UI", 9), padx=6, pady=3, wraplength=round(260 * self._scale))
        self._tip_label.pack()
        tip.geometry(f"+{self.root.winfo_rootx()}+{self.root.winfo_rooty() + self.root.winfo_height() + 4}")

    def _hide_tip(self, event=None):
        if self._tip is not None:
            self._tip.destroy()
        self._tip = None
        self._tip_label = None
