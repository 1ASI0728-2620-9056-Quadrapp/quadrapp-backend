"""Simulated occupancy history of campus parking lots, one lot snapshot per minute.

It reuses the campus weekday curve of the sensor simulator (tools/simulator/daycurve.py) and its
noise (a slow random walk of up to 4 %), and adds what a single simulated day does not have:

- weekly seasonality: Friday is lighter, Saturday has only a morning group and Sunday is almost
  empty;
- day-to-day variation: each day's demand is scaled by a random factor around 1;
- campus events: campus-wide events (about two a week) that add demand from 30 minutes before
  they start until 30 minutes after they end;
- lots of different sizes and demand, so the occupancy is quantised as the backend computes it
  (occupied / known spaces).
"""

from __future__ import annotations

import random
import sys
from dataclasses import dataclass
from datetime import datetime, timedelta
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "simulator"))
from daycurve import CAMPUS_WEEKDAY, occupancy_target  # noqa: E402

from features import TIME_ZONE, CampusEvent  # noqa: E402

# Saturday: morning classes only. Sunday: a few cars all day.
CAMPUS_SATURDAY: tuple[tuple[float, float], ...] = (
    (0.0, 0.02), (7.0, 0.03), (8.0, 0.25), (9.0, 0.42), (12.0, 0.45),
    (13.0, 0.30), (15.0, 0.15), (18.0, 0.06), (24.0, 0.02),
)
CAMPUS_SUNDAY: tuple[tuple[float, float], ...] = (
    (0.0, 0.02), (9.0, 0.03), (11.0, 0.08), (16.0, 0.08), (19.0, 0.03), (24.0, 0.02),
)
# Demand factor per ISO weekday (1 = Monday) on top of the curve.
WEEKDAY_FACTOR = {1: 1.0, 2: 1.02, 3: 1.0, 4: 0.98, 5: 0.88, 6: 1.0, 7: 1.0}
NOISE_STEP = 0.004   # as SimulationSettings.noise_step of the simulator
NOISE_LIMIT = 0.04   # as SimulationSettings.noise_limit
EVENT_RAMP = timedelta(minutes=30)


@dataclass(frozen=True)
class LotProfile:
    name: str
    spaces: int
    demand: float  # share of the campus curve this lot receives


DEFAULT_LOTS = (
    LotProfile("seed-lot", 32, 1.0),      # the lot of tools/seed (4 levels x 8 spaces)
    LotProfile("medium-lot", 80, 0.9),
    LotProfile("large-lot", 150, 0.8),
)


@dataclass(frozen=True)
class LotHistory:
    lot: LotProfile
    start: datetime
    occupancy_pct: np.ndarray  # one value per minute from start


def curve_for(iso_weekday: int) -> tuple[tuple[float, float], ...]:
    return {6: CAMPUS_SATURDAY, 7: CAMPUS_SUNDAY}.get(iso_weekday, CAMPUS_WEEKDAY)


def campus_events(start: datetime, days: int, rng: random.Random) -> list[CampusEvent]:
    """About two campus-wide events a week, Monday to Saturday between 09:00 and 19:00."""
    events = []
    for day in range(days):
        date = start + timedelta(days=day)
        if date.isoweekday() == 7 or rng.random() >= 2 / 6:
            continue
        begin = date + timedelta(minutes=rng.randrange(9 * 60, 19 * 60, 15))
        length = timedelta(minutes=rng.choice((60, 90, 120, 180)))
        events.append(CampusEvent(begin, begin + length, rng.uniform(0.08, 0.25)))
    return events


def event_demand(at: datetime, events: list[CampusEvent]) -> float:
    """Extra share of occupied spaces caused by the events around ``at``."""
    extra = 0.0
    for event in events:
        if event.start - EVENT_RAMP <= at < event.start:
            extra += event.impact * (at - (event.start - EVENT_RAMP)) / EVENT_RAMP
        elif event.start <= at < event.end:
            extra += event.impact
        elif event.end <= at < event.end + EVENT_RAMP:
            extra += event.impact * (1 - (at - event.end) / EVENT_RAMP)
    return extra


def simulate_lot(lot: LotProfile, start: datetime, days: int, events: list[CampusEvent],
                 rng: random.Random) -> LotHistory:
    minutes = days * 24 * 60
    occupancy = np.empty(minutes)
    noise = 0.0
    day_factor = 1.0
    for minute in range(minutes):
        at = start + timedelta(minutes=minute)
        local = at.astimezone(TIME_ZONE)
        if minute % (24 * 60) == 0:
            day_factor = min(1.15, max(0.85, rng.gauss(1.0, 0.05)))
        hour = local.hour + local.minute / 60
        weekday = local.isoweekday()
        share = occupancy_target(hour, curve_for(weekday)) * WEEKDAY_FACTOR[weekday] * day_factor * lot.demand
        share += event_demand(at, events)
        noise = max(-NOISE_LIMIT, min(NOISE_LIMIT, noise + rng.gauss(0, NOISE_STEP)))
        occupied = round(min(1.0, max(0.0, share + noise)) * lot.spaces)
        occupancy[minute] = round(occupied * 100 / lot.spaces, 2)
    return LotHistory(lot, start, occupancy)


def simulate(start: datetime, weeks: int, seed: int, lots=DEFAULT_LOTS
             ) -> tuple[list[LotHistory], list[CampusEvent]]:
    """History of every lot from ``start`` (local midnight) for ``weeks`` weeks."""
    rng = random.Random(seed)
    days = weeks * 7
    events = campus_events(start, days, rng)
    return [simulate_lot(lot, start, days, events, rng) for lot in lots], events
