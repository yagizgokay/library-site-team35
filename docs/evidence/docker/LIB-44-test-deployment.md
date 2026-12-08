# LIB-44: first test deployment with Docker Compose on PostgreSQL

| | |
|---|---|
| Date | 2026-12-08 |
| Run by | İsmet Özkan |
| Source revision | `7a3336c57191eeb263b837c2338c65b12040b0ab` (`main`) |
| Image | `library-site:local`, id `sha256:94f016b8aaa980640a5a078de450ebd8ea5e70604313ccdd3f00e43055089925`, built 2026-12-08T12:52:20Z from that revision |
| Database | `postgres:16` → PostgreSQL 16.16 |
| Host | macOS (arm64), Docker Engine 29.9.3, Docker Compose 5.7.1 |
| Data | Synthetic seed (`seed` profile), empty volume at start. `SEED_PASSWORD` set in a local `.env`, not committed |

The image tag is local. Versioned image tags tied to a CI run come with LIB-45.

## 1. Start

```bash
docker compose up --build -d
```

Both containers started. `app` waited for the `db` health check. The schema was empty before the start.

```
Database: jdbc:postgresql://db:5432/library (PostgreSQL 16.16)
Current version of schema "public": << Empty Schema >>
Migrating schema "public" to version "1 - items copies members"
...
Migrating schema "public" to version "7 - fines"
Successfully applied 7 migrations to schema "public", now at version v7 (execution time 00:00.037s)
Started LibrarySiteApplication in 3.193 seconds (process running for 3.665)
Seed data loaded: 8 members, 6 titles, 11 copies
```

`flyway_schema_history` in the database:

```
1|items copies members|t
2|loans|t
3|reservations|t
4|loan returns|t
5|member passwords|t
6|reservation holds|t
7|fines|t
```

## 2. Smoke test

| Step | Request | Result |
|---|---|---|
| Health | `GET /actuator/health` | `200 {"status":"UP","groups":["liveness","readiness"]}` |
| Sign-in | `POST /login` as `librarian1` with `SEED_PASSWORD` | `302` → `/` |
| Desk page | `GET /librarian/desk` | `200` |
| Lend preview | `SEED-0001` to `student1` | Shows Synthetic Student One (UNDERGRADUATE), 0 of 3 on loan, 0.00 TL unpaid fines, copy AVAILABLE, due date 2026-12-22 |
| Lend | Confirm loan | "Lent Synthetic Software Engineering (SEED-0001) to Synthetic Student One. Due back on 2026-12-22." Database: `SEED-0001` LOANED, 1 loan |
| Return | `SEED-0001` | "Returned Synthetic Software Engineering (SEED-0001). Put the copy back on the open shelf." Database: `SEED-0001` AVAILABLE |
| Wrong password | `POST /login` as `librarian1` with a wrong password | `302` → `/login?error` |

The steps were run with `curl`, with a cookie jar and the CSRF token of each form. The due date is 14 days after 2026-12-08 for an undergraduate member (BR-03).

## 3. Logs

All container logs (`docker compose logs`) after the steps above were searched:

| Search | Hits |
|---|---|
| Value of `SEED_PASSWORD` | 0 |
| The wrong password used in the sign-in test | 0 |
| Database password (`password=library`) | 0 |
| `password`, `secret`, `token` | 1, the migration name `5 - member passwords` |
| Usernames, member names, `@` | 0 member data; 1 hit is a Java object id (`PgConnection@5f0d8937`) |

Sign-ins, lends and returns are not logged, so no member data reaches the logs.

To check that the logs help find an error, `db` was stopped for a moment (`docker compose stop db`):

```
GET /actuator/health → 503 {"status":"DOWN",...}
WARN  o.s.b.a.jdbc.DataSourceHealthIndicator : DataSource health check failed
org.springframework.jdbc.CannotGetJdbcConnectionException: Failed to obtain JDBC Connection
Caused by: java.sql.SQLTransientConnectionException: HikariPool-1 - Connection is not available, request timed out after 30006ms
Caused by: org.postgresql.util.PSQLException: The connection attempt failed.
Caused by: java.net.UnknownHostException: db
```

The cause (the `db` host cannot be reached) can be read from the log. The log does not contain the database password. After `docker compose start db` the health check returned `UP` again.

## Result

All four LIB-44 acceptance criteria are met on revision `7a3336c`.
