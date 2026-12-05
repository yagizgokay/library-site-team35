# Requirement change log (from the first baseline)

Baseline: [SRS](srs.md) v0.2 of 2026-12-02 (LIB-21). Every change to an agreed user requirement or business rule after this baseline is recorded below before it is implemented.

| Request ID | Date | Requester | Reason | Affected requirements | Impact (code, tests, docs) | Decision (by whom) | Implementation status (work item, merge) |
|---|---|---|---|---|---|---|---|
| CR-01 | 2026-12-06 | Darya Leven (independent review, LIB-24) | Review findings V-03, V-06, V-07, V-08, V-10, V-11, V-12, V-13, V-15, V-18, V-19 (SRS §14; [review record](../reviews/LIB-24-srs-review.md)): rules stated more exactly; no rule is reversed | UR-05, BR-05, BR-09, BR-11, BR-12, BR-14, BR-17, BR-18, BR-20 | Code: none; the clarified wording matches the current behaviour (DT-01 R5, LIB-34) or concerns parts not built yet (fines, LIB-61 to LIB-64; holidays in configuration). Tests: none. Docs: SRS v0.3 | Accepted (İsmet Özkan, requirements coordination); working assumptions to confirm with the client in LIB-56 | SRS v0.3 (LIB-24, PR #23) |
