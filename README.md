# Community Bridge: Emergency Assistance Funding

A headless MCP server for nonprofit assistance requests: submit, approve or reject, record a simulated payment, and see what is committed, paid and available. Java 21, Spring Boot, Spring AI MCP (stdio), PostgreSQL.

**Read these three first:** this page, the [specification](docs/specification.md), and the [implementation plan](docs/implementation-plan.md). Everything else is reference.

| Looking for | File |
|---|---|
| Tool schemas and errors | [docs/mcp-tools.md](docs/mcp-tools.md) |
| Design, database, transactions, production OAuth | [docs/architecture.md](docs/architecture.md) |
| Requirement → code → test | [docs/traceability.md](docs/traceability.md) |
| Testing approach and all scenarios | [docs/testing-strategy.md](docs/testing-strategy.md), [docs/test-cases.md](docs/test-cases.md) |
| Seed workbook | [docs/data-model-and-seeding.md](docs/data-model-and-seeding.md) |
| How AI was used, time spent | [docs/ai-log.md](docs/ai-log.md) |
| Manual scenarios with a real MCP client | [manual-test-cases/](manual-test-cases/README.md) |

## Run it

Needs JDK 21 and Docker. Full Windows guide: [SETUP.md](SETUP.md). On macOS or Linux use `./mvnw`.

```powershell
docker compose up -d --wait
```

```powershell
.\mvnw.cmd clean package -DskipTests
```

Load the synthetic data. This is also the **reset**: it deletes all requests. Normal startup never does.

```powershell
java -jar target/community-bridge.jar --spring.profiles.active=setup
```

An MCP client starts the server itself. Ready-made client configuration, one entry per identity: [manual-test-cases/inspector.json](manual-test-cases/inspector.json). The identity comes only from `APP_FIXTURE_IDENTITY` in that configuration, never from a tool argument.

## Test and demonstrate

Everything, about 2 minutes once dependencies are downloaded. Needs Docker, not the database above. Writes one row per scenario to `target/test-report.md`:

```powershell
.\mvnw.cmd clean verify
```

Only the demonstration: discover tools, create, approve, pay and read the summary, with a separate server process per identity. Look for the `DEMO` lines:

```powershell
.\mvnw.cmd verify "-Dit.test=McpEndToEndIT"
```

## Competing approvals

**How it works.** Approval is one transaction:

1. Lock the request row, then check that it is still `PENDING`. This settles approve against reject, and double approval or payment.
2. Reserve with a single conditional update: add to `committed` only if `allocated - committed - paid >= amount`. If another approval holds the fund row, PostgreSQL waits and then checks the condition again on the new balance, so the second approval cannot use money that is gone.
3. Write the ledger row and commit. Any failure undoes everything.

Database constraints are a second line of defence.

**How it was verified.** Starting two threads can pass by luck, so `ConcurrencyIT` holds the row itself, waits until PostgreSQL reports both callers blocked, then releases it. With 500.00 available and two 400.00 requests: one `APPROVED`, one `INSUFFICIENT_FUNDS`, 100.00 left.

The tests were also run against deliberately broken copies of the code, to prove that they can fail:

| Protection removed | Result |
|---|---|
| Balance condition in the reserve update | 21 of 35 concurrency scenarios fail |
| Lock on the request row | 3 fail: approve against reject, double approval, double payment |
| Role check on approve | 2 role scenarios fail |
| Nonprofit filter on the request lock | 1 isolation scenario fails |

In the first two cases the database constraints still stopped the overspend and the duplicate; the caller got `INTERNAL_ERROR` instead of a clear answer.

## Results (2026-12-17, Windows 11)

| Check | Result |
|---|---|
| `mvnw clean verify` | 203 of 203 passed (46 unit, 157 integration and end-to-end), none skipped, 2 min 9 s |
| Clean clone, following SETUP.md | database, build, setup and tool discovery worked |
| Manual scenarios 01 to 10 through MCP Inspector | 148 of 148 checks passed, run by the AI agent with a script; not yet repeated by a person |
| Not checked | macOS or Linux; installing the tools on an empty machine; MCP clients other than the SDK client and Inspector |

## Known limitations

- **Approved money cannot be released.** Cancellation is out of scope, so a wrong approval keeps money committed.
- The client chooses the idempotency key. A client that uses a new key on retry creates a second `PENDING` request; it reserves nothing and can be rejected.
- Whoever edits the launch configuration chooses the identity. That suits local fixtures, not production. The [OAuth design](docs/architecture.md#6-security) is described, not built.
- Spring Boot 3.5 no longer receives free updates (since 2026-06-30). It is the line this Spring AI version supports; the upgrade path is Boot 4 with Spring AI 2.
- Each call through the Inspector starts a new Java process, so it takes about 8 seconds. A normal client keeps the process open.

## Next priorities

1. Releasing approved money (cancellation), once the business defines the rules.
2. Streamable HTTP with OAuth.
3. Audit view over the ledger, and a warning for likely duplicate requests.

More in [docs/extras](docs/extras/TODO.md). Time spent: [docs/ai-log.md](docs/ai-log.md).
