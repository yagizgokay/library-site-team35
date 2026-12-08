# Setup guide

## Prerequisites
- JDK 21 or newer (`java -version`)
- Git
- Docker Desktop (only for the PostgreSQL test environment)

## Build and test
```bash
git clone <repo-url> && cd <repo>
./mvnw clean verify
```
Reports: `target/surefire-reports`, `target/failsafe-reports`, `target/site/jacoco/index.html`.

## Run locally (H2 in-memory)
```bash
./mvnw spring-boot:run
curl http://localhost:8080/actuator/health   # {"status":"UP",...}
```

## Run the test environment (app + PostgreSQL)
Choose a password for the seeded test accounts and keep it out of the repository: export it in your shell or put `SEED_PASSWORD=...` in a local `.env` file next to `docker-compose.yml` (`.env` is git-ignored).
```bash
export SEED_PASSWORD='<choose one>'
docker compose up --build -d
curl http://localhost:8080/actuator/health
docker compose logs app | grep "Seed data"   # Seed data loaded: 8 members, 6 titles, 11 copies
```
Then sign in at http://localhost:8080/login with a seeded username and `SEED_PASSWORD`. Without `SEED_PASSWORD` the accounts are still created but cannot sign in.

The `app` container has a health check on `/actuator/health`. `docker compose up -d --wait` returns only when the app is healthy and exits with an error if it is not (at most 60 s start period plus 6 failed checks 5 s apart). If port 8080 is taken, set another host port, e.g. `APP_PORT=18080 docker compose up -d`.

## Seed data (synthetic)
The `seed` profile (on in `docker-compose.yml`) fills an **empty** database on startup; a restart with data already present changes nothing. Source: `SeedData` in `src/main/java/com/team35/library/config/`. All names are invented.

| Username | Category | Role | Note |
|---|---|---|---|
| `student1`, `student2` | UNDERGRADUATE | MEMBER | |
| `graduate1` | GRADUATE | MEMBER | |
| `academic1`, `academic2` | ACADEMIC | MEMBER | |
| `staff1` | ADMINISTRATIVE | MEMBER | |
| `student.left` | UNDERGRADUATE | MEMBER | Inactive (left the university, BR-06) |
| `librarian1` | ADMINISTRATIVE | LIBRARIAN | Opens `/librarian/desk` |

Six titles (ISBN `9780000001001`–`9780000001006`) with 11 copies, barcodes `SEED-0001`–`SEED-0011`, all AVAILABLE. No loans or reservations are seeded.

## Reset
```bash
docker compose down -v   # removes the database volume
docker compose up -d     # migrations run again and the seed fills the empty database
```
Check that the reset gives the same data (password hashes differ on every load because BCrypt salts each one, so they are left out):
```bash
docker compose exec db psql -U library -d library -Atc \
  "SELECT username, category, role, active FROM members ORDER BY username;
   SELECT i.isbn, c.barcode, c.state FROM copies c JOIN items i ON i.id = c.item_id ORDER BY c.barcode;"
```
Run it before `down -v` and after the new start; the two outputs must be identical.

## Releases
A release is a tag `vMAJOR.MINOR.PATCH` on a commit of `main`.
```bash
git checkout main && git pull
git tag -a v0.1.0 -m "v0.1.0"
git push origin v0.1.0
```
The tag starts the CI workflow. **Build & Test** runs on the tagged revision; only if it passes, the **Release** job:
1. checks that the tag has the form `vX.Y.Z` and is on `main`;
2. builds the jar with the version set to `X.Y.Z` and names it `library-site-X.Y.Z-<short SHA>.jar`;
3. builds the Docker image `library-site:X.Y.Z-<short SHA>` for `linux/amd64` and `linux/arm64`, with the version and the full source revision as image labels;
4. publishes a GitHub release with the jar, both images (`docker save` archives) and `SHA256SUMS`. The release notes give the source revision, the link to the CI run and the work items (LIB-n) named in the commit messages since the previous release.

The released jar and image are built again from the tagged revision after the version is set, so they are not the same files that Build & Test checked. The source revision and the dependencies are the same, and Build & Test passed on that revision.

Run a released image on the test environment:
```bash
gh release download v0.1.0 --pattern '*image-arm64.tar.gz'   # amd64 on Intel/AMD machines
docker load -i library-site-0.1.0-*-image-arm64.tar.gz       # prints the image name
APP_IMAGE=library-site:0.1.0-<short SHA> docker compose up -d --no-build
curl http://localhost:8080/actuator/health
```

## Rollback
If a new image fails its health check after deployment, put the previous released image back. The database stays as it is.

1. Detect: deploy with `--wait`; a non-zero exit, or `docker compose ps` showing `unhealthy`, means the new image is not healthy.
   ```bash
   APP_IMAGE=library-site:<new version>-<short SHA> docker compose up -d --wait --no-build app
   docker compose ps app
   curl http://localhost:8080/actuator/health        # {"status":"DOWN"} with HTTP 503
   ```
2. Roll back: load the previous release's image (see Releases) if it is not on the machine, and start it on the same database. Do not use `down -v`: it deletes the data.
   ```bash
   APP_IMAGE=library-site:<previous version>-<short SHA> docker compose up -d --wait --no-build app
   curl http://localhost:8080/actuator/health        # {"status":"UP"}
   ```
3. Check: sign in, look at a record created before the failed deployment, and record the run in `docs/evidence/docker/`.

**Data compatibility.** Migrations are forward-only: the database is never migrated down, so after a rollback it keeps the schema version of the newer image. This is safe because every migration is additive (new tables, new nullable or defaulted columns). The previous release does not read the new structure, Hibernate's `validate` accepts extra columns, and Flyway logs only a warning that the schema is newer than its own migrations. A change that is not additive (drop, rename, new `NOT NULL` without default, type change) must be split over two releases so that the previous release keeps working.

Rehearsed on 2026-12-08 with v0.1.0 and a broken candidate: [LIB-46-rollback-rehearsal.md](evidence/docker/LIB-46-rollback-rehearsal.md).

## Independent setup attempts
| Date | Person (not the guide's author) | Result | Problems found | Fixes |
|---|---|---|---|---|
