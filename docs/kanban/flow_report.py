"""Flow figures for the improvement meetings (LIB-17).

Reads the two raw exports kept in this folder and prints:
  1. the weekly table of flow-metrics.md,
  2. before/after figures for the process improvements in process-improvements.md.

Usage:
  python3 docs/kanban/flow_report.py <jira-status-history.csv> <pull-requests.csv> [end]

<end> is the time the Jira export was taken (ISO 8601, e.g. 2026-12-11T02:55+03:00); the last week and
the "after" periods stop there. Without it the latest status change in the export is used.

Definitions (as in flow-metrics.md): weeks start on Tuesday 00:00 Istanbul time (week 1 = 2026-11-24);
throughput counts items that entered Done in the week; cycle time runs from the first In Progress to the
last Done; time in Review runs from the first Review to the last Done; percentiles interpolate between
the two nearest values (Python statistics.quantiles, method "inclusive"), which reproduces the weeks 1-3
figures already in flow-metrics.md. Epics are left out.
"""
import csv
import re
import statistics
import sys
from datetime import datetime, timedelta, timezone

IST = timezone(timedelta(hours=3))
WEEK1 = datetime(2026, 11, 24, tzinfo=IST)
# When each change took effect: the merge of the pull request that recorded it, and the start of
# improvement meeting 1 (docs/retrospectives/2026-12-10-improvement-meeting-1.md: "around 15:00").
PI1 = datetime(2026, 12, 2, 18, 41, 34, tzinfo=timezone.utc)  # PR #5 (LIB-12): In Progress WIP limit 3 -> 4
PI2 = datetime(2026, 12, 3, 19, 10, 59, tzinfo=timezone.utc)  # PR #12 (LIB-13): Review WIP limit 2 -> 4
MEETING1 = datetime(2026, 12, 10, 15, 0, tzinfo=IST)


def parse(ts):
    ts = ts.replace("Z", "+00:00")
    ts = re.sub(r"([+-]\d\d)(\d\d)$", r"\1:\2", ts)
    return datetime.fromisoformat(ts)


def pct(values, p):
    if not values:
        return None
    if len(values) == 1:
        return values[0]
    secs = [v.total_seconds() for v in values]
    return timedelta(seconds=statistics.quantiles(secs, n=100, method="inclusive")[round(p * 100) - 1])


def hours(d):
    return "-" if d is None else f"{d.total_seconds() / 3600:.1f} h"


def load_jira(path):
    items = {}
    for r in csv.DictReader(open(path, encoding="utf-8")):
        if r["type"] == "Epic":
            continue
        it = items.setdefault(r["key"], {"assignee": r["assignee"] or "-", "events": []})
        if r["changed_at"]:
            it["events"].append((parse(r["changed_at"]), r["from_status"], r["to_status"]))
    for it in items.values():
        it["events"].sort(key=lambda e: e[0])
        ev = it["events"]
        it["start"] = next((t for t, _, s in ev if s == "In Progress"), None)
        it["review"] = next((t for t, _, s in ev if s == "Review"), None)
        it["done"] = next((t for t, _, s in reversed(ev) if s == "Done"), None)
    return items


def load_prs(path):
    prs = []
    for r in csv.DictReader(open(path, encoding="utf-8")):
        key = re.search(r"LIB-(\d+)", r["title"])
        prs.append({
            "pr": int(r["pr"]), "key": f"LIB-{key.group(1)}" if key else None,
            "created": parse(r["created_at"]),
            "first_commit": parse(r["first_commit_authored_at"]) if r["first_commit_authored_at"] else None,
            "first_review": parse(r["first_review_at"]) if r["first_review_at"] else None,
        })
    return prs


def timeline(items):
    ev = []
    for key, it in items.items():
        for t, _, s in it["events"]:
            ev.append((t, key, s))
    ev.sort(key=lambda e: (e[0], e[1]))
    return ev


def column_counts(items, start, end, column, assignee=None):
    """Highest number of items in a column between start and end (optionally for one assignee)."""
    state, best = {}, 0
    for t, key, s in timeline(items):
        if t >= end:
            break
        state[key] = s
        if t >= start:
            n = sum(1 for k, v in state.items()
                    if v == column and (assignee is None or items[k]["assignee"] == assignee))
            best = max(best, n)
    if best == 0:  # count what was already there at the start of the period
        best = sum(1 for k, v in state.items()
                   if v == column and (assignee is None or items[k]["assignee"] == assignee))
    return best


def time_at_or_above(items, column, limit, start, end):
    state, total, last = {}, timedelta(), None
    for t, key, s in timeline(items) + [(end, None, None)]:
        if last is not None and sum(1 for v in state.values() if v == column) >= limit:
            lo, hi = max(last, start), min(t, end)
            if hi > lo:
                total += hi - lo
        if key is None:
            break
        state[key] = s
        last = t
    return total


def weekly(items, end):
    print("Week | Throughput | Cycle median | Cycle 85th | Max WIP In Progress | Max WIP Review | Oldest open (age)")
    w = 0
    while WEEK1 + timedelta(weeks=w) < end:
        ws, we = WEEK1 + timedelta(weeks=w), min(WEEK1 + timedelta(weeks=w + 1), end)
        done = [it for it in items.values() if it["done"] and ws <= it["done"] < we]
        cycles = [it["done"] - it["start"] for it in done if it["start"]]
        state = {}
        for t, key, s in timeline(items):
            if t >= we:
                break
            state[key] = s
        open_items = [(we - items[k]["start"], k) for k, s in state.items()
                      if s in ("In Progress", "Review") and items[k]["start"]]
        oldest = max(open_items) if open_items else None
        print(f"{w + 1} | {len(done)} | {hours(statistics.median(cycles)) if cycles else '-'} | "
              f"{hours(pct(cycles, 0.85))} | {column_counts(items, ws, we, 'In Progress')} | "
              f"{column_counts(items, ws, we, 'Review')} | "
              f"{f'{oldest[1]}, {oldest[0].total_seconds() / 86400:.1f} d' if oldest else '-'}")
        w += 1


def summary(label, sel):
    cycles = [it["done"] - it["start"] for it in sel if it["start"] and it["done"]]
    review = [it["done"] - it["review"] for it in sel if it["review"] and it["done"]]
    under = sum(1 for c in cycles if c < timedelta(hours=1))
    print(f"  {label}: {len(cycles)} items; cycle time median {hours(statistics.median(cycles)) if cycles else '-'}, "
          f"85th {hours(pct(cycles, 0.85))}; time in Review median "
          f"{hours(statistics.median(review)) if review else '-'}, 85th {hours(pct(review, 0.85))}; "
          f"done in under 1 h: {under} of {len(cycles)}")


def improvements(items, prs, end):
    finished = [it for it in items.values() if it["start"] and it["done"]]
    members = sorted({it["assignee"] for it in items.values()} - {"-"})

    print("\nPI-1 (In Progress WIP limit 3 -> 4, PR #5 merged 2026-12-02 21:41)")
    summary("started before", [it for it in finished if it["start"] < PI1])
    summary("started on or after", [it for it in finished if it["start"] >= PI1])
    for label, a, b in (("before", WEEK1, PI1), ("after", PI1, end)):
        per = {m: column_counts(items, a, b, "In Progress", m) for m in members}
        print(f"  most In Progress items per member, {label}: {per}")

    print("\nPI-2 (Review WIP limit 2 -> 4, PR #12 merged 2026-12-03 22:10)")
    summary("entered Review before", [it for it in finished if it["review"] and it["review"] < PI2])
    summary("entered Review on or after", [it for it in finished if it["review"] and it["review"] >= PI2])
    print(f"  Review at 2 or more items, 2026-12-01 to the change: "
          f"{hours(time_at_or_above(items, 'Review', 2, datetime(2026, 12, 1, tzinfo=IST), PI2))}")
    print(f"  Review at 4 or more items, the change to the end of the data: "
          f"{hours(time_at_or_above(items, 'Review', 4, PI2, end))}")

    print("\nImprovement meeting 1 decisions (2026-12-10, around 15:00)")
    print("  a) cards moved when the work starts")
    summary("started before the meeting", [it for it in finished if it["start"] < MEETING1])
    summary("started after the meeting", [it for it in finished if it["start"] >= MEETING1])
    for label, after in (("before", False), ("after", True)):
        late = total = 0
        for key, it in items.items():
            commits = [p["first_commit"] for p in prs if p["key"] == key and p["first_commit"]]
            if not it["start"] or not commits or (it["start"] >= MEETING1) != after:
                continue
            total += 1
            late += it["start"] > min(commits)
        print(f"  card moved to In Progress after the first commit of its PR, {label}: {late} of {total}")
    print("  b) first review within 24 hours")
    for label, after in (("opened before", False), ("opened after", True)):
        waits = [p["first_review"] - p["created"] for p in prs
                 if p["first_review"] and (p["created"] >= MEETING1) == after]
        if waits:
            print(f"  PRs {label} the meeting: {len(waits)}; to first review median {hours(statistics.median(waits))}, "
                  f"85th {hours(pct(waits, 0.85))}, longest {hours(max(waits))}, "
                  f"over 24 h: {sum(1 for w in waits if w > timedelta(hours=24))}")


def main():
    items = load_jira(sys.argv[1])
    prs = load_prs(sys.argv[2])
    if len(sys.argv) > 3:
        end = parse(sys.argv[3])
    else:
        end = max(t for it in items.values() for t, _, _ in it["events"])
    weekly(items, end)
    improvements(items, prs, end)


if __name__ == "__main__":
    main()
