# Library Site — Team 35

CSE4123 Software Engineering term project, Topic 15 (Library Site). Method: **Kanban**.

| Member | Student ID |
|---|---|
| İbrahim Yağız Gökay | 240315005 |
| Emir Furkan Oymak | 230315049 |
| İsmet Özkan | 220315089 |

Jira space key: `LIB`. Every branch, commit and pull request names its work item (`LIB-<n>`).

## Quick start

Requirements: JDK 21+, Docker (optional, for the PostgreSQL test environment).

```bash
./mvnw clean verify          # build + unit tests + integration tests + coverage gate
./mvnw spring-boot:run       # run locally with in-memory H2 on http://localhost:8080
docker compose up --build -d # run app + PostgreSQL 16
```

Health check: `GET /actuator/health`. Full instructions: [docs/setup-guide.md](docs/setup-guide.md).

## Stack

Java 21 · Spring Boot 3.3 (Web, Thymeleaf, Data JPA, Validation, Actuator) · Flyway · H2 (dev/test) · PostgreSQL 16 (test environment) · JUnit 5 · AssertJ · Mockito · JaCoCo · GitHub Actions · Docker Compose.

## Code layout

```
src/main/java/com/team35/library/
  web/       controllers + views (no business rules)
  service/   business rules — TDD + coverage core scope
  domain/    entities, state enums, exceptions — TDD + coverage core scope
  repo/      Spring Data repositories
src/main/resources/db/migration/   Flyway migrations (V1__..., forward-only)
```

Tests: `*Test.java` = unit tests (Surefire), `*IT.java` = integration/acceptance tests (Failsafe).

## How we work

See [CONTRIBUTING.md](CONTRIBUTING.md) (branches, commits, TDD evidence, reviews) and [docs/kanban/](docs/kanban/) (workflow, WIP limits, Definition of Done).

All evidence is listed in [docs/evidence-index.md](docs/evidence-index.md).
