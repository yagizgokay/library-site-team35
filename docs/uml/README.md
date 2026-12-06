# UML models

Models of the Library Site (LIB-23), checked against SRS v0.5.3 and the code on `main` after LIB-31 (PR #29). Each element names the requirement it comes from (UR, SR, BR, FS, SC, DT in the [SRS](../requirements/srs.md)).

| Model | File | Main sources |
|---|---|---|
| Use case diagram | [use-cases.md](use-cases.md) | UR-01–UR-09, SR-14 |
| Class diagram of the core domain | [class-diagram.md](class-diagram.md) | BR-01–BR-20, SR-01–SR-18 |
| Sequence diagram 1: two desks lend at once | [sequence-lend.md](sequence-lend.md) | FS-01, SC-01, UR-09, SR-15, ADR-001 |
| Sequence diagram 2: return with fine and allocation | [sequence-return.md](sequence-return.md) | FS-02, SC-02, BR-08, BR-09, BR-11, DT-01 |
| State diagrams: Copy and Reservation | [state-diagrams.md](state-diagrams.md) | BR-01, BR-08, BR-09, BR-14–BR-18 |

## Notation
- Sources are [Mermaid](https://mermaid.js.org/) blocks, which GitHub renders in place; edit the text, not a picture.
- Mermaid has no use case diagram type. The use case diagram is drawn as a flowchart: actors are marked «actor», use cases are rounded boxes, the system boundary is the box around them, and dotted arrows are «include».
- Elements that the SRS requires but the code does not have yet are marked **planned** with their work item (for example withdrawal, LIB-40). Everything not marked planned exists in the code as domain classes and services. Lending and returns have a web page, the circulation desk (`/librarian/desk`, LIB-39); reservations have no web page yet.
- When a rule or class changes, update the model in the same pull request.
