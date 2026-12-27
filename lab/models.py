"""Experiment 001 §5. Identity is (package, fully qualified activity, numeric serial)."""

from collections import Counter, defaultdict
from fractions import Fraction

LEVEL = {"B0": 1, "B1": 1, "B2": 2, "B3": 3, "M1": 4, "M2": 5}
App = tuple[str, str, int]
Previous = tuple[str, str] | None  # None is one shared UNKNOWN bucket.


def contexts(block: int, previous: Previous):
    return {"B0": (), "B2": block, "B3": previous, "M1": (block, previous)}


class History:
    """Only replay confirmation events may mutate this state."""

    def __init__(self):
        self.counts = defaultdict(Counter)
        self.recency = {}  # oldest first, distinct

    def learn(self, target: App, block: int, previous: Previous):
        for key in contexts(block, previous).items():
            self.counts[key][target] += 1
        self.recency.pop(target, None)
        self.recency[target] = None

    def distributions(self, labels: dict[App, str], block: int, previous: Previous):
        if not labels or block not in range(4):
            raise ValueError("empty candidates or invalid block")
        k = len(labels)
        dist = {}
        for model, ctx in contexts(block, previous).items():
            counts = self.counts.get((model, ctx), Counter())
            total = sum(counts[a] for a in labels)
            dist[model] = {a: Fraction(counts[a] * k + 1, k * (total + 1)) for a in labels}

        recent = (a for a in reversed(self.recency) if a in labels)
        weights = {a: Fraction(1, rank) for rank, a in enumerate(recent, 1)}
        normalizer = sum(weights.values())
        dist["B1"] = {a: weights.get(a, Fraction()) / normalizer if weights else Fraction(1, k)
                      for a in labels}
        dist["M2"] = {a: sum(p[a] for p in dist.values()) / 5 for a in labels}
        return dist

    def predict(self, labels: dict[App, str], block: int, previous: Previous):
        dist = self.distributions(labels, block, previous)
        return {model: tuple(sorted(labels, key=lambda a: (-dist[model][a], labels[a].casefold(), a)))
                for model in LEVEL}
