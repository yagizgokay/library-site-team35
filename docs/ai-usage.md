# Use of generative AI

Course rule: record the purpose and important outputs adopted; verify results; note substantial corrections. Never fabricate meetings, commits, TDD failures, reviews or pipeline runs.

| Date | Member | Tool / model | Purpose | Output adopted (file / commit) | How verified | Corrections made |
|---|---|---|---|---|---|---|
| 2026-11-30 | İbrahim Yağız Gökay | Claude Code (Claude Opus 5.5) | Initial repository skeleton: Maven/Spring Boot project, CI workflow, Docker files, document templates | Initial commit | Local `./mvnw clean verify` | |
| 2026-12-01 | İbrahim Yağız Gökay | Claude Code (Claude Opus 5.5) | LIB-26: drafted CopyTest (RED), Copy/Item/Member entities, Flyway V1 migration, repositories and repository ITs | LIB-26 branch commits | RED output checked for assertion failures; `./mvnw clean verify` passed on H2 with coverage gate. Later on 2026-12-01 also ran on PostgreSQL 16 with Docker Compose: V1 applied, schema validation passed, health UP | |
