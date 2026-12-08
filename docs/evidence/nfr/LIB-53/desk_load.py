"""LIB-53 initial NFR check: desk confirmation times under the S1-Q31 workload.

4 librarian sessions lend and return copies without pause; 40 member sessions open their own pages
with a 1 s pause between requests. Response times are measured at the client on the same machine.

Usage: python3 desk_load.py <base-url> <password-file> <out.csv> [warmup-s] [measure-s]
The password is read from a file so that it does not appear in the command line or in the output.
"""
import csv
import http.cookiejar
import random
import re
import statistics
import sys
import threading
import time
import urllib.parse
import urllib.request

BASE, PASSWORD_FILE, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
WARMUP = float(sys.argv[4]) if len(sys.argv) > 4 else 30
MEASURE = float(sys.argv[5]) if len(sys.argv) > 5 else 180
PASSWORD = open(PASSWORD_FILE).read().strip()
LIBRARIANS, MEMBERS, MEMBER_PAUSE = 4, 40, 1.0
CSRF = re.compile(r'name="_csrf" value="([^"]+)"')

records, lock = [], threading.Lock()
start = time.monotonic()
stop_at = start + WARMUP + MEASURE


class Session:
    def __init__(self, username):
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
        page = self.get("/login")
        token = CSRF.search(page).group(1)
        body = self.post("/login", {"username": username, "password": PASSWORD, "_csrf": token})
        if "Sign out" not in body and "sign out" not in body.lower():
            raise RuntimeError("sign-in failed for " + username)

    def get(self, path):
        with self.opener.open(BASE + path, timeout=30) as response:
            return response.read().decode()

    def post(self, path, form):
        data = urllib.parse.urlencode(form).encode()
        with self.opener.open(BASE + path, data=data, timeout=30) as response:
            return response.read().decode()


def timed(kind, call, expect):
    t0 = time.monotonic()
    ok, body = True, ""
    try:
        body = call()
        ok = expect in body
    except Exception as error:  # an error counts as a failed request with its time
        ok, body = False, str(error)
    t1 = time.monotonic()
    if t0 >= start + WARMUP and t1 <= stop_at:
        with lock:
            records.append((kind, round(t0 - start, 3), round((t1 - t0) * 1000, 1), ok))
    return ok, body


def librarian(index, copies, members):
    session = Session("librarian1")
    token = CSRF.search(session.get("/librarian/desk")).group(1)
    i = 0
    while time.monotonic() < stop_at:
        barcode, username = copies[i % len(copies)], members[i % len(members)]
        i += 1
        form = {"barcode": barcode, "username": username, "_csrf": token}
        timed("lend preview", lambda: session.post("/librarian/desk/lend/preview", form), "Confirm loan")
        ok, body = timed("lend confirm (NFR-01)", lambda: session.post("/librarian/desk/lend", form), "Lent ")
        if not ok:
            print("lend refused:", barcode, username, re.sub(r"\s+", " ", body)[:200], file=sys.stderr)
        timed("return confirm (NFR-01)",
              lambda: session.post("/librarian/desk/return", {"barcode": barcode, "_csrf": token}), "Returned ")


def member(username):
    session = Session(username)
    pages = ["/my/loans", "/"]
    i = 0
    time.sleep(random.random() * MEMBER_PAUSE)
    while time.monotonic() < stop_at:
        path = pages[i % 2]
        i += 1
        timed("member page " + path, lambda: session.get(path), "</html>")
        time.sleep(MEMBER_PAUSE)


def main():
    available = [line.split(",") for line in open(sys.argv[6])] if len(sys.argv) > 6 else []
    copies = [row[0].strip() for row in available if row[0].strip()]
    lenders = [row[1].strip() for row in available if len(row) > 1 and row[1].strip()]
    members_for_pages = ["ref.m%04d" % n for n in range(1001, 1001 + MEMBERS)]
    threads = []
    per = len(copies) // LIBRARIANS
    for k in range(LIBRARIANS):
        threads.append(threading.Thread(target=librarian, args=(
            k, copies[k * per:(k + 1) * per], lenders[k * per:(k + 1) * per])))
    for username in members_for_pages:
        threads.append(threading.Thread(target=member, args=(username,)))
    for t in threads:
        t.start()
    for t in threads:
        t.join()

    with open(OUT, "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["kind", "start_s", "ms", "ok"])
        w.writerows(records)
    kinds = sorted({r[0] for r in records})
    print(f"warm-up {WARMUP:.0f} s (not counted), measured {MEASURE:.0f} s; "
          f"{LIBRARIANS} librarian sessions without pause, {MEMBERS} member sessions with {MEMBER_PAUSE:.0f} s pause")
    print("| Request | Count | Failed | Median ms | 95th pct ms | Max ms |")
    print("|---|---|---|---|---|---|")
    for kind in kinds:
        ms = sorted(r[2] for r in records if r[0] == kind)
        failed = sum(1 for r in records if r[0] == kind and not r[3])
        p95 = ms[max(0, int(round(0.95 * len(ms))) - 1)]
        print(f"| {kind} | {len(ms)} | {failed} | {statistics.median(ms):.0f} | {p95:.0f} | {max(ms):.0f} |")


if __name__ == "__main__":
    main()
