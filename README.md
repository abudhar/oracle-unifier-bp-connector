# Oracle Unifier BP Connector

> Enterprise **Oracle Primavera Unifier** Business Process (BP) integration connector — **Java 21**, **Spring Boot 3.4**, **Idempotent BP Creation**, **CSV Batch Ingestion with Error Reports**, and **Camunda / BPMN Service-Task Hooks**.

[![CI](https://github.com/abudhar/oracle-unifier-bp-connector/actions/workflows/ci.yml/badge.svg)](https://github.com/abudhar/oracle-unifier-bp-connector/actions/workflows/ci.yml)

## Architecture

```mermaid
flowchart LR
    CSV["CSV / Excel Batch Upload"] --> Svc["UnifierIntegrationService<br/>(SHA-256 Dedupe + Retry)"]
    BPMN["Camunda / BPMN<br/>Service Task"] --> Svc
    REST["REST Clients"] --> Svc
    Svc --> Port["UnifierClient Port"]
    Port --> Adapter["InMemoryUnifierAdapter<br/>(Swap w/ Unifier REST WS v1)"]
    Svc --> Report["BatchReport<br/>(Succeeded / Skipped / Row Errors)"]
```

## Key Features
- **BP Record & Line-Item Models:** Mirrors Unifier Business Process headers, custom fields (`customFields`), line items, and automatic line-total rollups.
- **Idempotency & Deduplication:** Prevents duplicate cost/invoice BP records on API retries or re-uploaded CSV batches (`SHA-256` row hashing).
- **Partial-Error Batch Ingestion:** Invalid rows (missing columns, negative quantities/costs) are isolated in `BatchReport.errors` without aborting valid rows.
- **BPMN / Camunda Sync Hook:** `POST /api/v1/unifier/bpmn/sync` enables BPMN workflows to create and transition Unifier BP records idempotently using `processInstanceId`.
- **OpenAPI / Swagger UI:** `/swagger-ui.html` · **Actuator Health:** `/actuator/health`.

## Quick Start
```bash
mvn -B verify
mvn spring-boot:run
```

## Author
**Mohammed Abudhar Ghifari** — [Portfolio](https://abudhar.github.io/resume/) · [LinkedIn](https://www.linkedin.com/in/abudhar-ghifari)
