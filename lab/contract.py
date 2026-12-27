"""Pinned Build 004 CSV contract. Accept five in-memory byte streams only."""

import csv
import io
import re
from bisect import bisect_right
from collections import Counter, defaultdict
from pathlib import Path
from hashlib import sha256

ROOT = Path(__file__).resolve().parents[1]
POLICY = ROOT / "app/src/test/resources/experiment001-exclusions-v2.txt"
DIGEST = "df7b00c6850cdddb22fc54c0c1f9936ec3aa2b6b75349b1df6fa142684575ea5"

COLUMNS = {
    "usage_events.csv": (
        "local_event_id import_batch_id original_order_index event_wall_ms "
        "event_elapsed_realtime_ms event_type package_name class_name timezone_id utc_offset_ms "
        "dedup_key "
    ).split(),
    "home_sessions.csv": (
        "session_id process_run_id session_seq entry_wall_ms entry_elapsed_realtime_ms "
        "exit_wall_ms exit_elapsed_realtime_ms termination_reason gap_flag timezone_id "
        "utc_offset_ms boot_count prev_app_id prev_app_package prev_app_class "
        "prev_app_event_wall_ms prev_app_age_ms context_status exclusion_policy_version "
        "catalogue_seq entry_instance_id exit_instance_id "
    ).split(),
    "launch_events.csv": (
        "selection_id process_run_id selection_seq session_id tap_wall_ms "
        "tap_elapsed_realtime_ms result_wall_ms result_elapsed_realtime_ms app_id package_name "
        "class_name user_serial launch_result failure_category timezone_id utc_offset_ms "
        "boot_count "
    ).split(),
    "catalogue_history.csv": (
        "history_id catalogue_seq effective_wall_ms effective_elapsed_realtime_ms change_type "
        "app_id package_name class_name user_serial historical_label is_launchable timezone_id "
        "utc_offset_ms boot_count gap_note "
    ).split(),
    "import_log.csv": (
        "import_batch_id query_start_wall_ms query_end_wall_ms attempt_wall_ms "
        "attempt_elapsed_realtime_ms timezone_id utc_offset_ms boot_count status "
        "failure_category raw_count inserted_count deduplicated_count gap_notes "
    ).split(),
}


NULLABLE = {
    "usage_events": {"class_name", "event_elapsed_realtime_ms"},
    "home_sessions": set(("exit_wall_ms exit_elapsed_realtime_ms termination_reason gap_flag boot_count "
                          "prev_app_id prev_app_package prev_app_class prev_app_event_wall_ms prev_app_age_ms "
                          "context_status catalogue_seq exit_instance_id").split()),
    "launch_events": {"session_id", "class_name", "user_serial", "failure_category", "boot_count"},
    "catalogue_history": {"user_serial", "is_launchable", "boot_count", "gap_note"},
    "import_log": {"boot_count", "failure_category", "gap_notes"},
}


def verify_snapshot(streams: dict[str, bytes], expected: dict[str, str]):
    """Compare all five byte streams with a separately supplied manifest."""
    if expected.keys() != COLUMNS.keys() or streams.keys() != COLUMNS.keys():
        raise ValueError("incomplete snapshot or manifest")
    if any(sha256(streams[name]).hexdigest() != expected[name] for name in COLUMNS):
        raise ValueError("snapshot digest mismatch")


def read_streams(streams: dict[str, bytes]):
    if streams.keys() != COLUMNS.keys():
        raise ValueError("expected the five v1 exports")
    result = {}
    for name, header in COLUMNS.items():
        text = streams[name].decode("utf-8")
        if not text.endswith("\r\n") or re.search(r'(?<!\r)\n|\r(?!\n)', re.sub(r'"(?:[^"]|"")*"', '', text)):
            raise ValueError("invalid CSV record terminator")
        # QUOTE_NOTNULL distinguishes an unquoted null from a quoted empty field.
        reader = csv.reader(io.StringIO(text, newline=""), strict=True, quoting=csv.QUOTE_NOTNULL)
        if next(reader, None) != header:
            raise ValueError("unexpected v1 header")
        table = name.removesuffix(".csv")
        rows = []
        seen = set()
        for fields in reader:
            if len(fields) != len(header) or not fields[0] or fields[0] in seen:
                raise ValueError("bad width, missing or duplicate primary key")
            seen.add(fields[0])
            row = dict(zip(header, fields))
            if any(row[k] is None for k in row.keys() - NULLABLE[table]):
                raise ValueError("null in required column")
            rows.append(row)
        result[table] = rows
    failures = {"targetNotFound", "accessDenied", "invalidTarget", "serviceUnavailable", "requestFailed"}
    for r in result["launch_events"]:
        if not ((r["launch_result"] == "requested" and r["failure_category"] is None) or
                (r["launch_result"] == "failed" and r["failure_category"] in failures)):
            raise ValueError("inconsistent launch result")
    if any(h["exclusion_policy_version"] != "1" for h in result["home_sessions"]):
        raise ValueError("unexpected source policy")
    for table, stem in (("home_sessions", "session"), ("launch_events", "selection")):
        for row in result[table]:
            seq, run = int(row[stem + "_seq"]), row["process_run_id"]
            if not run or seq < 1 or row[stem + "_id"] != f"{run}:{seq}":
                raise ValueError("inconsistent durable identity")
    return result


def exclusions():
    raw = POLICY.read_bytes()
    if sha256(raw).hexdigest() != DIGEST:
        raise ValueError("unreviewed exclusion policy")
    return frozenset(raw.decode().splitlines())


def component(row):
    package, activity = row["package_name"], row["class_name"] or ""
    if not package or not package.strip():
        raise ValueError("missing package")
    return package, package + activity if activity.startswith(".") else activity


def app(row):
    serial = row["user_serial"]
    if not serial or int(serial) < 0 or not (row["class_name"] or "").strip():
        return None
    if row["app_id"] != f"{row['package_name']}/{row['class_name']}@u{int(serial)}":
        return None
    return (*component(row), int(serial))


def coverage(logs):
    good, holes = [], []
    for row in logs:
        lo, hi = int(row["query_start_wall_ms"]), int(row["query_end_wall_ms"])
        if hi < lo:
            holes.append((hi, lo))
        elif row["status"] == "success" and hi > lo >= 0:
            good.append((lo, hi))
        for note in (row["gap_notes"] or "").split(";"):
            if note.strip().startswith(("clockJump:backwardMs", "clockJump:backfillMs")):
                pair = re.fullmatch(r"clockJump:(?:backward|backfill)Ms=(\d+)>(\d+)", note.strip())
                if not pair or int(pair[1]) <= int(pair[2]):
                    raise ValueError("malformed clock gap")
                holes.append((int(pair[2]), int(pair[1])))
    merged = []
    for lo, hi in sorted(good):
        if merged and merged[-1][1] >= lo:
            lo, end = merged.pop()
            hi = max(end, hi)
        merged.append((lo, hi))
    for low, high in holes:
        merged = [(a, b) for lo, hi in merged
                  for a, b in ((lo, min(hi, low)), (max(lo, high), hi)) if a < b]
    return merged


class Usage:
    """Index only eligible resumes, keeping per-stream ordering for ties."""

    def __init__(self, events, logs):
        rules = exclusions()
        self.ranges = coverage(logs)
        batches = {r["import_batch_id"]: r for r in logs}
        counts = Counter()
        keys, positions = set(), set()
        ordered, ordinals = defaultdict(list), defaultdict(set)
        self.resumes = {}
        for r in events:
            batch, index = r["import_batch_id"], int(r["original_order_index"])
            at, kind = int(r["event_wall_ms"]), int(r["event_type"])
            pkg, cls = component(r)
            key = r["dedup_key"] or ""
            prefix, _, ordinal = key.rpartition("|")
            if (prefix != f"{at}|{kind}|{pkg}|{r['class_name'] or ''}" or not ordinal.isdecimal()
                    or int(ordinal) > index or key in keys or (batch, index) in positions or batch not in batches
                    or not 0 <= index < int(batches[batch]["raw_count"])
                    or r["event_elapsed_realtime_ms"] is not None):
                raise ValueError("invalid usage evidence")
            positions.add((batch, index))
            keys.add(key)
            counts[batch] += 1
            ordered[batch].append((index, at))
            ordinals[prefix].add(int(ordinal))
            if kind == 1 and pkg not in rules and f"{pkg}/{cls}" not in rules:
                winners = self.resumes.setdefault(at, {})
                if batch not in winners or index > winners[batch][0]:
                    winners[batch] = (index, (pkg, cls))
        if any(max(group) + 1 != len(group) for group in ordinals.values()):
            raise ValueError("missing usage multiplicity")
        for batch, row in batches.items():
            raw, inserted, duplicates = (int(row[k + "_count"]) for k in ("raw", "inserted", "deduplicated"))
            if (raw != inserted + duplicates or duplicates < 0 or counts[batch] != inserted
                    or row["status"] not in {"success", "partial", "failed", "permissionDenied"}
                    or (row["status"] in {"failed", "permissionDenied"} and raw)):
                raise ValueError("invalid import accounting")
            times = [t for _, t in sorted(ordered[batch])]
            for high, low in zip(times, times[1:]):
                if low < high and any(a < high and b > low for a, b in self.ranges):
                    raise ValueError("unaccounted usage clock reversal")
        self.times = sorted(self.resumes)

    def previous(self, entry, start):
        i = bisect_right(self.times, entry) - 1
        if i < 0 or self.times[i] < start:
            return None, None, "no_prior"
        at = self.times[i]
        if not any(a <= at <= entry < b for a, b in self.ranges):
            return None, None, "coverage"
        winners = {identity for _, identity in self.resumes[at].values()}
        if len(winners) != 1:
            return None, None, "ambiguous_order"
        identity = winners.pop()
        if not identity[1].strip():
            return None, None, "missing_activity"
        return identity, entry - at, "resolved"


class Catalogue:
    def __init__(self, rows):
        groups = {}
        for row in rows:
            groups.setdefault(int(row["catalogue_seq"]), []).append(row)
        self.batches = sorted(groups.items())

    @staticmethod
    def apply(labels, batch):
        kinds = {r["change_type"] for r in batch}
        if kinds in ({"INITIAL"}, {"SNAPSHOT"}):
            labels = {}
        elif labels is None or not kinds <= {"ADDED", "UPDATED", "REMOVED"}:
            return None
        keys = set()
        for r in batch:
            key = app(r)
            kind = r["change_type"]
            marker = f"completeSnapshot:{len(batch)}" if kind == "SNAPSHOT" else ""
            if (key is None or key in keys or not (r["historical_label"] or "").strip()
                    or (r["gap_note"] or "") not in {marker, ("missingLabel," + marker).rstrip(",")}
                    or r["is_launchable"] != ("0" if kind == "REMOVED" else "1")
                    or (key in labels) != (kind in {"UPDATED", "REMOVED"})):
                return None
            keys.add(key)
            if kind == "REMOVED":
                del labels[key]
            else:
                labels[key] = r["historical_label"]
        return labels

    def at_entry(self, home, diagnostics=None):
        # Separate entry evidence from retrospective quality flags. Never use
        # the later scan to replace the candidates for an earlier entry.
        if not home["boot_count"] or int(home["boot_count"]) < 0:
            return {}, "unknown_boot"
        boot = int(home["boot_count"])
        wall = int(home["entry_wall_ms"])
        elapsed = int(home["entry_elapsed_realtime_ms"])
        end = int(home["exit_elapsed_realtime_ms"] or elapsed)
        labels, link = None, None
        spans_change = False
        omitted_baseline = False
        for seq, batch in self.batches:
            stamps = {(int(r["boot_count"] or -1), int(r["effective_wall_ms"]),
                       int(r["effective_elapsed_realtime_ms"])) for r in batch}
            if all(b > boot for b, _, _ in stamps):
                continue
            if any(b == boot and elapsed <= t <= end for b, _, t in stamps):
                spans_change = True
            if (any(w > wall for _, w, _ in stamps) or
                    (all(b == boot for b, _, _ in stamps) and any(t >= elapsed for _, _, t in stamps))):
                if diagnostics is not None:
                    diagnostics["omitted_future_batches"] += 1
                    diagnostics["elapsed_ties"] += int(any(b == boot and t == elapsed for b, _, t in stamps))
                if self.apply(None, batch):
                    omitted_baseline = True
                if any(b == boot and t < elapsed and w > wall for b, w, t in stamps):
                    labels = None
                continue
            if (len(stamps) != 1 or seq <= 0 or
                    any(b != boot or t < 0 or w < 0 for b, w, t in stamps)):
                labels = None
                continue
            # A delta following a skipped replacement is relative to the
            # replacement. It cannot safely extend the older visible baseline.
            labels = self.apply(None if omitted_baseline else labels, batch)
            if labels is not None:
                omitted_baseline = False
            link = str(seq)
        if not labels or link != home["catalogue_seq"]:
            return {}, "catalogue_gap"
        return labels, "inventory_change" if spans_change else None
