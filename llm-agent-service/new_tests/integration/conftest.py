"""Fixtures for the independent new_tests/integration suite.

Deliberately not shared with tests/conftest.py - this suite must remain
runnable without any dependency on the existing tests/ tree.
"""
import pytest


@pytest.fixture
def geocoding_json():
    return {
        "results": [
            {"name": "Kyiv", "country": "Ukraine", "latitude": 50.45, "longitude": 30.52}
        ]
    }


@pytest.fixture
def forecast_json():
    return {
        "current": {
            "temperature_2m": 14.0, "apparent_temperature": 11.0,
            "relative_humidity_2m": 65, "precipitation": 0.0,
            "rain": 0.0, "snowfall": 0.0, "weather_code": 3,
            "cloud_cover": 80, "wind_speed_10m": 12.0,
            "wind_gusts_10m": 20.0, "is_day": 1,
        },
        "daily": {
            "temperature_2m_max": [16.0], "temperature_2m_min": [8.0],
            "precipitation_sum": [0.0], "weather_code": [3],
            "wind_speed_10m_max": [25.0], "uv_index_max": [4.0],
        },
    }
