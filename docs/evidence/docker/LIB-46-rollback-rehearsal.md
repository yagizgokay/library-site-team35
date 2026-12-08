# LIB-46: deployment rollback rehearsal

| | |
|---|---|
| Date | 2026-12-08 |
| Run by | İsmet Özkan |
| Compose file | `docker-compose.yml` of this branch (adds the app health check and `APP_PORT`), on top of `main` 8bee97d |
| Previous release | [v0.1.0](https://github.com/yagizgokay/library-site-team35/releases/tag/v0.1.0): `library-site-0.1.0-2620aec-image-arm64.tar.gz` downloaded from the release, checked against `SHA256SUMS` (OK) and loaded as `library-site:0.1.0-2620aec`, id `sha256:8f8526788f9c9168ac3f141b51994efb4f401fd14410ac1c4fb444d1adc68f81`. Image labels: version `0.1.0`, revision `2620aec857905f1165a0a700f36f3a045c3e7eb3` |
| Broken candidate | `library-site:0.1.1-lib46-broken`, id `sha256:fd15c5ffce705f0a7a1c25eed40cafcad33d0a66d2d7e39289f15e6e38576e59`, built locally from `main` 8bee97d plus the two rehearsal-only files below. Never pushed, never released; image and source deleted after the run |
| Database | `postgres:16` → PostgreSQL 16.16, new empty volume `lib46_db-data` |
| Host | macOS (arm64), Docker Engine 29.9.3, Docker Compose 5.7.1 |
| Data | Synthetic seed (`seed` profile). `SEED_PASSWORD` was a random test value in a local env file outside the repository, deleted after the run |

The rehearsal ran as its own Compose project (`-p lib46`) on host port 18080, so it shared no container, network or volume with anything else on the machine.

```bash
dc() { docker compose -p lib46 --env-file <local env file with SEED_PASSWORD and APP_PORT=18080> "$@"; }
```

## The broken candidate

The candidate is the current `main` with two changes that exist only for the rehearsal:

- `V9__rehearsal_loan_note.sql`: an additive migration, `ALTER TABLE loans ADD COLUMN rehearsal_note VARCHAR(200);` (nullable, not used by v0.1.0).
- `BrokenCandidateHealth`: a `HealthIndicator` that always returns `Health.down()`. The application starts and serves pages, but `/actuator/health` reports `DOWN`, which is the failure the health check must catch.

## 1. Deploy the previous release v0.1.0

```bash
APP_IMAGE=library-site:0.1.0-2620aec dc up -d --wait --no-build
```

```
Container lib46-app-1 Healthy
up exit=0
container=/lib46-app-1 image=library-site:0.1.0-2620aec state=running health=healthy
{"status":"UP","groups":["liveness","readiness"]} http=200
Successfully applied 8 migrations to schema "public", now at version v8
Seed data loaded: 8 members, 6 titles, 11 copies
```

Data recorded before the failed deploy: `librarian1` signed in and lent copy `SEED-0001` to `student1` at the desk (`curl` with a cookie jar and the CSRF token of each form).

```
login http=302 -> http://localhost:18080/
Lent Synthetic Software Engineering (SEED-0001) to Synthetic Student One.
Due back on 2026-12-22.
```

Database (`loans` joined with members and copies; `flyway_schema_history`):

```
1|student1|SEED-0001|LOANED|ACTIVE|2026-12-22 23:59:59+00
versions 1–8 applied, all success = t
```

## 2. Deploy the broken candidate: detected by the health check

```bash
APP_IMAGE=library-site:0.1.1-lib46-broken dc up -d --wait --no-build app
```

```
Container lib46-app-1 Recreated
Container lib46-app-1 Started
container lib46-app-1 is unhealthy
up exit=1 after 86s
container=/lib46-app-1 image=library-site:0.1.1-lib46-broken state=running health=unhealthy
{"status":"DOWN","groups":["liveness","readiness"]} http=503
Migrating schema "public" to version "9 - rehearsal loan note"
Successfully applied 1 migration to schema "public", now at version v9
Started LibrarySiteApplication in 3.016 seconds
Seed data skipped: the database already has members or titles
```

The process started and the container kept running, so only the health check shows the failure: `docker compose up --wait` exits with code 1 once the container is `unhealthy` (start period 60 s, then 6 failed checks at 5 s intervals). The candidate already applied its migration V9. The loan from step 1 is unchanged:

```
1|student1|SEED-0001|LOANED|ACTIVE|2026-12-22 23:59:59+00
versions 1–9 applied, all success = t
```

## 3. Roll back to v0.1.0

```bash
APP_IMAGE=library-site:0.1.0-2620aec dc up -d --wait --no-build app
```

```
Container lib46-app-1 Healthy
up exit=0 after 6s
container=/lib46-app-1 image=library-site:0.1.0-2620aec state=running health=healthy
{"status":"UP","groups":["liveness","readiness"]} http=200
Current version of schema "public": 9
WARN  Schema "public" has a version (9) that is newer than the latest available migration (8) !
Schema "public" is up to date. No migration necessary.
Started LibrarySiteApplication in 3.054 seconds
```

The data from before the failed deploy is preserved: the loan is still there and the rolled-back service works with it. `librarian1` signed in and took the copy back at the desk:

```
1|student1|SEED-0001|LOANED|ACTIVE|2026-12-22 23:59:59+00     (after rollback, before the return)
Returned Synthetic Software Engineering (SEED-0001).
Put the copy back on the open shelf.
1|student1|SEED-0001|AVAILABLE|RETURNED|2026-12-22 23:59:59+00 (after the return)
```

The column `rehearsal_note` from V9 is still in `loans` (nullable) and v0.1.0 ignores it. `student1` could sign in (`302 → /`). `GET /my/loans` gives 404 on v0.1.0, as expected: that page came with LIB-32, after the release.

## Data compatibility

- Migrations are **forward-only**: the database is never migrated down. A rollback changes only the application image; the schema stays at the version the newer image left.
- This works because migrations are **additive**: new tables and new nullable (or defaulted) columns. The older code does not read them, Hibernate's `ddl-auto: validate` accepts extra columns, and Flyway only warns about a schema version newer than its own migrations (seen above) instead of failing.
- A change that is not additive (dropping or renaming a column, adding `NOT NULL` without a default, changing a type) would break the previous release after the new migration has run. Such a change is split over two releases: first add the new structure and write to both, then remove the old structure in a later release, once a rollback past it is no longer needed.
- The rehearsal's V9 was additive, so the rollback was safe. Data written by the broken candidate in its own new column would stay in the database and be ignored by v0.1.0.

## Clean-up

`dc down -v` removed the rehearsal containers, network and volume. The candidate image and its source were deleted. The released image `library-site:0.1.0-2620aec` stays loaded for later use.

## Found during the rehearsal (outside LIB-46)

The `due_at` value above is `2026-12-22 23:59:59+00`, i.e. the end of the due day in UTC, not 23:59:59 Europe/Istanbul as OQ-07 states (that would be `20:59:59+00`). The app takes its clock from `Clock.systemDefaultZone()` and the container's default time zone is UTC. The tests use a fixed Istanbul clock, so they do not see it. Recorded for a separate work item; it did not affect the rollback.
