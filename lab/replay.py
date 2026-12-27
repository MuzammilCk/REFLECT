"""Chronological predictions at entry and updates only after request confirmation."""

from collections import Counter, defaultdict
from dataclasses import dataclass, field
from datetime import date
from heapq import heappop, heappush

from .contract import Catalogue, Usage, app, read_streams
from .models import App, History, Previous

DAY = 86_400_000
OFFSET = 19_800_000


def midnight(day: date):
    return (day - date(1970, 1, 1)).days * DAY - OFFSET


@dataclass(frozen=True)
class Plan:
    # Explicit accepted days; never infer or replace days from observed launches.
    days: tuple[date, ...]
    uncertain: frozenset[str] = frozenset()
    maintenance: frozenset[str] = frozenset()

    def __post_init__(self):
        if not self.days or len(self.days) > 14 or self.days != tuple(sorted(set(self.days))):
            raise ValueError("expected 1–14 ordered distinct local days")

    def segments(self):
        by_day = {}
        starts = [midnight(d) for d in self.days]
        for t in starts:
            lo = hi = t
            while lo - DAY in starts:
                lo -= DAY
            while hi + DAY in starts:
                hi += DAY
            by_day[t] = (lo, hi + DAY)
        return by_day


@dataclass
class Visit:
    sid: str
    day: date
    block: int
    previous: Previous
    age: int | None
    context_status: str
    predictions: dict[str, tuple[App, ...]]
    reason: str | None
    target: App | None = None
    unseen: bool = False
    ranks: dict[str, int] = field(default_factory=dict)


@dataclass
class Replay:
    visits: list[Visit]
    counts: dict[date, Counter]
    imports: Counter
    quality: Counter


def number(row, prefix):
    return int(row[prefix + "_elapsed_realtime_ms"])


def trusted_time(row):
    return row["timezone_id"] == "Asia/Kolkata" and int(row["utc_offset_ms"]) == OFFSET


def entry_key(h):
    return int(h["boot_count"] or -1), number(h, "entry")


def ambiguous_visits(selected, taps):
    """Quarantine competing observations before either can teach a model."""
    bad = set()

    def mark_inversions(ordered):
        # A row can contradict a non-neighbour. Check every preceding maximum
        # and following minimum without comparing every pair of rows.
        latest = None
        for value, sid in ordered:
            if latest is not None and value < latest:
                bad.add(sid)
            else:
                latest = value
        earliest = None
        for value, sid in reversed(ordered):
            if earliest is not None and value > earliest:
                bad.add(sid)
            else:
                earliest = value

    timeline = defaultdict(list)
    sequences = defaultdict(list)
    for h in selected:
        boot, elapsed = entry_key(h)
        if boot < 0:
            continue
        sid, run = h["session_id"], h["process_run_id"]
        timeline[boot, elapsed].append((int(h["entry_wall_ms"]), sid))
        sequences[run, "entry"].append((int(h["session_seq"]), elapsed, sid))
        for q in taps[sid]:
            if q["process_run_id"] != run or q["boot_count"] != h["boot_count"]:
                bad.add(sid)
                continue
            sequences[run, "tap"].append((int(q["selection_seq"]), number(q, "tap"), sid))
            if q["launch_result"] == "requested":
                timeline[boot, number(q, "result")].append((int(q["result_wall_ms"]), sid))

    for group in sequences.values():
        mark_inversions([(time, sid) for _, time, sid in sorted(group)])
    walls = []
    for key in sorted(timeline):
        events = timeline[key]
        if len({sid for _, sid in events}) > 1:
            bad.update(sid for _, sid in events)
        walls.extend(sorted(events))
    mark_inversions(walls)
    return bad


def replay(streams, plan: Plan):
    tables = read_streams(streams)
    usage = Usage(tables["usage_events"], tables["import_log"])
    catalogue = Catalogue(tables["catalogue_history"])
    days = {midnight(d): d for d in plan.days}
    segments = plan.segments()
    result = Replay([], {d: Counter() for d in plan.days}, Counter(
        row["status"] for row in tables["import_log"]), Counter(
            catalogue_gaps=sum(r["change_type"] == "GAP" for r in tables["catalogue_history"]),
            missing_label_rows=sum("missingLabel" in (r["gap_note"] or "")
                                   for r in tables["catalogue_history"])))
    for day, label in days.items():
        covered = sum(max(0, min(day + DAY, hi) - max(day, lo)) for lo, hi in usage.ranges)
        result.counts[label]["uncovered_ms"] = DAY - covered
    homes = {r["session_id"]: r for r in tables["home_sessions"]}
    taps = defaultdict(list)
    for tap in tables["launch_events"]:
        sid = tap["session_id"]
        if sid in homes:
            taps[sid].append(tap)
        else:
            day = days.get((int(tap["tap_wall_ms"]) + OFFSET) // DAY * DAY - OFFSET)
            if day:
                result.counts[day]["orphans"] += 1
                result.counts[day]["attempts"] += 1
                result.counts[day]["failures"] += int(tap["launch_result"] == "failed")

    def day_start(h):
        return (int(h["entry_wall_ms"]) + OFFSET) // DAY * DAY - OFFSET

    selected = [h for h in homes.values() if day_start(h) in days]
    ambiguous = ambiguous_visits(selected, taps)
    history = History()
    pending = []

    def confirm():
        _, _, visit, target = heappop(pending)
        visit.ranks = {m: ranking.index(target) + 1 for m, ranking in visit.predictions.items()}
        visit.target = target
        history.learn(target, visit.block, visit.previous)
        result.counts[visit.day]["scored"] += 1
        result.counts[visit.day]["unseen"] += int(visit.unseen)
        result.counts[visit.day]["unknown_scored"] += int(visit.previous is None)
        result.counts[visit.day]["maintenance_scored"] += int(visit.sid in plan.maintenance)

    for h in sorted(selected, key=entry_key):
        key = entry_key(h)
        while pending and pending[0][0] < key:
            confirm()
        sid = h["session_id"]
        t = int(h["entry_wall_ms"])
        start = day_start(h)
        lo, hi = segments[start]
        day = days[start]
        daily = result.counts[day]
        block = (t - start) // (DAY // 4)
        prior, age, status = usage.previous(t, lo)
        labels, problem = catalogue.at_entry(h, daily)
        predictions = history.predict(labels, block, prior) if labels else {}
        visit = Visit(sid, day, block, prior, age, status, predictions, problem)
        result.visits.append(visit)
        daily["entries"] += 1
        daily["context_" + status] += 1
        daily["maintenance_entries"] += int(sid in plan.maintenance)
        daily["attempts"] += len(taps[sid])
        daily["failures"] += sum(q["launch_result"] == "failed" for q in taps[sid])
        daily["zero_selection"] += int(not taps[sid])
        successes = sorted((q for q in taps[sid] if q["launch_result"] == "requested"),
                           key=lambda q: (number(q, "tap"), int(q["selection_seq"])))
        daily["successful_visits"] += int(bool(successes))
        daily["extras"] += max(0, len(successes) - 1)

        if (sid in plan.uncertain or not h["exit_elapsed_realtime_ms"] or not h["exit_wall_ms"]
                or h["termination_reason"] not in {"lock", "stopped", "destroyedWithoutStop"}
                or "openAcrossProcessStart" in (h["gap_flag"] or "")):
            problem = "interrupted"
        elif (sid in ambiguous or not trusted_time(h) or key[1] < 0
              or int(h["exit_wall_ms"]) < t or number(h, "exit") < key[1]):
            problem = "entry_order"
        elif not successes:
            problem = problem or ("failed_only" if taps[sid] else "no_selection")
        else:
            q = successes[0]
            target = app(q)
            tap, confirmed = number(q, "tap"), number(q, "result")
            tw, rw = int(q["tap_wall_ms"]), int(q["result_wall_ms"])
            if not trusted_time(q) or not (t <= tw <= rw < hi and rw <= int(h["exit_wall_ms"]) and
                    key[1] <= tap <= confirmed <= number(h, "exit")):
                problem = "clock_or_boundary"
            elif not problem and target not in labels:
                problem = "target_mismatch"
            if not problem:
                visit.unseen = target not in history.recency
                heappush(pending, ((key[0], confirmed), int(q["selection_seq"]), visit, target))
        visit.reason = problem
        if problem:
            daily["excluded_" + problem] += 1
    while pending:
        confirm()
    return result
