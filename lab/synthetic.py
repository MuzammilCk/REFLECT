"""Generated v1 fixture only. No launcher, Android storage or dataset paths."""

from datetime import date, timedelta

from .contract import COLUMNS
from .replay import DAY, OFFSET, Plan, midnight

START = date(2032, 1, 1)
S = midnight(START)
PLAN = Plan(tuple(START + timedelta(days=i) for i in range(14)))

# Regression manifest only. These fingerprints identify the generated inputs.
FIXTURE_DIGESTS = {
    "usage_events.csv": "25dd04a324388eed10f1aaf39b1bd5a15b63e6b61825c178dcff34229bbf9f99",
    "home_sessions.csv": "805e8748c927c39e18c78c26d43cdfeff5a77475e3c6680bac53e23430874343",
    "launch_events.csv": "04b2b901e8896934b8738eaa2ca92c23e11e7d7e69772e1a83ed292f6f0940d1",
    "catalogue_history.csv": "d476723cbd4332848f1ca24d6c3287f4e1d46e4d52b16917c8396192a1afb779",
    "import_log.csv": "ceadea7ebbbe56a9bb7a8f05d3d0a6a8fb1b4e3f8211e9750459acd22a25fc92",
}


def _field(value):
    """Mirror the collector's CsvExporter.formatField, including null vs empty."""
    if value is None:
        return ""
    text = str(value)
    # Python also counts NEXT LINE (U+0085) as whitespace. Kotlin/JVM does not.
    if (not text or any(ch.isspace() and ch != "\u0085" for ch in (text[0], text[-1]))
            or any(ch in text for ch in ',"\r\n')):
        return '"' + text.replace('"', '""') + '"'
    return text


def streams(tables):
    files = {}
    for name, cols in COLUMNS.items():
        lines = [",".join(cols)]
        for row in tables[name.removesuffix(".csv")]:
            if row.keys() - set(cols):
                raise ValueError("unknown fixture field")
            lines.append(",".join(_field(row.get(c)) for c in cols))
        files[name] = ("\r\n".join(lines) + "\r\n").encode("utf-8")
    return files


def identity(index):
    pkg = f"synthetic.app{index}"
    return dict(app_id=f"{pkg}/{pkg}.Main@u0", package_name=pkg, class_name=pkg + ".Main", user_serial=0)


def tables():
    data = {name.removesuffix(".csv"): [] for name in COLUMNS}
    local = dict(timezone_id="Asia/Kolkata", utc_offset_ms=OFFSET)
    common = dict(local, boot_count=1)
    labels = ['A, "雪"\r\n🌙', "Beta", "beta", "Delta", "Echo", "Foxtrot"]
    for i, label in enumerate(labels):
        data["catalogue_history"].append(dict(
            common, **identity(i), historical_label=label, history_id=i+1, catalogue_seq=1,
            effective_wall_ms=S-5000, effective_elapsed_realtime_ms=5000,
            change_type="INITIAL", is_launchable=1))

    def visit(at, target, failed=False):
        seq = len(data["home_sessions"]) + 1
        sid = f"fixture:{seq}"
        when = S + at
        elapsed = 10000 + at
        data["home_sessions"].append(dict(
            common, session_id=sid, process_run_id="fixture", session_seq=seq, entry_wall_ms=when,
            entry_elapsed_realtime_ms=elapsed, exit_wall_ms=when+400, exit_elapsed_realtime_ms=elapsed+400,
            termination_reason="stopped", gap_flag="unverifiedExclusions", context_status="pendingImport",
            exclusion_policy_version=1, catalogue_seq=1, entry_instance_id=1, exit_instance_id=1))
        if target is not None:
            selection = len(data["launch_events"]) + 1
            data["launch_events"].append(dict(
                common, **identity(target), selection_id=f"fixture:{selection}", process_run_id="fixture",
                selection_seq=selection, session_id=sid, tap_wall_ms=when+100, result_wall_ms=when+140,
                tap_elapsed_realtime_ms=elapsed+100, result_elapsed_realtime_ms=elapsed+140,
                launch_result="failed" if failed else "requested", failure_category="accessDenied" if failed else None))

    def resume(at, pkg, cls):
        events = data["usage_events"]
        events.append(dict(local, local_event_id=len(events)+1, import_batch_id="imp:fixture:1",
                           original_order_index=len(events), event_wall_ms=S+at, event_type=1,
                           package_name=pkg, class_name=cls, dedup_key=f"{S+at}|1|{pkg}|{cls}|0"))

    visit(-2000, 4)  # Development target must never become a training example.
    resume(-1000, "synthetic.before", ".Before")
    for day in range(14):
        for j in range(1 + day % 4):
            at = day * DAY + j * (DAY // 4) + 1000
            if day or j:
                resume(at-300, f"synthetic.previous{day % 3}", ".Main")
            resume(at-100, "com.oppo.launcher", "com.android.quickstep.RecentsActivity")
            visit(at, None if day == 6 else (day + j) % len(labels), failed=day == 2 and j == 1)
    n = len(data["usage_events"])
    data["import_log"].append(dict(
        common, import_batch_id="imp:fixture:1", query_start_wall_ms=S-3000, query_end_wall_ms=S+14*DAY,
        attempt_wall_ms=S+14*DAY, attempt_elapsed_realtime_ms=10000+14*DAY, status="success",
        raw_count=n, inserted_count=n, deduplicated_count=0))
    return data
