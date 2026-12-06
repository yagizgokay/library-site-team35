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

## Rollback
_To be written with the first release (re-deploy the previous image tag; migrations are forward-only and additive)._

## Independent setup attempts
| Date | Person (not the guide's author) | Result | Problems found | Fixes |
|---|---|---|---|---|
