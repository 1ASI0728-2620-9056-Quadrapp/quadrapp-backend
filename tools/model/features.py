"""Model features, built exactly as the backend feeds them to the ONNX model.

Mirrors ``ForecastCommandServiceImpl.features`` and ``profileOf``:

- ``occupancy_pct``: occupied / (free + occupied) * 100 of the lot at the forecast moment.
- ``minute_of_day``: ``hour * 60 + minute`` of that moment in ``quadrapp.prediction.time-zone``
  (America/Lima).
- ``day_of_week``: ISO day of week in that time zone (Monday 1 ... Sunday 7).
- ``campus_event``: 1.0 when a campus event overlaps the forecast window ``[now, now + 60 min)``
  (start before ``now + 60 min`` and end after ``now``), otherwise 0.0.

The training history has one lot snapshot per minute (Occupancy stores one per zone every
minute), so a series is indexed by whole minutes from its start.
"""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

import numpy as np

TIME_ZONE = ZoneInfo("America/Lima")
FEATURES = ("occupancy_pct", "minute_of_day", "day_of_week", "campus_event")
HORIZONS = (15, 30, 45, 60)
FORECAST_WINDOW = timedelta(minutes=60)


@dataclass(frozen=True)
class CampusEvent:
    start: datetime
    end: datetime
    impact: float


def time_features(at: datetime) -> tuple[int, int]:
    """(minute_of_day, day_of_week) of an aware instant in the backend time zone."""
    local = at.astimezone(TIME_ZONE)
    return local.hour * 60 + local.minute, local.isoweekday()


def campus_event_ahead(at: datetime, events: list[CampusEvent]) -> bool:
    """True when an event overlaps the forecast window [at, at + 60 min)."""
    window_end = at + FORECAST_WINDOW
    return any(event.start < window_end and event.end > at for event in events)


def feature_row(occupancy_pct: float, at: datetime, events: list[CampusEvent]) -> list[float]:
    """One input row, in the order of FEATURES."""
    minute_of_day, day_of_week = time_features(at)
    return [float(occupancy_pct), float(minute_of_day), float(day_of_week),
            1.0 if campus_event_ahead(at, events) else 0.0]


def build_dataset(start: datetime, occupancy_pct: np.ndarray, events: list[CampusEvent]
                  ) -> tuple[np.ndarray, np.ndarray]:
    """Features X [n, 4] and targets Y [n, len(HORIZONS)] of a per-minute series.

    Row i is the forecast made at ``start + i minutes``; ``Y[i, k]`` is the observed occupancy
    ``HORIZONS[k]`` minutes later. Only rows whose every horizon is inside the series are kept.
    """
    occupancy_pct = np.asarray(occupancy_pct, dtype=np.float64)
    rows = len(occupancy_pct) - max(HORIZONS)
    if rows <= 0:
        raise ValueError("The series is shorter than the longest horizon.")
    minute = np.arange(rows)

    minute_of_day = np.empty(rows)
    day_of_week = np.empty(rows)
    for i in minute:
        minute_of_day[i], day_of_week[i] = time_features(start + timedelta(minutes=int(i)))

    # start < t + 60 and end > t, with every instant in minutes since the series start.
    window = FORECAST_WINDOW.total_seconds() / 60
    event_ahead = np.zeros(rows, dtype=bool)
    for event in events:
        event_start = (event.start - start).total_seconds() / 60
        event_end = (event.end - start).total_seconds() / 60
        event_ahead |= (event_start < minute + window) & (event_end > minute)

    x = np.column_stack([occupancy_pct[:rows], minute_of_day, day_of_week, event_ahead.astype(np.float64)])
    y = np.column_stack([occupancy_pct[minute + h] for h in HORIZONS])
    return x, y
