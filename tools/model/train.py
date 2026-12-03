"""Trains the occupancy forecasting model and exports it for the backend (decisions D2, D8).

1. Simulates ``--weeks`` weeks of per-minute lot occupancy (history.py).
2. Builds the features exactly as the backend feeds them (features.py).
3. Trains one gradient boosting regressor per horizon (15, 30, 45, 60 min) on every week but the
   last ``--holdout-weeks``, and evaluates on those held-out weeks.
4. Writes ``model-v<N>.onnx`` (one float input ``features`` [N, 4], one output
   ``occupancy_<h>`` [N, 1] per horizon, clipped to [0, 100]) and ``model-v<N>.json`` with the
   held-out MAE of the exported ONNX model, plus ``training-report-v<N>.json`` comparing it with
   the persistence baseline and the backend's current fallback (weekly slot average).

The output is deterministic for the same arguments and pinned requirements.

    python train.py --out out
"""

from __future__ import annotations

import argparse
import json
from datetime import datetime
from pathlib import Path

import numpy as np
import onnx
import onnxruntime as ort
from onnx import TensorProto, compose, helper
from skl2onnx import convert_sklearn
from skl2onnx.common.data_types import FloatTensorType
from sklearn.ensemble import HistGradientBoostingRegressor

from features import FEATURES, HORIZONS, TIME_ZONE, build_dataset
from history import simulate

MINUTES_PER_WEEK = 7 * 24 * 60
FALLBACK_SLOT = 15     # ForecastCommandServiceImpl.FALLBACK_SLOT (minutes)
FALLBACK_WEEKS = 8     # ForecastCommandServiceImpl.FALLBACK_WEEKS
TARGET_OPSET = {"": 17, "ai.onnx.ml": 3}
IR_VERSION = 9         # readable by ONNX Runtime 1.15+; the backend uses 1.31


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--weeks", type=int, default=12, help="weeks of simulated history (default 12)")
    parser.add_argument("--holdout-weeks", type=int, default=2, help="last weeks kept for evaluation (default 2)")
    parser.add_argument("--seed", type=int, default=20261203, help="random seed of the simulation and the model")
    parser.add_argument("--start", default="2026-08-31", help="first simulated day, a Monday (Lima)")
    parser.add_argument("--version", type=int, default=1, help="N of model-vN (default 1)")
    parser.add_argument("--out", type=Path, default=Path(__file__).resolve().parent / "out")
    args = parser.parse_args()
    if args.holdout_weeks < 1 or args.weeks - args.holdout_weeks < 2:
        parser.error("Keep at least 2 training weeks and 1 held-out week.")
    return args


def weekly_slot_average(series: np.ndarray, rows: np.ndarray, horizon: int) -> np.ndarray:
    """The backend fallback: mean of the same weekday and 15-minute slot of the target over the
    previous 8 weeks, or the current occupancy with fewer than 2 weeks of data."""
    slot_mean = series[: len(series) // FALLBACK_SLOT * FALLBACK_SLOT].reshape(-1, FALLBACK_SLOT).mean(axis=1)
    slots_per_week = MINUTES_PER_WEEK // FALLBACK_SLOT
    result = np.empty(len(rows))
    for index, row in enumerate(rows):
        slot = (row + horizon) // FALLBACK_SLOT
        past = [slot_mean[slot - k * slots_per_week] for k in range(1, FALLBACK_WEEKS + 1)
                if slot - k * slots_per_week >= 0]
        result[index] = np.mean(past) if len(past) >= 2 else series[row]
    return result


def to_onnx(models: dict[int, HistGradientBoostingRegressor]) -> onnx.ModelProto:
    """One graph: input ``features`` [N, 4] and an output ``occupancy_<h>`` [N, 1] per horizon."""
    nodes, initializers = [], []
    for horizon, model in models.items():
        single = convert_sklearn(model, initial_types=[("features", FloatTensorType([None, len(FEATURES)]))],
                                 target_opset=TARGET_OPSET)
        single = compose.add_prefix(single, f"h{horizon}_", rename_inputs=False)
        (raw_output,) = [output.name for output in single.graph.output]
        nodes.extend(single.graph.node)
        initializers.extend(single.graph.initializer)
        nodes.append(helper.make_node("Clip", [raw_output, "clip_min", "clip_max"], [f"occupancy_{horizon}"]))
    initializers.append(helper.make_tensor("clip_min", TensorProto.FLOAT, [], [0.0]))
    initializers.append(helper.make_tensor("clip_max", TensorProto.FLOAT, [], [100.0]))
    graph = helper.make_graph(
        nodes, "quadrapp_occupancy_forecast",
        [helper.make_tensor_value_info("features", TensorProto.FLOAT, [None, len(FEATURES)])],
        [helper.make_tensor_value_info(f"occupancy_{h}", TensorProto.FLOAT, [None, 1]) for h in models],
        initializers,
    )
    model = helper.make_model(graph, producer_name="quadrapp-tools-model",
                              opset_imports=[helper.make_opsetid(domain, version)
                                             for domain, version in TARGET_OPSET.items()])
    model.ir_version = IR_VERSION
    onnx.checker.check_model(model, full_check=True)
    return model


def mae(expected: np.ndarray, actual: np.ndarray) -> float:
    return float(np.mean(np.abs(expected - actual)))


def main() -> None:
    args = parse_args()
    start = datetime.fromisoformat(args.start).replace(tzinfo=TIME_ZONE)
    if start.isoweekday() != 1:
        raise SystemExit("--start must be a Monday.")
    histories, events = simulate(start, args.weeks, args.seed)
    holdout_start = (args.weeks - args.holdout_weeks) * MINUTES_PER_WEEK

    train_x, train_y, test_x, test_y = [], [], [], []
    baselines = {"persistence": {h: [] for h in HORIZONS}, "weeklySlotAverage": {h: [] for h in HORIZONS}}
    for history in histories:
        x, y = build_dataset(history.start, history.occupancy_pct, events)
        rows = np.arange(len(x))
        training = rows + max(HORIZONS) < holdout_start  # no target inside the held-out weeks
        held_out = rows >= holdout_start
        train_x.append(x[training])
        train_y.append(y[training])
        test_x.append(x[held_out])
        test_y.append(y[held_out])
        for h in HORIZONS:
            baselines["persistence"][h].append(x[held_out, 0])
            baselines["weeklySlotAverage"][h].append(
                weekly_slot_average(history.occupancy_pct, rows[held_out], h))
    train_x, train_y = np.vstack(train_x), np.vstack(train_y)
    test_x, test_y = np.vstack(test_x), np.vstack(test_y)

    models = {}
    for k, h in enumerate(HORIZONS):
        models[h] = HistGradientBoostingRegressor(
            max_iter=200, learning_rate=0.1, max_leaf_nodes=31, min_samples_leaf=50,
            l2_regularization=1.0, early_stopping=False, random_state=args.seed,
        ).fit(train_x, train_y[:, k])

    onnx_model = to_onnx(models)
    session = ort.InferenceSession(onnx_model.SerializeToString(), providers=["CPUExecutionProvider"])
    outputs = session.run([f"occupancy_{h}" for h in HORIZONS], {"features": test_x.astype(np.float32)})

    version = f"v{args.version}"
    model_mae, report = {}, {"version": version, "evaluation": {}}
    for k, h in enumerate(HORIZONS):
        predicted = outputs[k][:, 0].astype(np.float64)
        model_mae[str(h)] = round(mae(test_y[:, k], predicted), 2)
        sklearn_gap = float(np.max(np.abs(np.clip(models[h].predict(test_x), 0, 100) - predicted)))
        report["evaluation"][str(h)] = {
            "model": model_mae[str(h)],
            "persistence": round(mae(test_y[:, k], np.concatenate(baselines["persistence"][h])), 2),
            "weeklySlotAverage": round(mae(test_y[:, k], np.concatenate(baselines["weeklySlotAverage"][h])), 2),
            "maxOnnxVsSklearnGap": round(sklearn_gap, 4),
        }
    report["data"] = {
        "weeks": args.weeks, "holdoutWeeks": args.holdout_weeks, "seed": args.seed, "start": args.start,
        "lots": [{"name": h.lot.name, "spaces": h.lot.spaces, "demand": h.lot.demand} for h in histories],
        "campusEvents": len(events), "trainingRows": int(len(train_x)), "heldOutRows": int(len(test_x)),
        "snapshotGranularityMinutes": 1, "timeZone": str(TIME_ZONE),
    }
    report["note"] = ("MAE in percentage points on the held-out weeks, every minute of every lot. "
                      "weeklySlotAverage is the backend fallback used when no model is loaded.")

    metadata = {
        "version": version,
        "features": list(FEATURES),
        "outputs": {str(h): f"occupancy_{h}" for h in HORIZONS},
        "maeByHorizon": model_mae,
    }
    args.out.mkdir(parents=True, exist_ok=True)
    onnx.save(onnx_model, args.out / f"model-{version}.onnx")
    (args.out / f"model-{version}.json").write_text(json.dumps(metadata, indent=2) + "\n")
    (args.out / f"training-report-{version}.json").write_text(json.dumps(report, indent=2) + "\n")

    print(f"{'horizon':>8} {'model':>8} {'persistence':>12} {'weekly-slot':>12}")
    for h in HORIZONS:
        row = report["evaluation"][str(h)]
        print(f"{h:>8} {row['model']:>8.2f} {row['persistence']:>12.2f} {row['weeklySlotAverage']:>12.2f}")
    print(f"Wrote {args.out / f'model-{version}.onnx'} and its metadata.")


if __name__ == "__main__":
    main()
