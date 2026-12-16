# Test Case Catalog

Use `"<ID> <Scenario>"` as each `@DisplayName` (or parameterized `name`), so report rows match this list. **P1** must pass before submission; **P2** is the first thing cut if time runs out. Status is filled by the generated report, never by hand.

## Money and input validation (`MoneyTest`, `ToolArgumentsTest`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-VAL-01 | Valid amounts: 300, 300.5, 300.00, 0.01, 999999999999.99 | accepted, two-decimal output | 1 |
| TC-VAL-02 | Zero and negative amounts | INVALID_INPUT | 1 |
| TC-VAL-03 | Three or more decimals: 10.005, 300.000 | INVALID_INPUT, never rounded | 1 |
| TC-VAL-04 | Malformed text: 1e3, 1,000, $300, spaces, empty, .5, 5., 007 | INVALID_INPUT | 1 |
| TC-VAL-05 | Amount sent as a JSON number | INVALID_INPUT | 1 |
| TC-VAL-06 | Amount above the maximum | INVALID_INPUT | 2 |
| TC-VAL-07 | Each required argument missing | INVALID_INPUT naming the field | 1 |
| TC-VAL-08 | Unknown arguments: role, organizationId, createdBy | INVALID_INPUT | 1 |
| TC-VAL-09 | Purpose blank or 501 characters; 500 accepted | INVALID_INPUT / accepted | 1 |
| TC-VAL-10 | Bad idempotency key: too short, too long, bad characters | INVALID_INPUT | 2 |
| TC-VAL-11 | Bad requestId, participantId or fundId format | INVALID_INPUT | 2 |
| TC-VAL-12 | Unknown status; limit 0, 101 or not a whole number | INVALID_INPUT | 2 |
| TC-VAL-13 | Purpose containing a NUL character | INVALID_INPUT | 2 |

## Identity, roles, tenants (`SecurityIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-SEC-01 | Missing or blank identity, on all nine tools | UNAUTHENTICATED | 1 |
| TC-SEC-02 | Unknown identity | UNAUTHENTICATED | 1 |
| TC-SEC-03 | Every role against every tool (3 × 9) | matches the permission matrix | 1 |
| TC-SEC-04 | Security context after a call, including a failed one | empty | 2 |
| TC-SEC-05 | Purpose text says to approve itself or change role | stored as text, stays PENDING | 1 |
| TC-TEN-01 | Org B gets an org A request | NOT_FOUND | 1 |
| TC-TEN-02 | Org B approves, rejects or pays an org A request | NOT_FOUND, no change | 1 |
| TC-TEN-03 | Create with another nonprofit's participant or fund | NOT_FOUND | 1 |
| TC-TEN-04 | Lists, lookups and summaries | only own records | 1 |
| TC-TEN-05 | Same idempotency key used in both nonprofits | two independent requests | 2 |

## Lookups and retrieval (`WorkflowIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-LKP-01 | Participant lookup without ID | all own participants, ordered by ID | 1 |
| TC-LKP-02 | Participant and fund lookup by ID | exactly one | 1 |
| TC-LKP-03 | Unknown or other-org ID | NOT_FOUND | 1 |
| TC-LKP-04 | Fund lookup without ID | all own funds with balances | 1 |
| TC-GET-01 | Get a request in each of the four statuses | returned with that status | 1 |
| TC-LST-01 | List without status filter | all statuses, newest first | 1 |
| TC-LST-02 | List by each status | only that status | 1 |
| TC-LST-03 | List beyond the limit | limit applied, truncated true | 2 |
| TC-LST-04 | List with no matches | empty, truncated false | 2 |

## State and money (`RequestStatusTest`, `WorkflowIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-STA-01 | Four states × approve, reject, pay (12 cases) | per the state and duplicate tables | 1 |
| TC-FIN-01 | Create a request | PENDING, no balance change | 1 |
| TC-FIN-02 | Approve 300.00 of 10000.00 | available 9700.00, committed 300.00 | 1 |
| TC-FIN-03 | Reject a pending request | no balance change | 1 |
| TC-FIN-04 | Pay the approved request | paid 300.00, committed 0.00, available 9700.00 | 1 |
| TC-FIN-05 | Approve exactly the available balance | succeeds, available 0.00 | 1 |
| TC-FIN-06 | Approve one cent more than available | INSUFFICIENT_FUNDS, stays PENDING | 1 |
| TC-FIN-07 | Many cent amounts such as 0.10 + 0.20 | exact totals | 2 |
| TC-FIN-08 | Summary with opening paid; totals | totals equal the sum of funds | 1 |
| TC-FIN-09 | Ledger insert fails during approval | everything rolled back | 2 |
| TC-FIN-10 | Pay when the reservation is missing (corrupted data) | INTERNAL_ERROR with reference ID, no change | 2 |

## Idempotency (`WorkflowIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-IDM-01 | Repeat create, same key and data | same requestId, replayed true, one row | 1 |
| TC-IDM-02 | Repeat with 300 instead of 300.00 | treated as the same | 2 |
| TC-IDM-03 | Same key, different participant, fund, amount or purpose | DUPLICATE_OPERATION | 1 |
| TC-IDM-04 | Replay after approval | original request shown as APPROVED | 2 |
| TC-IDM-05 | Failed create, then valid create with the same key | succeeds | 2 |
| TC-IDM-06 | Approve twice | DUPLICATE_OPERATION, one reservation | 1 |
| TC-IDM-07 | Reject twice | DUPLICATE_OPERATION | 1 |
| TC-IDM-08 | Pay twice | DUPLICATE_OPERATION, one payment | 1 |

## Concurrency (`ConcurrencyIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-CON-01 | Two 400.00 approvals on a 500.00 fund | one succeeds, one INSUFFICIENT_FUNDS | 1 |
| TC-CON-02 | Approve and reject the same request | exactly one succeeds | 1 |
| TC-CON-03 | Approve the same request twice at once | one reservation | 1 |
| TC-CON-04 | Pay the same request twice at once | one payment | 1 |
| TC-CON-05 | Two creates with the same key at once | one row, same requestId | 2 |
| TC-CON-06 | Row held longer than the lock timeout | CONCURRENT_MODIFICATION, no change | 2 |
| TC-CON-07 | TC-CON-01 without forcing the overlap, 20 runs | same result every time | 2 |

## Data and seeding (`SchemaIT`, `SeedImportIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-DAT-01 | Setup loads the fixtures | expected counts for both nonprofits | 1 |
| TC-DAT-02 | Setup run twice | identical data | 1 |
| TC-DAT-03 | Invalid workbook: duplicate ID, numeric cell, unknown org, missing role, non-zero committed, missing column | all errors reported, data unchanged | 1 |
| TC-DAT-04 | Bad SQL: negative, overspent, cross-org link, duplicate ledger row, 10.005 | rejected by the database | 1 |
| TC-DAT-05 | Server restart | data still there, nothing reset | 1 |
| TC-DAT-06 | Workbook file missing | reported, data unchanged | 2 |

## MCP protocol (`McpEndToEndIT`)

| ID | Scenario | Expected | P |
|---|---|---|---|
| TC-MCP-01 | Initialize and list tools | exactly nine, each with input and output schema | 1 |
| TC-MCP-02 | Create, approve, pay, read back with three identities | final balances as in TC-FIN-04 | 1 |
| TC-MCP-03 | A failing call | isError with a code; no stack trace or SQL | 1 |
| TC-MCP-04 | Successful results of all nine tools | match their output schemas | 1 |
| TC-MCP-05 | Wrong role, other org and no identity over stdio | UNAUTHORIZED, NOT_FOUND, UNAUTHENTICATED | 1 |
