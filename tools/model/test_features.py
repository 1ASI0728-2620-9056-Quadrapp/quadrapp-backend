"""Unit tests of the feature builder. Run from tools/model: python -m unittest"""

import unittest
from datetime import datetime, timedelta, timezone

import numpy as np

from features import (FEATURES, HORIZONS, CampusEvent, build_dataset, campus_event_ahead,
                      feature_row, time_features)

UTC = timezone.utc


class TimeFeaturesTest(unittest.TestCase):

    def test_uses_the_lima_time_zone(self):
        # 05:30 UTC on Thursday 2026-12-03 is 00:30 on Thursday in Lima (UTC-5).
        self.assertEqual(time_features(datetime(2026, 12, 3, 5, 30, tzinfo=UTC)), (30, 4))
        # 04:59 UTC on Monday 2026-12-07 is still Sunday 23:59 in Lima.
        self.assertEqual(time_features(datetime(2026, 12, 7, 4, 59, tzinfo=UTC)), (1439, 7))


class CampusEventAheadTest(unittest.TestCase):
    NOW = datetime(2026, 12, 3, 15, 0, tzinfo=UTC)

    def event(self, start_minutes, end_minutes):
        return CampusEvent(self.NOW + timedelta(minutes=start_minutes),
                           self.NOW + timedelta(minutes=end_minutes), 0.2)

    def test_an_event_overlapping_the_next_60_minutes_counts(self):
        self.assertTrue(campus_event_ahead(self.NOW, [self.event(59, 120)]))
        self.assertTrue(campus_event_ahead(self.NOW, [self.event(-30, 1)]))

    def test_the_window_excludes_its_end_and_events_already_over(self):
        self.assertFalse(campus_event_ahead(self.NOW, [self.event(60, 120)]))
        self.assertFalse(campus_event_ahead(self.NOW, [self.event(-90, 0)]))
        self.assertFalse(campus_event_ahead(self.NOW, []))


class FeatureRowTest(unittest.TestCase):

    def test_follows_the_order_of_the_metadata(self):
        self.assertEqual(FEATURES, ("occupancy_pct", "minute_of_day", "day_of_week", "campus_event"))
        at = datetime(2026, 12, 1, 13, 0, tzinfo=UTC)  # Tuesday 08:00 in Lima
        row = feature_row(60.0, at, [CampusEvent(at + timedelta(minutes=30), at + timedelta(hours=2), 0.1)])
        self.assertEqual(row, [60.0, 480.0, 2.0, 1.0])


class BuildDatasetTest(unittest.TestCase):

    def test_targets_are_the_occupancy_each_horizon_later(self):
        start = datetime(2026, 12, 1, 5, 0, tzinfo=UTC)
        series = np.arange(200, dtype=float) / 2
        event = CampusEvent(start + timedelta(minutes=100), start + timedelta(minutes=130), 0.2)

        x, y = build_dataset(start, series, [event])

        self.assertEqual(x.shape, (200 - max(HORIZONS), len(FEATURES)))
        self.assertEqual(y.shape, (200 - max(HORIZONS), len(HORIZONS)))
        for i in (0, 17, len(x) - 1):
            at = start + timedelta(minutes=i)
            self.assertEqual(list(x[i]), feature_row(series[i], at, [event]))
            self.assertEqual(list(y[i]), [series[i + h] for h in HORIZONS])
        # The event starts at minute 100: rows 41..129 have it ahead.
        self.assertEqual(np.flatnonzero(x[:, 3]).tolist(), list(range(41, 130)))

    def test_rejects_a_series_shorter_than_the_longest_horizon(self):
        with self.assertRaises(ValueError):
            build_dataset(datetime(2026, 12, 1, tzinfo=UTC), np.zeros(60), [])


if __name__ == "__main__":
    unittest.main()
