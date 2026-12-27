"""Saved-outcome metrics and the frozen paired day bootstrap."""

from collections import Counter
from fractions import Fraction
from hashlib import sha256
import sys
import unicodedata

import numpy as np

from .contract import DIGEST
from .models import LEVEL

DRAW_DIGEST = "e8f828f48484062af4b592845f2559d44915b1479341957cbcbad06d579e4a41"
DENOMINATORS = ("entries", "zero_selection", "attempts", "failures", "orphans", "extras",
                "successful_visits", "scored", "unseen", "unknown_scored", "maintenance_entries",
                "maintenance_scored", "uncovered_ms")


def draws():
    if np.__version__ != "2.5.5":
        raise RuntimeError("install the pinned Lab NumPy version")
    return np.random.Generator(np.random.PCG64(1)).integers(0, 14, (10_000, 14), dtype=np.int64)


def metrics(visits, counts):
    scored = [v for v in visits if v.ranks]
    n = len(scored)
    scores = {}
    for model in LEVEL:
        ranks = [v.ranks[model] for v in scored]
        scores[model] = {f"HR@{k}": sum(r <= k for r in ranks) / n if n else None for k in (1, 3, 5)}
        scores[model]["MRR"] = float(sum(Fraction(1, r) for r in ranks) / n) if n else None
    return {"counts": {**dict.fromkeys(DENOMINATORS, 0), **counts}, "scores": scores,
            "coverage": n / counts["successful_visits"] if counts["successful_visits"] else None,
            "unseen_rate": sum(v.unseen for v in scored) / n if n else None}


def paired(totals, hits, indices):
    """Compare against the best strictly simpler model, including in every draw."""
    n = len(totals)
    if hits.shape != (n, len(LEVEL)) or indices.ndim != 2 or indices.shape[1] != n:
        raise ValueError("inconsistent paired counts")
    if (totals < 0).any() or (hits < 0).any() or (hits > totals[:, None]).any():
        raise ValueError("invalid hit counts")
    sampled_n = totals[indices].sum(axis=1)
    valid = sampled_n > 0
    sampled_hits = hits[indices].sum(axis=1)[valid]
    observed = hits.sum(axis=0)
    empty = int((~valid).sum())
    informative = int(np.count_nonzero(totals))
    # B0 wins a level-one HR@3 tie by the approved cost rule.
    choice = ("B0" if observed[0] >= observed[1] else "B1") if informative else None
    comparisons = {}
    for j, (model, complexity) in enumerate(LEVEL.items()):
        if complexity == 1:
            continue
        simpler = [i for i, level in enumerate(LEVEL.values()) if level < complexity]
        diff = sampled_hits[:, j] - sampled_hits[:, simpler].max(axis=1)
        gains = diff / sampled_n[valid]
        low, high = np.percentile(gains, [2.5, 97.5], method="linear").tolist() if gains.size else (None, None)
        gain = int(observed[j] - max(observed[simpler])) / int(totals.sum()) if informative else None
        promote = bool(n == 14 and not empty and informative >= 2 and low is not None and low > 0)
        comparisons[model] = {"gain": gain, "interval": [low, high], "superior": promote}
        if promote:
            choice = model
    return {"informative_days": informative, "undefined_draws": empty,
            "comparisons": comparisons, "preferred": choice}


def report(replay, indices):
    days = list(replay.counts)
    daily = {}
    hits = []
    for day in days:
        visits = [v for v in replay.visits if v.day == day]
        daily[day.isoformat()] = metrics(visits, replay.counts[day])
        hits.append([sum(v.ranks[m] <= 3 for v in visits if v.ranks) for m in LEVEL])
    totals = np.array([replay.counts[d]["scored"] for d in days], dtype=np.int64)
    digest = sha256(indices.astype("<i8").tobytes()).hexdigest()
    if len(days) != 14 or indices.shape != (10_000, 14) or indices.dtype != np.int64 or digest != DRAW_DIGEST:
        raise ValueError("incomplete study or incorrect draws")
    counts = Counter()
    for day in replay.counts.values():
        counts.update(day)
    return {
        "source": "synthetic", "source_policy": 1, "effective_policy": 2, "policy_sha256": DIGEST,
        "python": sys.version.split()[0], "unicode": unicodedata.unidata_version, "numpy": np.__version__,
        "draws_sha256": digest,
        "snapshot_imports": dict(replay.imports), "snapshot_quality": dict(replay.quality), "daily": daily,
        "overall": metrics(replay.visits, counts),
        "bootstrap": paired(totals, np.array(hits, dtype=np.int64), indices),
        "limits": "Single user, correlated days, small sample and multiple model comparisons.",
    }
