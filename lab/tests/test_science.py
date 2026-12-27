import unittest
from fractions import Fraction as F
from hashlib import sha256

import numpy as np

from lab.analysis import draws, paired, report
from lab.models import History, LEVEL
from lab.replay import replay
from lab.synthetic import PLAN, streams, tables


class Models(unittest.TestCase):
    def setUp(self):
        self.apps = {("pkg", f"pkg.Main{i}", 0): str(i) for i in range(30)}
        self.a, self.b, self.c = list(self.apps)[:3]
        self.model = History()

    def test_exact_smoothing_unknown_and_joint(self):
        model = self.model
        for values in model.distributions(self.apps, 0, None).values():
            self.assertEqual(set(values.values()), {F(1, 30)})
        model.learn(self.a, 0, None)
        dist = model.distributions(self.apps, 0, None)
        self.assertEqual(dist["B0"][self.a], F(31, 60))
        self.assertEqual(dist["B0"][self.b], F(1, 60))
        self.assertEqual(dist["M2"][self.a], (4 * F(31, 60) + 1) / 5)
        other = model.distributions(self.apps, 1, None)
        self.assertEqual(other["B3"], dist["B3"])
        for m in ["B2", "M1"]:
            self.assertEqual(other[m][self.a], F(1, 30))
        self.assertEqual(model.distributions(self.apps, 0, ("x", "x.A"))["B3"][self.a], F(1, 30))
        for m in LEVEL:
            self.assertEqual(sum(other[m].values()), 1)

    def test_distinct_recency_and_dynamic_candidate_filter(self):
        for a in [self.a, self.c, self.b, self.a]:
            self.model.learn(a, 0, None)
        d = self.model.distributions(self.apps, 0, None)
        self.assertEqual([d["B1"][a] for a in (self.a, self.b, self.c)], [F(6, 11), F(3, 11), F(2, 11)])
        d = self.model.distributions({self.b: "B", self.c: "C"}, 0, None)
        self.assertEqual(d["B1"][self.b], F(2, 3))
        self.assertEqual(d["B0"][self.b], F(1, 2))
        with self.assertRaises(ValueError):
            self.model.predict({}, 0, None)

    def test_ties_casefold_and_numeric_profiles(self):
        keys = [("z", "Z", 0), ("a", "A", 10), ("a", "A", 2), ("a", "B", 0)]
        labels = dict(zip(keys, ["SS", "ß", "ss", "SS"]))
        for order in self.model.predict(labels, 3, None).values():
            self.assertEqual(order, tuple(sorted(keys)))


class Comparison(unittest.TestCase):
    def test_frozen_draw_and_repeatability(self):
        indices = draws()
        self.assertEqual(indices.shape, (10_000, 14))
        self.assertEqual(sha256(indices.astype("<i8").tobytes()).hexdigest(),
                         "e8f828f48484062af4b592845f2559d44915b1479341957cbcbad06d579e4a41")
        r = replay(streams(tables()), PLAN)
        info = report(r, indices)
        self.assertEqual(info, report(r, draws()))
        self.assertEqual(info["overall"]["counts"]["scored"], 29)
        self.assertEqual(info["bootstrap"]["informative_days"], 13)
        self.assertIsNone(info["daily"][PLAN.days[6].isoformat()]["scores"]["B0"]["MRR"])

    def test_paired_weighted_reselection(self):
        # B0 wins day 1, B1 wins day 2. B2 ties the reselected best on each
        # homogeneous draw but gains exactly 1/10 on the observed mix.
        n = np.array([9, 1])
        hits = np.array([[9, 0, 9, 0, 0, 0], [0, 1, 1, 0, 0, 0]])
        result = paired(n, hits, np.array([[0, 0], [1, 1], [1, 0]]))
        b2 = result["comparisons"]["B2"]
        self.assertEqual(b2["gain"], .1)
        self.assertEqual(b2["interval"][0], 0)
        self.assertAlmostEqual(b2["interval"][1], .095)
        self.assertFalse(b2["superior"])

    def test_strict_bound_and_simpler_incumbent(self):
        hits = np.tile([1, 1, 1, 2, 2, 2], (14, 1))
        result = paired(np.full(14, 2), hits, draws())
        self.assertEqual(result["preferred"], "B3")
        self.assertFalse(result["comparisons"]["M2"]["superior"])
        self.assertEqual(paired(np.ones(14, int), np.ones((14, 6), int), draws())["preferred"], "B0")

    def test_undefined_and_sparse_draws(self):
        n = np.zeros(14, int)
        hits = np.zeros((14, 6), int)
        result = paired(n, hits, draws())
        self.assertEqual(result["undefined_draws"], 10000)
        self.assertIsNone(result["preferred"])
        n[0] = hits[0, 2] = 1
        result = paired(n, hits, draws())
        self.assertGreater(result["undefined_draws"], 0)
        self.assertEqual(result["comparisons"]["B2"]["interval"], [1, 1])
        self.assertFalse(result["comparisons"]["B2"]["superior"])

    def test_zero_denominators_and_invalid_draws(self):
        data = tables()
        data["launch_events"].clear()
        result = replay(streams(data), PLAN)
        metrics = report(result, draws())
        self.assertEqual(metrics["overall"]["counts"]["scored"], 0)
        self.assertEqual(metrics["overall"]["counts"]["successful_visits"], 0)
        self.assertIsNone(metrics["overall"]["coverage"])
        with self.assertRaises(ValueError):
            report(result, np.zeros((10000, 14), dtype=np.int64))
