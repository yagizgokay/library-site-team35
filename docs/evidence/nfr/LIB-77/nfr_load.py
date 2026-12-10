"""LIB-77 repeat of the LIB-50 NFR measurement, with the catalogue list of CR-02 added to the member mix.

Copied from docs/evidence/nfr/LIB-50/nfr_load.py with two changes: the list of catalogue requests (CATALOGUE
below) adds the list without a search (first page and a random page) to the four LIB-50 searches, and the sign-in
check looks for "Log out", the LIB-73 name of the sign-out button.

LIB-50 NFR measurement: desk confirmation time (NFR-01) and catalogue search time (NFR-02).

Based on the LIB-53 initial check (../LIB-53/desk_load.py). Workload of S1-Q31: 4 librarian sessions at the desk
and 40 member sessions at the same time.

- Each librarian session repeats: lend preview, lend confirm, return confirm, pausing DESK_PAUSE seconds before each
  step (0 = no pause, as in LIB-53, to show the headroom).
- Each member session repeats, with a 1 s pause: own loans page, start page, catalogue search. The search text
  rotates through four kinds (see SEARCHES), from one exact ISBN to a word that matches every title.

Response times are measured at the client, from sending the request to receiving the whole page (after the
redirect for lend and return confirmations, LIB-68).

Usage: python3 nfr_load.py <base-url> <password-file> <out.csv> <warmup-s> <measure-s> <pairs.csv> <desk-pause-s>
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
WARMUP, MEASURE = float(sys.argv[4]), float(sys.argv[5])
PAIRS, DESK_PAUSE = sys.argv[6], float(sys.argv[7])
PASSWORD = open(PASSWORD_FILE).read().strip()
LIBRARIANS, MEMBERS, MEMBER_PAUSE = 4, 40, 1.0
CSRF = re.compile(r'name="_csrf" value="([^"]+)"')

# Catalogue requests (team choice; the client gave no search mix). Each kind is measured separately.
# LIB-50 kinds: searches. LIB-77 kinds: the list without a search (CR-02), 20 titles per page.
def search(text):
    return lambda r: "/catalogue?" + urllib.parse.urlencode({"q": text(r)})


CATALOGUE = [
    ("search isbn", search(lambda r: "REF-%05d" % r.randint(1, 4990)), "</html>"),            # one title
    ("search title", search(lambda r: "Reference Title %d" % r.randint(1000, 4990)), "</html>"),  # one title
    ("search author", search(lambda r: "Synthetic Author %d" % r.randint(100, 699)), "</html>"),   # about 7 titles
    ("search broad", search(lambda r: "Synthetic"), "Titles 1–20 of "),  # every reference title, page 1
    ("list first page", lambda r: "/catalogue", "Titles 1–20 of 5000"),     # opening the catalogue (CR-02)
    ("list random page", lambda r: "/catalogue?page=%d" % r.randint(2, 250), " of 5000"),  # Next/Previous
]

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
        # LIB-73 renamed "Sign out" to "Log out" (top bar on every page); the LIB-50 copy looked for "sign out".
        if "log out" not in body.lower():
            raise RuntimeError("sign-in failed for " + username)

    def get(self, path):
        with self.opener.open(BASE + path, timeout=60) as response:
            return response.read().decode()

    def post(self, path, form):
        data = urllib.parse.urlencode(form).encode()
        with self.opener.open(BASE + path, data=data, timeout=60) as response:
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


def pause(seconds):
    if seconds > 0:
        time.sleep(seconds)


def librarian(copies, members):
    session = Session("librarian1")
    token = CSRF.search(session.get("/librarian/desk")).group(1)
    time.sleep(random.random() * max(DESK_PAUSE, 0.1))
    i = 0
    while time.monotonic() < stop_at:
        barcode, username = copies[i % len(copies)], members[i % len(members)]
        i += 1
        form = {"barcode": barcode, "username": username, "_csrf": token}
        timed("lend preview", lambda: session.post("/librarian/desk/lend/preview", form), "Confirm loan")
        pause(DESK_PAUSE)
        ok, body = timed("lend confirm (NFR-01)", lambda: session.post("/librarian/desk/lend", form), "Lent ")
        if not ok:
            print("lend refused:", barcode, username, re.sub(r"\s+", " ", body)[:200], file=sys.stderr)
        pause(DESK_PAUSE)
        timed("return confirm (NFR-01)",
              lambda: session.post("/librarian/desk/return", {"barcode": barcode, "_csrf": token}), "Returned ")
        pause(DESK_PAUSE)


def member(username, seed):
    rnd = random.Random(seed)
    session = Session(username)
    time.sleep(rnd.random() * MEMBER_PAUSE)
    i = 0
    while time.monotonic() < stop_at:
        step = i % 3
        if step == 0:
            timed("member page /my/loans", lambda: session.get("/my/loans"), "</html>")
        elif step == 1:
            timed("member page /", lambda: session.get("/"), "</html>")
        else:
            kind, path, expect = CATALOGUE[(i // 3) % len(CATALOGUE)]
            url = path(rnd)
            timed(kind + " (NFR-02)", lambda: session.get(url), expect)
        i += 1
        time.sleep(MEMBER_PAUSE)


def main():
    rows = [line.strip().split(",") for line in open(PAIRS) if line.strip()]
    copies, lenders = [r[0] for r in rows], [r[1] for r in rows]
    threads = []
    per = len(copies) // LIBRARIANS
    for k in range(LIBRARIANS):
        threads.append(threading.Thread(target=librarian, args=(
            copies[k * per:(k + 1) * per], lenders[k * per:(k + 1) * per])))
    for n in range(MEMBERS):
        threads.append(threading.Thread(target=member, args=("ref.m%04d" % (1001 + n), n)))
    for t in threads:
        t.start()
    for t in threads:
        t.join()

    with open(OUT, "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["kind", "start_s", "ms", "ok"])
        w.writerows(records)
    print(f"warm-up {WARMUP:.0f} s (not counted), measured {MEASURE:.0f} s; {LIBRARIANS} librarian sessions with "
          f"{DESK_PAUSE:g} s pause before each step, {MEMBERS} member sessions with {MEMBER_PAUSE:g} s pause")
    print("| Request | Count | Failed | Median ms | 95th pct ms | Max ms |")
    print("|---|---|---|---|---|---|")
    for kind in sorted({r[0] for r in records}):
        ms = sorted(r[2] for r in records if r[0] == kind)
        failed = sum(1 for r in records if r[0] == kind and not r[3])
        p95 = ms[max(0, int(round(0.95 * len(ms))) - 1)]
        print(f"| {kind} | {len(ms)} | {failed} | {statistics.median(ms):.0f} | {p95:.0f} | {max(ms):.0f} |")


if __name__ == "__main__":
    main()
