"""Task 1: mg/dL is the default unit, and the default target range follows the unit."""
import pytest


def test_no_settings_defaults_to_mgdl(make_app):
    app = make_app(None)
    assert app.unit == "mgdl"
    assert app.target_range == pytest.approx((70.2, 216.0))


def test_settings_without_unit_defaults_to_mgdl(make_app):
    app = make_app({"data_source": "Nightscout"})
    assert app.unit == "mgdl"
    assert app.target_range == pytest.approx((70.2, 216.0))


def test_saved_mmol_kept(make_app):
    app = make_app({"data_source": "Nightscout", "unit": "mmol", "min_value": 4.0, "max_value": 10.0})
    assert app.unit == "mmol"
    assert app.target_range == pytest.approx((4.0, 10.0))


def test_saved_mgdl_range_converted(make_app):
    app = make_app({"data_source": "Nightscout", "unit": "mgdl", "min_value": 4.0, "max_value": 10.0})
    assert app.target_range == pytest.approx((72.0, 180.0))
