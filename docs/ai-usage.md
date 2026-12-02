# Use of generative AI

Course rule: record the purpose and important outputs adopted; verify results; note substantial corrections. Never fabricate meetings, commits, TDD failures, reviews or pipeline runs.

| Date | Member | Tool / model | Purpose | Output adopted (file / commit) | How verified | Corrections made |
|---|---|---|---|---|---|---|
| 2026-11-30 | İbrahim Yağız Gökay | Claude Code (Claude Opus 5.5) | Initial repository skeleton: Maven/Spring Boot project, CI workflow, Docker files, document templates | Initial commit | Local `./mvnw clean verify` | |
| 2026-11-30 | İbrahim Yağız Gökay | Claude Code (Claude Opus 5.5) | LIB-20 document analysis: searched for and summarised library circulation regulations (Marmara University directive, University of Mississippi policy), drafted findings and requirement candidates | docs/requirements/document-analysis.md | D2 article numbers and figures checked against the full PDF text; D3 figures first taken from an AI summary of the page, then re-checked against the page text on 2026-12-02 after review | |
| 2026-12-01 | İbrahim Yağız Gökay | Claude Code (Claude Opus 5.5) | LIB-19 preparation: drafted the interview guide for client session 1 (question list grouped by topic, timing, role-player rules) | docs/requirements/client-sessions/session-1-guide.md | Checked against the LIB-19 acceptance criteria topic list | |
| 2026-12-01 | İbrahim Yağız Gökay | Claude Code (Claude Opus 5.5) | LIB-19: edited the session 1 record written from the team's notes — fixed regulation article references, separated team design notes from client decisions, marked the fine proposal as a team proposal (corrected 2026-12-02: the fine decision was made in the session, S1-Q11; there was no instructor approval) | docs/requirements/client-sessions/session-1-2026-12-01.md | Session content checked by the note-taker against the session | No answers added; wording of decisions shortened |
