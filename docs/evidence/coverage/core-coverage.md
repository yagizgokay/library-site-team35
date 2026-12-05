# Core coverage report

Measured on `main` at commit `6dfd5ba` (2026-12-06, after LIB-27, LIB-33, LIB-38 and LIB-34 were merged) with `./mvnw clean verify` (H2, unit and integration tests merged by JaCoCo 0.8.12). CI produces the same report on every run as the `target/site/jacoco/` artifact.

## Scope and exclusions

| In scope (core business rules) | Excluded, and why |
|---|---|
| `com.team35.library.domain` (entities, policies, refusal exceptions) | `repo`: Spring Data interfaces with no own code; covered indirectly by the repository and service ITs |
| `com.team35.library.service` (use cases: lend, return, reserve, allocate a returned copy, catalogue search) | `config`, `security`, `web`, `LibrarySiteApplication`: wiring, sign-in and pages, checked by ITs (`LoanPeriodPolicyConfigIT`, `ApplicationHealthIT`, `SignInIT`) but not gated |

The gate is the `check-core` execution in `pom.xml`: line coverage of `service/**` + `domain/**` must be at least 80 %; `./mvnw clean verify` fails below that.

## Result

| Scope | Line coverage | Branch coverage |
|---|---|---|
| domain | 99.4 % (171/172) | 94.1 % (32/34) |
| service | 100.0 % (108/108) | 100.0 % (50/50) |
| **Core (domain + service)** | **99.6 % (279/280)** | **97.6 % (82/84)** |
| Whole application | 98.1 % (317/323) | 92.7 % (89/96) |

Target ≥ 80 % line coverage on the core: met.

## What is not covered

| Class, line | What | Why it is acceptable now |
|---|---|---|
| `Item.getId()` | Getter | No caller reads the item id yet |
| `LoanPeriodPolicy` constructor, 2 branches | `null` loan-period map and `null` holiday list | Defensive defaults; Spring always passes both values. A `null` map is still rejected by the "every category" check |

## Updating

Re-run `./mvnw clean verify`, read `target/site/jacoco/index.html` (or `jacoco.csv`), and update the tables and the commit above. Change the gate only in `pom.xml` (`coverage.core.minimum`).
