# Manual Test Cases

Step-by-step checks of the scenarios named in the assignment, run through a real MCP client. Expected results come from [the specification](../docs/specification.md); if a run differs, first decide whether the code or this page is wrong.

## Scenario files and source coverage

| File | What the assignment asks | Automated counterpart |
|---|---|---|
| [01-request-lifecycle-and-funding.md](01-request-lifecycle-and-funding.md) | State transitions and funding calculations | TC-STA, TC-FIN |
| [02-insufficient-funding.md](02-insufficient-funding.md) | Insufficient funding | TC-FIN-05, 06 |
| [03-repeated-approvals-and-payment-retries.md](03-repeated-approvals-and-payment-retries.md) | Repeated approvals and payment retries | TC-IDM |
| [04-role-restrictions.md](04-role-restrictions.md) | Role restrictions | TC-SEC |
| [05-cross-nonprofit-access.md](05-cross-nonprofit-access.md) | Cross-nonprofit access | TC-TEN |
| [06-missing-identity.md](06-missing-identity.md) | Missing identity | TC-SEC-01, 02 |
| [07-invalid-inputs.md](07-invalid-inputs.md) | Invalid inputs | TC-VAL |
| [08-competing-approvals.md](08-competing-approvals.md) | Competing approvals | TC-CON |
| [09-mcp-discovery-and-demo.md](09-mcp-discovery-and-demo.md) | Tool discovery and client demonstration | TC-MCP, TC-LKP, TC-LST |
| [10-persistence-and-reset.md](10-persistence-and-reset.md) | Persistent storage, seed data, separate reset | TC-DAT |

## One-time preparation

Complete [SETUP.md](../SETUP.md) through "Load the data". Node.js is needed for the test client.

Open PowerShell **in the project folder** and define three helpers. Do this again in every new window.

```powershell
function Invoke-Mcp { npx.cmd -y "@modelcontextprotocol/inspector@2.19.0" --cli --config manual-test-cases/inspector.json --server @args }
```

```powershell
function Reset-Data { java -jar target/community-bridge.jar --spring.profiles.active=setup }
```

```powershell
function Invoke-Sql { docker compose exec -T db psql -U cb_app -d community_bridge -c "$args" }
```

Check the client can reach the server. Expect nine tools:

```powershell
Invoke-Mcp cw_org_a --method tools/list
```

## How a step works

`Invoke-Mcp <identity> --method tools/call --tool-name <tool> --tool-arg key=value`

- The identity is an entry in [inspector.json](inspector.json). Each call starts a new server process with that identity, runs one tool, and stops.
- **Success:** `isError` is false or absent, and `structuredContent` holds the result.
- **Failure:** `isError` is true and the text is `{"error":{"code":...}}`. Judge by the code, not by the client's exit code.
- Quote every `--tool-arg` value that has spaces or commas.
- Copy a `requestId` from a result into a variable, for example `$r1 = "paste-the-id-here"`.

Idempotency keys (8 to 64 letters, digits, `_` or `-`) must be new for each new request. Every scenario starts with `Reset-Data`, so keys can be reused between scenarios.

## Result record

**Run by the AI agent, 2026-12-17.** All ten scenarios passed: 148 checks, commit `14dd676`, on a clean clone, through MCP Inspector 2.19.0. A script ran the calls on these pages and compared each result. Differences from the pages: in scenario 08 a SQL script held the row and released it once two callers were waiting, instead of a person in `psql`; in scenario 10 the broken workbook was made by a script, outside the project folder.

**Run by a person** (fill in by hand; not done yet):

| Scenario | Date | Tester | Result (Pass/Fail) | Notes |
|---|---|---|---|---|
| 01 | | | | |
| 02 | | | | |
| 03 | | | | |
| 04 | | | | |
| 05 | | | | |
| 06 | | | | |
| 07 | | | | |
| 08 | | | | |
| 09 | | | | |
| 10 | | | | |
