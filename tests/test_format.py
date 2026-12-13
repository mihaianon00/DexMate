"""Task 2: pure formatting / colour / positioning helpers of the compact widget."""
from dexmate_view import (FG, HIGH, LOW, MUTED, clamp_position, clamp_to_areas, format_age,
                          format_delta, format_prediction, format_value, trend_color, value_color)


def test_format_value():
    assert format_value(91, "mgdl") == "91"
    assert format_value(90.6, "mgdl") == "91"
    assert format_value(10.83, "mmol") == "10.8"


def test_format_delta():
    assert format_delta(-2, "mgdl") == "-2"
    assert format_delta(3, "mgdl") == "+3"
    assert format_delta(0.4, "mgdl") == "0"
    assert format_delta(-0.12, "mmol") == "-0.1"
    assert format_delta(0.02, "mmol") == "0.0"
    assert format_delta(None, "mgdl") == ""


def test_format_prediction():
    assert format_prediction(84.4, "mgdl") == "15′: 84"
    assert format_prediction(4.66, "mmol") == "15′: 4.7"
    assert format_prediction(None, "mgdl") == "15′: –"


def test_format_age():
    assert format_age(None) == "--"
    assert format_age(0) == "now"
    assert format_age(1) == "1 min ago"
    assert format_age(42) == "42 min ago"


def test_value_color():
    assert value_color(91, 70.2, 216) == FG
    assert value_color(250, 70.2, 216) == HIGH
    assert value_color(60, 70.2, 216) == LOW


def test_trend_color():
    assert trend_color("↓↓") == LOW
    assert trend_color("↑↑") == LOW
    assert trend_color("↓") == HIGH
    assert trend_color("↑") == HIGH
    assert trend_color("→") == FG
    assert trend_color("↗") == FG
    assert trend_color("?") == MUTED


def test_clamp_position():
    assert clamp_position(100, 100, 250, 90, (0, 0, 1920, 1040)) == (100, 100)
    assert clamp_position(3000, -50, 250, 90, (0, 0, 1920, 1040)) == (1670, 0)
    assert clamp_position(-2000, 500, 250, 90, (-1920, 0, 3840, 1080)) == (-1920, 500)


def test_clamp_to_areas_lands_on_a_real_monitor():
    laptop, external = (0, 0, 1920, 1040), (1920, -360, 2560, 1400)
    # Saved above the laptop when the external screen sat there; that spot is now
    # inside the box around both screens but on neither of them
    assert clamp_to_areas(300, -900, 250, 90, [laptop, external]) == (300, 0)
    # Mostly on the external screen: stays there, pulled fully onto it
    assert clamp_to_areas(1900, 100, 250, 90, [laptop, external]) == (1920, 100)
    # One screen: kept inside its work area (above the taskbar)
    assert clamp_to_areas(9000, 9000, 250, 90, [laptop]) == (1670, 950)
