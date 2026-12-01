# TDD evidence (min. one cycle per member, min. max(5, team size) cycles)

| Work item | Requirement | Owner | Test(s) | RED tag + output file | Why RED shows missing behaviour | GREEN tag + output file | REFACTOR commit / note |
|---|---|---|---|---|---|---|---|
| LIB-26 | DA-01 (SRS ID pending LIB-21): each copy recorded separately, new copy starts AVAILABLE | İbrahim Yağız Gökay | `CopyTest.newCopyStartsAvailable`, `CopyTest.newCopyKeepsItsItemAndBarcode` | `tdd/LIB-26-red`, [LIB-26-red.txt](evidence/tdd/LIB-26-red.txt) | Stub `Copy` compiled but returned `null`; both tests failed on assertions (`expected: AVAILABLE`), not on compile or environment errors | `tdd/LIB-26-green`, [LIB-26-green.txt](evidence/tdd/LIB-26-green.txt) | No refactoring of the rule. JPA mapping, Flyway V1 and repository ITs added in a separate commit after GREEN |
