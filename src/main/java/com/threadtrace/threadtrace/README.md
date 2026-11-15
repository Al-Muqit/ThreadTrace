# ThreadTrace — Batch-Level Textile Supply Chain Traceability & Digital Product Passport (DPP)

**Course:** CSE444 — Software Architecture & Design Patterns  
**Stack:** Java 25, Spring Boot 4.1.2, PostgreSQL 17, Redis, ZXing QR, JUnit 5

---

## Architecture & Design Patterns Mapping (8 Patterns)

| # | Design Pattern | Package / Implementation | Functional Requirement |
|---|---|---|---|
| 1 | **State Pattern** | `pattern.state` (`LotState`, `LotStateMachine`) | `FR2, FR4` — Enforces valid lot lifecycle transitions (`RECEIVED -> IN_PROCESS -> COMPLETED / QUARANTINED`) |
| 2 | **Composite Pattern** | `pattern.composite` (`TraceComponent`, `LotCompositeNode`, `ProcessLeafNode`) | `FR3` — Models multi-tier forward & backward lot transformation trees |
| 3 | **Visitor Pattern** | `pattern.visitor` (`TraceVisitor`, `OrphanAndRiskAuditVisitor`) | `FR3` — Traverses trace graphs to detect orphan lots & unverified supplier links |
| 4 | **Strategy Pattern** | `pattern.strategy` (`StandardEmissionStrategy`, `EcoCertifiedEmissionStrategy`) | `FR6` — Interchangeable water (L), energy (kWh), and $CO_2e$ (kg) footprint engines |
| 5 | **Observer Pattern** | `pattern.observer` (`ComplianceAuditLoggerObserver`, `PassportRecertificationObserver`) | `FR5, FR7` — Detects expiring/expired certificates and auto-bumps DPP versions |
| 6 | **Builder Pattern** | `pattern.builder` (`DigitalProductPassportBuilder`) | `FR7` — Assembles versioned EU ESPR Digital Product Passports with ZXing QR codes |
| 7 | **Proxy Pattern** | `pattern.proxy` (`SelectiveDisclosurePassportProxy`) | `FR8, QA3` — Redacts pricing & factory addresses for consumers; enforces brand isolation |
| 8 | **Adapter Pattern** | `pattern.adapter` (`CsvErpImportAdapter`, `ExcelXlsxErpImportAdapter`) | `FR9` — Normalizes legacy CSV and Excel (`.xlsx`) ERP files into canonical batch rows |

---

## Prerequisites & Local Setup

1. **PostgreSQL 17** running on `localhost:5432` with database `threadtrace` (`postgres` / `postgres`).
2. **Redis** running on `localhost:6379`.
3. **Java 25** installed.

### Run Automated Verification Suite (JUnit 5)
```bash
.\mvnw.cmd test