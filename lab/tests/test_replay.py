import re
import unittest
from unittest.mock import patch

from lab.contract import COLUMNS, ROOT, Catalogue, Usage, coverage, exclusions, read_streams, verify_snapshot
from lab.models import LEVEL
from lab.replay import DAY, Plan, replay
from lab.synthetic import FIXTURE_DIGESTS, PLAN, S, _field, identity, streams, tables


def fixture():
    return read_streams(streams(tables()))


def run(data, plan=PLAN):
    return replay(streams(data), plan)


def usage(events, end=100):
    rows, logs = [], []
    for batch, at, pkg, cls in events:
        index = sum(r["import_batch_id"] == batch for r in rows)
        rows.append(dict(import_batch_id=batch, event_wall_ms=at, event_type=1,
                         event_elapsed_realtime_ms=None, original_order_index=index, package_name=pkg,
                         class_name=cls, dedup_key=f"{at}|1|{pkg}|{cls or ''}|0"))
    for batch in {r[0] for r in events}:
        n = sum(r["import_batch_id"] == batch for r in rows)
        logs.append(dict(import_batch_id=batch, raw_count=n, inserted_count=n, deduplicated_count=0,
                         query_start_wall_ms=0, query_end_wall_ms=end, gap_notes=None, status="success"))
    return Usage(rows, logs)


class Contract(unittest.TestCase):
    def test_kotlin_csv_whitespace(self):
        self.assertEqual(_field("\u0085A"), "\u0085A")
        self.assertEqual(_field("A\u00a0"), '"A\u00a0"')
        self.assertEqual(_field(""), '""')
        self.assertEqual(_field(None), "")

    def test_fixture_manifest_catches_valid_csv_mutation(self):
        data = streams(tables())
        verify_snapshot(data, FIXTURE_DIGESTS)
        for name in data:
            with self.subTest(name=name), self.assertRaises(ValueError):
                changed = data[name].replace(b"Asia/Kolkata", b"Asia/Calcutta", 1)
                verify_snapshot({**data, name: changed}, FIXTURE_DIGESTS)
        with self.assertRaises(ValueError):
            verify_snapshot(data, {})

    def test_v1_column_order_and_csv(self):
        schema = (ROOT / "app/src/main/java/com/reflect/launcher/CollectorSchema.kt").read_text()
        for name, cols in COLUMNS.items():
            pattern = name[:-4].upper() + r"_COLUMNS: List<String> = listOf\((.*?)\)"
            self.assertEqual(cols, re.findall(r'"(\w+)"', re.search(pattern, schema, re.S)[1]))
        self.assertEqual(fixture()["catalogue_history"][0]["historical_label"], 'A, "雪"\r\n🌙')

    def test_reject_tampering(self):
        for key, field, value in [("home_sessions", "exclusion_policy_version", "2"),
                                  ("usage_events", "event_elapsed_realtime_ms", 12),
                                  ("usage_events", "dedup_key", "forged"),
                                  ("usage_events", "package_name", ""),
                                  ("import_log", "inserted_count", 9)]:
            with self.subTest(field=field), self.assertRaises(ValueError):
                data = tables()
                data[key][0][field] = value
                run(data)
        data = tables()
        data["launch_events"].append(data["launch_events"][0])
        with self.assertRaises(ValueError):
            run(data)
        with patch("lab.contract.POLICY") as policy:
            policy.read_bytes.return_value = b"altered"
            with self.assertRaises(ValueError):
                exclusions()

    def test_exact_policy_v2(self):
        real = ("b", 5, "real", ".Main")
        future = ("b", 31, "future", "F")
        for value in exclusions() | {"com.oppo.launcher/.Launcher"}:
            pkg, _, cls = value.partition("/")
            excluded = ("b", 20, pkg, cls or "Home")
            history = usage([real, excluded, future])
            self.assertEqual(history.previous(30, 5), (("real", "real.Main"), 25, "resolved"))
            self.assertIsNone(history.previous(30, 6)[0])
            if cls:
                self.assertEqual(usage([real, ("b", 20, pkg, cls + "Other")]).previous(30, 5)[1], 10)
                self.assertEqual(usage([real, ("b", 20, "other", cls)]).previous(30, 5)[1], 10)
        self.assertIsNotNone(usage([("b", 20, "com.oppo.launcher", ".RecentsActivity")]).previous(30, 0)[0])

    def test_order_cut_and_winner_identity(self):
        a = ("a", 10, "p", ".Main")
        b = ("b", 10, "p", "p.Main")
        c = ("b", 10, "q", "q.Main")
        self.assertEqual(usage([a, b]).previous(10, 0)[0], ("p", "p.Main"))
        self.assertEqual(usage([a, c]).previous(10, 0)[2], "ambiguous_order")
        self.assertEqual(usage([b, c]).previous(10, 0)[0], ("q", "q.Main"))
        self.assertEqual(usage([a, ("b", 11, "p", None)]).previous(11, 0)[2], "missing_activity")
        self.assertEqual(usage([a], end=11).previous(11, 0)[2], "coverage")

    def test_holes_and_backfills(self):
        def log(start, end, status="success", notes=""):
            return dict(query_start_wall_ms=start, query_end_wall_ms=end, status=status, gap_notes=notes)
        r = coverage([log(0, 10), log(10, 15, "partial"), log(15, 100), log(35, 30, "failed"),
                      log(40, 90, notes="clockJump:backwardMs=60>55; clockJump:backfillMs=60>45")])
        self.assertEqual(r, [(0, 10), (15, 30), (35, 45), (60, 100)])
        history = usage([("b", 9, "p", "Main")])
        history.ranges = r
        self.assertEqual(history.previous(16, 0)[2], "coverage")


class CatalogueTests(unittest.TestCase):
    def test_no_future_leak_and_recovery(self):
        data = fixture()
        initial, home = data["catalogue_history"], data["home_sessions"][1]
        at = int(home["entry_elapsed_realtime_ms"])
        new = dict(initial[0], catalogue_seq="2", change_type="UPDATED", historical_label="Later",
                   effective_elapsed_realtime_ms=str(at), effective_wall_ms=home["entry_wall_ms"])
        before, reason = Catalogue(initial + [new]).at_entry(home)
        self.assertNotIn("Later", before.values())
        self.assertEqual(reason, "inventory_change")
        new.update(effective_elapsed_realtime_ms=str(at-1), effective_wall_ms=str(S+2000))
        self.assertFalse(Catalogue(initial + [new]).at_entry(home)[0])
        home.update(boot_count="2", catalogue_seq="3")
        self.assertFalse(Catalogue(initial).at_entry(home)[0])
        snap = dict(initial[0], catalogue_seq="3", change_type="SNAPSHOT", boot_count="2",
                    gap_note="completeSnapshot:2")
        self.assertFalse(Catalogue(initial + [snap]).at_entry(home)[0])
        snap["gap_note"] = "completeSnapshot:1"
        self.assertEqual(len(Catalogue(initial + [snap]).at_entry(home)[0]), 1)
        home["boot_count"] = None
        self.assertEqual(Catalogue(initial + [snap]).at_entry(home)[1], "unknown_boot")

    def test_removal_and_invalid_profile(self):
        data = fixture()
        initial, home = data["catalogue_history"], data["home_sessions"][1]
        remove = dict(initial[0], catalogue_seq="2", change_type="REMOVED", is_launchable="0")
        home["catalogue_seq"] = "2"
        self.assertEqual(len(Catalogue(initial + [remove]).at_entry(home)[0]), 5)
        initial[1]["user_serial"] = None
        self.assertFalse(Catalogue(initial + [remove]).at_entry(home)[0])


class ReplayTests(unittest.TestCase):
    def test_v1_provenance_does_not_mask_actual_gaps(self):
        data = tables()
        home = data["home_sessions"][2]
        self.assertEqual(home["gap_flag"], "unverifiedExclusions")
        visit = run(data).visits[1]
        self.assertTrue(visit.ranks)
        self.assertIsNotNone(visit.previous)
        data["import_log"][0]["gap_notes"] = f"clockJump:backfillMs={S+DAY+1001}>{S+DAY+900}"
        unknown = run(data).visits[1]
        self.assertEqual(unknown.context_status, "coverage")
        self.assertIsNone(unknown.previous)
        self.assertTrue(unknown.ranks)
        home["gap_flag"] += ",openAcrossProcessStart"
        self.assertEqual(run(data).visits[1].reason, "interrupted")
        home.update(gap_flag="unverifiedExclusions,catalogueTimeUncertain", catalogue_seq=None)
        self.assertEqual(run(data).visits[1].reason, "catalogue_gap")

    def test_cut_and_future_invariance(self):
        data = tables()
        baseline = run(data)
        first = baseline.visits[0]
        self.assertEqual(first.context_status, "no_prior")
        self.assertTrue(first.unseen)
        self.assertEqual(first.ranks, dict.fromkeys(LEVEL, 1))
        data["launch_events"][0].update(identity(5))
        data["launch_events"][-1].update(identity(3))
        data["home_sessions"][1].update(prev_app_id="stale", context_status="resolved")
        altered = run(data)
        self.assertEqual(baseline.visits[:-1], altered.visits[:-1])
        self.assertEqual(baseline.visits[-1].predictions, altered.visits[-1].predictions)
        self.assertEqual(set(v.block for v in baseline.visits), set(range(4)))

    def test_multiple_success_unknown_still_trains(self):
        data = tables()
        first = data["launch_events"][1]
        first.update(identity(5))
        for launch in data["launch_events"][2:]:
            launch["selection_seq"] += 1
            launch["selection_id"] = "fixture:" + str(launch["selection_seq"])
        other = dict(first, selection_id="fixture:3", selection_seq=3)
        other.update(identity(3))
        data["launch_events"].insert(0, other)
        observed = run(data)
        self.assertEqual(observed.visits[0].ranks["B0"], 6)
        self.assertEqual(observed.visits[1].predictions["B0"][0][0], "synthetic.app5")
        self.assertEqual(observed.counts[PLAN.days[0]]["extras"], 1)
        first.update(identity(9))
        self.assertEqual(run(data).visits[0].reason, "target_mismatch")

    def test_interruption_and_reentry(self):
        data = tables()
        plan = Plan((PLAN.days[0], PLAN.days[2]), uncertain=frozenset({"fixture:2"}))
        # Remove real context on the first visit after an invalid day.
        data["usage_events"] = data["usage_events"][:4]
        data["import_log"][0].update(raw_count=4, inserted_count=4)
        result = run(data, plan)
        self.assertEqual(result.visits[0].reason, "interrupted")
        self.assertEqual(result.visits[1].previous, None)
        self.assertTrue(result.visits[1].unseen)
        self.assertEqual(result.visits[2].reason, "failed_only")

    def test_confirmation_after_another_entry(self):
        data = tables()
        # Delay confirmation until after the next prediction.
        first = data["launch_events"][1]
        first.update(identity(5))
        first["result_elapsed_realtime_ms"] += DAY
        first["result_wall_ms"] += DAY
        for field in ("exit_wall_ms", "exit_elapsed_realtime_ms"):
            data["home_sessions"][1][field] += DAY
        r = run(data)
        self.assertEqual(r.visits[1].predictions["B1"][0][0], "synthetic.app0")

    def test_orphan_and_end(self):
        data = tables()
        data["launch_events"][1]["session_id"] = None
        data["launch_events"][-1]["result_wall_ms"] = S + 14*DAY
        r = run(data)
        self.assertEqual(r.counts[PLAN.days[0]]["orphans"], 1)
        self.assertEqual(r.visits[-1].reason, "clock_or_boundary")


class Adversarial(unittest.TestCase):
    def test_nonadjacent_inversions_quarantine_every_participant(self):
        data = tables()
        for index, seq in enumerate((4, 2, 3), 1):
            sid = f"fixture:{seq}"
            data["home_sessions"][index].update(session_id=sid, session_seq=seq)
            data["launch_events"][index].update(session_id=sid, selection_id=sid, selection_seq=seq)
        visits = run(data).visits
        self.assertTrue(all(v.reason == "entry_order" and not v.ranks for v in visits[:3]))
        self.assertEqual(visits[3].predictions["B1"][0][0], "synthetic.app0")

    def test_contradictory_elapsed_and_sequence(self):
        data = tables()
        for table, fields in (("home_sessions", ("entry", "exit")), ("launch_events", ("tap", "result"))):
            a, b = data[table][1:3]
            for name in fields:
                key = name + "_elapsed_realtime_ms"
                a[key], b[key] = b[key], a[key]
        visits = run(data).visits
        self.assertTrue(all(v.reason == "entry_order" for v in visits[:2]))
        self.assertTrue(all(not v.ranks for v in visits[:2]))
        self.assertEqual(visits[2].predictions["B1"][0][0], "synthetic.app0")

    def test_cross_run_confirmation_tie(self):
        data = tables()
        h, other = data["home_sessions"][1:3]
        q = data["launch_events"][1]
        h.update(process_run_id="other", session_id="other:2")
        q.update(process_run_id="other", session_id="other:2", selection_id="other:2")
        for suffix in ("_wall_ms", "_elapsed_realtime_ms"):
            h["exit" + suffix] = q["result" + suffix] = other["entry" + suffix]
        self.assertTrue(all(v.reason == "entry_order" for v in run(data).visits[:2]))

    def test_omitted_replacement_then_earlier_delta(self):
        data = tables()
        rows = data["catalogue_history"]
        rows.append(dict(rows[0], history_id=7, catalogue_seq=2, change_type="SNAPSHOT",
                         effective_wall_ms=S+2000, effective_elapsed_realtime_ms=12000,
                         gap_note="completeSnapshot:1"))
        rows.append(dict(rows[0], history_id=8, catalogue_seq=3, change_type="UPDATED",
                         effective_wall_ms=S+500, effective_elapsed_realtime_ms=10500))
        data["home_sessions"][1]["catalogue_seq"] = 3
        observed = run(data)
        self.assertEqual(observed.visits[0].reason, "catalogue_gap")
        self.assertEqual(observed.counts[PLAN.days[0]]["omitted_future_batches"], 1)

    def test_invalid_evidence_is_rejected(self):
        for key, index, field, value in [
            ("home_sessions", 1, "entry_instance_id", None),
            ("launch_events", 1, "failure_category", "accessDenied"),
            ("import_log", 0, "status", "permissionDenied"),
        ]:
            with self.subTest(field=field), self.assertRaises(ValueError):
                data = tables()
                data[key][index][field] = value
                run(data)
        data = tables()
        a, b = data["usage_events"][2:5:2]
        a["dedup_key"] += "999999"
        with self.assertRaises(ValueError):
            run(data)
        a["dedup_key"] = a["dedup_key"][:-6]
        a["original_order_index"], b["original_order_index"] = b["original_order_index"], a["original_order_index"]
        with self.assertRaises(ValueError):
            run(data)
