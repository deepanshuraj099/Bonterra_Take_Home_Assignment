# Testing Strategy

Scenarios: [test-cases.md](test-cases.md). Latest results: [README](../README.md#results-2026-12-17-windows-11).

## Approach

JUnit 5 against a **real PostgreSQL** (Testcontainers `postgres:17.9-alpine`), at three levels:

| Level | What it proves | Speed |
|---|---|---|
| Unit (`*Test`) | money parsing, state rules, argument validation | seconds, no Docker |
| Integration (`*IT`) | roles, tenant isolation, transactions, constraints, concurrency, seeding | most scenarios |
| One MCP end-to-end (`McpEndToEndIT`) | real stdio processes, discovery, the workflow; also the demo | a few server starts |

Minimal effort comes from: one shared database container and Spring context for all integration tests; parameterized tests for matrices (roles, states, invalid inputs); shared helpers for seeding and `assertReconciled()`; no mocks where the real database is the thing under test.

## Alternatives considered

| Alternative | Why not |
|---|---|
| Manual calls from an MCP client | Not repeatable, no report, cannot force concurrency |
| Shell script piping JSON-RPC into the jar | Little code, but brittle assertions and poor failure messages |
| Unit tests with mocks only | Fast, but cannot prove locks, constraints or rollback |
| H2 in-memory database | Locking and SQL differ from PostgreSQL |
| Cucumber / BDD | Readable, but step definitions cost time we do not have |

## Flow

```mermaid
flowchart TD
  A[mvnw clean verify] --> B[compile]
  B --> C[unit tests, Surefire]
  C --> D[package jar]
  D --> E[start one PostgreSQL container]
  E --> F[integration tests: setup, act, assert result and database]
  F --> G{data changed?}
  G -->|yes| H[assertReconciled]
  G -->|no| I[assert tables unchanged]
  D --> J[MCP end-to-end: jar processes over stdio]
  C --> R[TestReportListener appends one row per scenario]
  H --> R
  I --> R
  J --> R
  R --> S[target/test-report.md]
```

## Run everything and get the report

```powershell
.\mvnw.cmd clean verify "-Dmaven.test.failure.ignore=true"
```

The property lets later tests run after a failure, so the report is complete. **The build then says SUCCESS even with failures: read the report.** Without the property the build fails normally.

`target/test-report.md` has one row per executed scenario: class, scenario name (`@DisplayName`, starting with its TC ID), status `PASSED`, `FAILED` or `SKIPPED`, and milliseconds. A scenario in the catalog but absent from the report was **not run**.

`TestReportListener` (in `src/test/java/com/communitybridge/support`) implements JUnit's `TestExecutionListener`, is registered in `src/test/resources/META-INF/services/org.junit.platform.launcher.TestExecutionListener`, and appends to the file from both the Surefire and Failsafe runs. It records failed containers too, so a database that never started is visible. It needs the `junit-platform-launcher` test dependency (version from the Boot parent).

**Time budget:** a full run takes about 2 minutes after the first download of dependencies and the image (measured on the development machine). About half of it is starting server processes in the end-to-end test.

## Test classes

| ID | Class | Covers |
|---|---|---|
| TEST-001 | `MoneyTest` | parsing and formatting |
| TEST-002 | `RequestStatusTest` | every state × operation pair |
| TEST-004 | `ToolArgumentsTest` | required, types, patterns, unknown arguments |
| TEST-101 | `SchemaIT` | migration and each constraint |
| TEST-102 | `SeedImportIT` | load, repeat reset, rejected workbook |
| TEST-103 | `SecurityIT` | identity, role matrix, tenant isolation |
| TEST-104 | `WorkflowIT` | lookups, money, state, idempotency, rollback |
| TEST-105 | `ConcurrencyIT` | competing operations |
| TEST-201 | `McpEndToEndIT` | MCP over stdio, demonstration |

Three planned unit test classes (fund arithmetic, identity resolution, workbook rules) were not written: `WorkflowIT`, `SecurityIT` and `SeedImportIT` cover the same rules on the real database.

`assertReconciled()`: for each fund, `committed = ΣRESERVATION − ΣPAYMENT`, `paid = ΣOPENING_PAID + ΣPAYMENT`, `committed + paid <= allocated`.

## Proving the concurrency protection

Firing two threads can pass by luck, so force the overlap:

1. The test's own JDBC connection locks the `F-A-UTIL` row (`SELECT ... FOR UPDATE`).
2. Start both approvals on separate threads, each with its own security context.
3. Wait until `pg_stat_activity` shows two backends with `wait_event_type = 'Lock'`.
4. Release the lock. Assert one success, one `INSUFFICIENT_FUNDS`, available 100.00, one RESERVATION row.

For approve against reject, lock the request row instead. Also run the unforced race 20 times.

**Check that the test can fail:** temporarily remove the balance condition from the reserve update and run TEST-105. It must fail (the loser hits the `CHECK` and returns `INTERNAL_ERROR` instead of `INSUFFICIENT_FUNDS`). Then remove `@Lock` from the request query instead; the same-request races must fail. Both were done on throwaway copies, plus the role check and the nonprofit filter; results are in the [README](../README.md#competing-approvals).

## MCP end-to-end

`McpSyncClient` over `StdioClientTransport`; no service is called directly. Each process runs `java -jar target/community-bridge.jar` with the same `DB_*` values and its own `APP_FIXTURE_IDENTITY`: run `setup`, list the tools, case worker creates, manager approves, finance pays, read the request and summary, restart a server and read again. The test prints each call and result, so `./mvnw verify -Dit.test=McpEndToEndIT` is the demonstration.

Requirement-to-test mapping: [traceability.md](traceability.md).
