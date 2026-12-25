"""Summarize measured frame intervals, without launching or controlling Minecraft."""
import argparse
import csv
import json
from pathlib import Path
import numpy as np


def summarize(path, column):
    with path.open(encoding='utf-8-sig', newline='') as f:
        values = np.array([float(row[column]) for row in csv.DictReader(f)])
    if len(values) < 100 or not np.isfinite(values).all() or values.min() <= 0:
        raise ValueError(f'{path}: need at least 100 positive finite intervals in ms')
    worst = np.sort(values)[-int(np.ceil(len(values)/100)):]
    return dict(frames=len(values), mean_ms=values.mean(), p95_ms=np.percentile(values, 95),
                p99_ms=np.percentile(values, 99), max_ms=values.max(),
                fps=1000/values.mean(), low_1pct_fps=1000/worst.mean())


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('baseline', type=Path)
    parser.add_argument('runs', type=Path, nargs='+')
    parser.add_argument('--column', default='frame_ms')
    args = parser.parse_args()
    base = summarize(args.baseline, args.column)
    print(json.dumps(dict(baseline=base)))
    for run in args.runs:
        stats = summarize(run, args.column)
        stats['delta_p99_ms'] = stats['p99_ms'] - base['p99_ms']
        print(json.dumps(dict(run=str(run), stats=stats)))
