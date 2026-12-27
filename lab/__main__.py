"""Run the generated demonstration. No input files or real-data mode."""

import argparse
import json
from pathlib import Path

import numpy as np

from .analysis import draws, report
from .replay import replay
from .synthetic import PLAN, streams, tables


def main():
    argparse.ArgumentParser(description=__doc__).parse_args()
    indices = draws()
    output = Path(__file__).resolve().parent / "output"
    output.mkdir(mode=0o700, exist_ok=True)
    np.save(output / "synthetic-days.npy", indices, allow_pickle=False)
    summary = report(replay(streams(tables()), PLAN), indices)
    (output / "synthetic-report.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n")
    print("SYNTHETIC ONLY — generated fixture, no experimental verdict")
    print(summary["overall"]["counts"])
    print("Daily scores, paired comparisons and draw indices saved in lab/output/")


if __name__ == "__main__":
    main()
