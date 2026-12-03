# Forecasting model

`train.py` trains the occupancy forecasting model that the backend runs with ONNX Runtime (decisions D2 and D8, see the Prediction section of the main README) and writes it to `out/`:

| File | Content |
| --- | --- |
| `out/model-v1.onnx` | One float input `features` `[N, 4]`; one output `occupancy_15`, `occupancy_30`, `occupancy_45`, `occupancy_60` `[N, 1]` per horizon, in % and clipped to [0, 100]. |
| `out/model-v1.json` | Metadata the backend reads: `version`, `features`, `outputs` and `maeByHorizon` (held-out MAE of the ONNX model). |
| `out/training-report-v1.json` | Held-out MAE of the model and of two baselines, and the data settings. The backend ignores it. |

The committed files are the production model. The deployment mounts `out/` into the backend (see `deploy/README.md`).

## Data

There is no real history yet, so the model learns from simulated history (`history.py`):

- 12 weeks of one lot snapshot per minute (Occupancy stores one snapshot per zone every minute), for three lots: the seeded lot (32 spaces) and two bigger ones with less demand. Occupancy is occupied / known spaces, so it moves in steps as in the backend.
- The campus weekday curve and the noise (a slow random walk of up to 4 %) of the sensor simulator (`tools/simulator/daycurve.py`), plus a lighter Friday, a Saturday with only a morning group, an almost empty Sunday and a random demand factor per day.
- About two campus-wide events a week (Monday to Saturday, 09:00-19:00, 1-3 h) that add 8-25 % of the spaces from 30 minutes before they start until 30 minutes after they end.

## Features

`features.py` builds the features exactly as `ForecastCommandServiceImpl` feeds them, in this order:

| Feature | Value |
| --- | --- |
| `occupancy_pct` | Current occupancy of the lot, 0-100. |
| `minute_of_day` | `hour * 60 + minute` in America/Lima (`quadrapp.prediction.time-zone`). |
| `day_of_week` | ISO day in America/Lima, Monday 1 to Sunday 7. |
| `campus_event` | 1 when a campus event overlaps the next 60 minutes (starts before now + 60 min and ends after now), otherwise 0. |

The target of horizon h is the occupancy h minutes later.

## Model and evaluation

One `HistGradientBoostingRegressor` per horizon, trained on the first 10 weeks and evaluated on every minute of the last 2 weeks (training rows whose target falls in those weeks are dropped). The MAE is measured on the exported ONNX model with ONNX Runtime 1.31.1, the version of the backend.

Held-out MAE of `model-v1`, in percentage points:

| Horizon | Model | Persistence (current occupancy) | Weekly slot average (backend fallback) |
| --- | --- | --- | --- |
| 15 min | 1.20 | 1.91 | 3.13 |
| 30 min | 1.60 | 3.40 | 3.13 |
| 45 min | 1.92 | 4.82 | 3.13 |
| 60 min | 2.11 | 6.20 | 3.13 |

These errors are measured on simulated data that follows the same rules as the training data, so they are a lower bound: real occupancy will be less regular. With them the backend reports a HIGH confidence (`1 - MAE / 25`). Retrain with real history once Occupancy has collected some weeks of it, and publish it as `model-v2`.

## Run

Python 3.12, with a virtual environment outside the repository:

```bash
python3.12 -m venv /tmp/quadrapp-model-venv
/tmp/quadrapp-model-venv/bin/pip install -r tools/model/requirements.txt
cd tools/model
/tmp/quadrapp-model-venv/bin/python -m unittest            # feature builder tests
/tmp/quadrapp-model-venv/bin/python train.py               # writes out/model-v1.*
```

The output is identical for the same arguments and requirements. Options: `--weeks` (12), `--holdout-weeks` (2), `--seed`, `--start` (a Monday, 2026-08-31), `--version` (N of `model-vN`, 1) and `--out` (`out/`).

To publish a new model, train it with `--version 2` (the backend loads the highest N that has both files), check the report, and commit `out/model-v2.*`. `TrainedModelArtifactsTest` checks that the committed `model-v1` loads in the backend and returns an occupancy in [0, 100] for every horizon.
