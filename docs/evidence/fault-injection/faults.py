"""LIB-51 fault catalogue: each fault is one small change to a business rule in src/main.

Usage: python3 faults.py <worktree> list | <fault-id>
Each edit is (path relative to src/main/java/com/team35/library or "*" for every main source file, old, new).
"""
import pathlib
import sys

FAULTS = {
    "F01": ("BR-09 queue order reversed: the newest waiter gets the returned copy",
            [("*", "findByItemAndStatusOrderByReservedAtAscIdAsc", "findByItemAndStatusOrderByReservedAtDescIdAsc")]),
    "F02": ("BR-10 tie-break reversed: of two reservations made at the same moment, the later id goes first",
            [("*", "findByItemAndStatusOrderByReservedAtAscIdAsc", "findByItemAndStatusOrderByReservedAtAscIdDesc")]),
    "F03": ("BR-02 borrowing limit off by one at the desk: a member at the limit can borrow one more",
            [("service/LoanService.java", "if (active >= limit) {", "if (active > limit) {")]),
    "F04": ("S1-Q17 limit off by one for a waiter: a waiter already at the limit still gets the returned copy",
            [("service/ReservationService.java", "< limits.limitFor(member);", "<= limits.limitFor(member);")]),
    "F05": ("BR-14 hold no longer valid exactly at the deadline: expiry also takes holds whose deadline is now",
            [("*", "findByStatusAndHoldUntilBefore", "findByStatusAndHoldUntilLessThanEqual"),
             ("service/ReservationService.java", "!hold.getHoldUntil().isBefore(now)", "hold.getHoldUntil().isAfter(now)")]),
    "F06": ("BR-14 exam period off by one: the last day of an exam period counts as outside it",
            [("domain/ExamPeriod.java", "!day.isBefore(from) && !day.isAfter(to)", "!day.isBefore(from) && day.isBefore(to)")]),
    "F07": ("BR-14 hold windows swapped: 48 hours outside exams, 72 hours inside",
            [("domain/HoldWindowPolicy.java", "inExams ? examPeriod : normal", "inExams ? normal : examPeriod")]),
    "F08": ("S1-Q15 reservation ceiling off by one: a member with 5 open reservations can open a sixth",
            [("service/ReservationService.java", "if (open >= MAX_OPEN_RESERVATIONS) {", "if (open > MAX_OPEN_RESERVATIONS) {")]),
    "F09": ("BR-11 grace period off by one: one day more is charged",
            [("domain/FinePolicy.java", "long chargedDays = daysLate - tariff.graceDays();",
              "long chargedDays = daysLate - tariff.graceDays() + 1;")]),
    "F10": ("BR-11 cap per item ignored",
            [("domain/FinePolicy.java", ".multiply(BigDecimal.valueOf(chargedDays)).min(tariff.cap());",
              ".multiply(BigDecimal.valueOf(chargedDays));")]),
    "F11": ("BR-05 unpaid-fine threshold off by one: a balance equal to the threshold (0 TL) blocks",
            [("domain/UnpaidFineBlockPolicy.java", "unpaidFines.compareTo(threshold) > 0", "unpaidFines.compareTo(threshold) >= 0")]),
    "F12": ("S1-Q35 only one closed day skipped: a due day on a Sunday followed by a holiday stays on the holiday",
            [("domain/LoanPeriodPolicy.java", "while (isClosed(dueDay)) {", "if (isClosed(dueDay)) {")]),
    "F13": ("LIB-34 waiter who already has the title on loan is no longer skipped",
            [("service/ReservationService.java",
              "\n                        && !loans.existsByMemberAndCopyItemAndStatus(waiting.getMember(), returned.getItem(), LoanStatus.ACTIVE))",
              ")")]),
}

BASE = pathlib.Path("src/main/java/com/team35/library")


def apply(worktree, fault_id):
    root = pathlib.Path(worktree)
    _, edits = FAULTS[fault_id]
    for target, old, new in edits:
        files = sorted((root / BASE).rglob("*.java")) if target == "*" else [root / BASE / target]
        hits = 0
        for f in files:
            text = f.read_text()
            if old in text:
                hits += text.count(old)
                f.write_text(text.replace(old, new))
        if hits == 0:
            sys.exit(f"{fault_id}: '{old[:50]}' not found")


if __name__ == "__main__":
    if sys.argv[2] == "list":
        for key, (description, _) in FAULTS.items():
            print(f"{key}\t{description}")
    else:
        apply(sys.argv[1], sys.argv[2])
