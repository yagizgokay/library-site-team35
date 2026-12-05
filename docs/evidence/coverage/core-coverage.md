# Core coverage report

Measured on `main` at commit `6ad0b82` (2026-12-05, after LIB-27, LIB-33 and LIB-38 were merged) with `./mvnw clean verify` (H2, unit and integration tests merged by JaCoCo 0.8.12). CI produces the same report on every run as the `target/site/jacoco/` artifact.

## Scope and exclusions

| In scope (core business rules) | Excluded, and why |
|---|---|
| `com.team35.library.domain` (entities, policies, refusal exceptions) | `repo`: Spring Data interfaces with no own code; covered indirectly by the repository and service ITs |
| `com.team35.library.service` (use cases: lend, return, reserve, catalogue search) | `config`, `security`, `web`, `LibrarySiteApplication`: wiring, sign-in and pages, checked by ITs (`LoanPeriodPolicyConfigIT`, `ApplicationHealthIT`, `SignInIT`) but not gated |

The gate is the `check-core` execution in `pom.xml`: line coverage of `service/**` + `domain/**` must be at least 80 %; `./mvnw clean verify` fails below that.

## Result

| Scope | Line coverage | Branch coverage |
|---|---|---|
| domain | 97.9 % (138/141) | 90.0 % (18/20) |
| service | 100.0 % (86/86) | 100.0 % (34/34) |
| **Core (domain + service)** | **98.7 % (224/227)** | **96.3 % (52/54)** |
| Whole application | 97.4 % (258/265) | 93.3 % (56/60) |

Target ≥ 80 % line coverage on the core: met.

## What is not covered

| Class, line | What | Why it is acceptable now |
|---|---|---|
| `Item.getId()` | Getter | No caller reads the item id yet |
| `Member.getFullName()` | Getter | No caller yet; shown on the desk page (LIB-39) |
| `CopyNotOnLoanException.getState()` | Getter | No caller yet; the desk page (LIB-39) can use it to explain the refusal |
| `LoanPeriodPolicy` constructor, 2 branches | `null` loan-period map and `null` holiday list | Defensive defaults; Spring always passes both values. A `null` map is still rejected by the "every category" check |

## Updating

Re-run `./mvnw clean verify`, read `target/site/jacoco/index.html` (or `jacoco.csv`), and update the tables and the commit above. Change the gate only in `pom.xml` (`coverage.core.minimum`).
