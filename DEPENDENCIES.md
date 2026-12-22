# Task Dependencies & Critical Path

This document defines the exact execution order and dependency graph across all 31 tasks in `TASKS.md`.

---

## 1. Module Dependency Graph

```mermaid
flowchart TD
    M1["Milestone 1: Design System & Shared UI (T-001..T-003)"]
    M2["Milestone 2: DB Schema v7, Models & Backup (T-004..T-008)"]
    M3["Milestone 3: 5-Tab Navigation Shell & Drawer (T-009..T-011)"]
    M4["Milestone 4: Products Redesign & Barcode (T-012..T-015)"]
    M5["Milestone 5: Suppliers & Payment Ledger (T-016..T-019)"]
    M6["Milestone 6: Sales Invoices & Quick POS (T-020..T-023)"]
    M7["Milestone 7: Moroccan A4 Designer & Preview (T-024..T-027)"]
    M8["Milestone 8: Analytics Dashboard & QA (T-028..T-031)"]

    M1 --> M3
    M2 --> M3
    M1 --> M4
    M2 --> M4
    M3 --> M4
    M2 --> M5
    M3 --> M5
    M4 --> M6
    M2 --> M6
    M3 --> M6
    M6 --> M7
    M2 --> M7
    M4 --> M8
    M5 --> M8
    M6 --> M8
    M7 --> M8
```

---

## 2. Detailed Task-Level Critical Path

```mermaid
flowchart LR
    T001["T-001 Tokens"] --> T002["T-002 Fonts/Icons"] --> T003["T-003 Shared Views"]
    T005["T-005 Models"] --> T006["T-006 DB v7"] --> T007["T-007 Queries/DAOs"]
    T004["T-004 StoreProfile"] --> T010["T-010 Drawer S-11"]
    T006 --> T008["T-008 Backup v7"]
    T001 --> T009["T-009 5-Tab Nav"]
    T009 --> T010 --> T011["T-011 Fragments + MoreHub"]
    T007 --> T011

    T011 --> T013["T-013 Products S-02"]
    T012["T-012 Barcode"] --> T013
    T012 --> T014["T-014 Add/Edit Prod S-03"]
    T014 --> T015["T-015 Prod Details S-04"]

    T011 --> T016["T-016 Suppliers S-05"]
    T016 --> T018["T-018 Supplier Details S-07"]
    T007 --> T017["T-017 Add Supplier S-06"]
    T018 --> T019["T-019 Payment S-08"]

    T011 --> T021["T-021 Sales List S-09"]
    T020["T-020 PDF/Print Helper"] --> T021
    T012 --> T022["T-022 Create Invoice S-10"]
    T021 --> T022 --> T023["T-023 Invoice Detail S-12"]

    T004 --> T024["T-024 Invoice Settings"] --> T026["T-026 A4 Designer S-13"]
    T007 --> T025["T-025 Saved Templates"]
    T026 --> T027["T-027 A4 Preview S-14"]
    T020 --> T027

    T001 --> T028["T-028 Spline Chart"] --> T029["T-029 Dashboard S-01"]
    T007 --> T029
    T029 --> T030["T-030 Notifications"]
    T023 --> T031["T-031 Full QA"]
    T027 --> T031
    T030 --> T031
```

---

## 3. Parallelization Opportunities

Once **Milestone 1 (`T-001`–`T-003`)**, **Milestone 2 (`T-004`–`T-007`)**, and **Milestone 3 (`T-009`–`T-011`)** are complete, the following tracks can proceed **independently in parallel**:

- **Track A (Products):** `T-012` → `T-013` → `T-014` → `T-015`
- **Track B (Suppliers):** `T-016` + `T-017` → `T-018` → `T-019`
- **Track C (Sales & Documents):** `T-020` → `T-021` → `T-022` → `T-023` (and `T-024` / `T-025` early)
- **Track D (Backup Continuity):** `T-008` (any time after `T-007`)
- **Track E (Chart Component):** `T-028` (any time after `T-001`)

---

## 4. Blocking Order Summary

| Blocker Task | Why It Must Finish First | Unlocks |
|---|---|---|
| `T-001` – `T-003` | Design System tokens, fonts, icons, shared cards | Every redesigned screen & custom chart |
| `T-004` | Store profile & invoice serial numbering | Drawer (`S-11`), Dashboard (`S-01`), Invoices (`S-10`, `S-12`, `S-13`, `S-14`) |
| `T-005` – `T-007` | DB v7 schema, POJOs, and query methods | Backup v7, Products, Suppliers, Sales, Templates, Analytics |
| `T-009` – `T-011` | 5-tab navigation shell & Fragment decomposition | All main tabs (`S-01`, `S-02`, `S-05`, `S-09`, More Hub) |
| `T-012` | Shared Barcode Scanner Activity | `S-02` search, `S-03` product barcode, `S-10` quick add |
| `T-020` | Shared `PdfDocument` / `PrintManager` / Share helper | `S-09` print, `S-12` PDF/share, `S-14` A4 PDF/print/share |
