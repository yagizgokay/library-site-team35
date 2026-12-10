"""LIB-50 NFR-06: availability of the test environment during desk hours.

Polls /actuator/health every INTERVAL seconds and appends one line per check to a CSV file:
time in UTC, time in Istanbul, whether that moment is in desk hours (S1-Q35), and the result (UP, or the status or
error). Stop it with Ctrl+C; run it again with the same file to continue.

    python3 health_monitor.py poll <base-url> <out.csv> [interval-s]
    python3 health_monitor.py report <out.csv>

Desk hours (S1-Q35): Monday to Friday 08:30-22:00, Saturday 10:00-17:00, closed on Sundays. Official holidays are not
excluded automatically; remove those days from the file before the report if the monitoring covers one.

The report counts only checks made in desk hours: availability = checks that answered UP / all such checks. It also
states the gaps (time in desk hours with no check, for example while the laptop was asleep), because a gap is not
evidence of being UP.
"""
import csv
import json
import sys
import time
import urllib.request
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

ISTANBUL = ZoneInfo("Europe/Istanbul")


def in_desk_hours(local):
    minutes = local.hour * 60 + local.minute
    if local.weekday() <= 4:
        return 8 * 60 + 30 <= minutes < 22 * 60
    if local.weekday() == 5:
        return 10 * 60 <= minutes < 17 * 60
    return False


def check(base):
    try:
        with urllib.request.urlopen(base + "/actuator/health", timeout=10) as response:
            return json.loads(response.read().decode()).get("status", "UNKNOWN")
    except Exception as error:  # any failure to answer counts as not UP
        return "ERROR " + type(error).__name__


def poll(base, out, interval):
    while True:
        now = datetime.now(timezone.utc)
        local = now.astimezone(ISTANBUL)
        status = check(base)
        with open(out, "a", newline="") as f:
            csv.writer(f).writerow([now.isoformat(timespec="seconds"), local.isoformat(timespec="seconds"),
                                    in_desk_hours(local), status])
        time.sleep(interval)


def report(out):
    rows = [r for r in csv.reader(open(out)) if r]
    desk = [r for r in rows if r[2] == "True"]
    up = sum(1 for r in desk if r[3] == "UP")
    # A gap: two consecutive checks more than 5 minutes apart, with at least one of them in desk hours.
    gaps = [(datetime.fromisoformat(a[0]), datetime.fromisoformat(b[0])) for a, b in zip(rows, rows[1:])
            if datetime.fromisoformat(b[0]) - datetime.fromisoformat(a[0]) > timedelta(minutes=5)
            and "True" in (a[2], b[2])]
    print(f"checks: {len(rows)} in total, {len(desk)} in desk hours, from {rows[0][1]} to {rows[-1][1]} (Istanbul)")
    if desk:
        print(f"availability in desk hours: {up} of {len(desk)} checks UP = {100.0 * up / len(desk):.2f} %")
    for a, b in gaps:
        print(f"gap in desk hours: {a.astimezone(ISTANBUL):%Y-%m-%d %H:%M} to {b.astimezone(ISTANBUL):%H:%M}"
              f" ({(b - a).total_seconds() / 60:.0f} min without a check)")
    for r in desk:
        if r[3] != "UP":
            print("not UP:", r[1], r[3])


if __name__ == "__main__":
    if sys.argv[1] == "poll":
        poll(sys.argv[2], sys.argv[3], float(sys.argv[4]) if len(sys.argv) > 4 else 60)
    else:
        report(sys.argv[2])
