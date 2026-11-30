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
```bash
docker compose up --build -d
curl http://localhost:8080/actuator/health
docker compose logs app
```

## Reset
```bash
docker compose down -v   # removes the database volume; next start re-runs migrations and seed data
```

## Rollback
_To be written with the first release (re-deploy the previous image tag; migrations are forward-only and additive)._

## Independent setup attempts
| Date | Person (not the guide's author) | Result | Problems found | Fixes |
|---|---|---|---|---|
