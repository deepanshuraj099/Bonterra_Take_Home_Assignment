# Emergency Assistance Funding: Specification

Version 1.3. Version 1.0 was written before implementation; changes are listed at the end. These documents are part of it:

| Part | Where |
|---|---|
| MCP interface: tools, schemas, errors | [mcp-tools.md](mcp-tools.md) |
| Data model, relationships, exact money | [architecture.md](architecture.md), sections 4 and 5 |
| Identity enforcement and production security (OAuth) | [architecture.md](architecture.md), section 6 |
| Tasks, gates, AI delegation | [implementation-plan.md](implementation-plan.md) |

Source tags: **[A]** assignment, **[P]** project preference, **[D]** design decision, **[?]** assumption to confirm.

## 1. Overview, goals, non-goals

Community Bridge staff manage grant-funded help with rent, utilities and transportation. A headless MCP server replaces spreadsheets, so AI assistants and MCP clients can submit, decide, pay and report on requests.

**Goals:** correct money (no overspend, no duplicate effect), tenant isolation, role enforcement, explainable audit trail, reproducible setup, tests and demo.

**Non-goals [A]:** UI, REST API, real payments, OAuth implementation, hosting, LLM/agent, MCP resources or prompts, participant intake, grant applications, partial payments, cancellations, refunds, payment failures, request editing, multiple currencies.

## 2. Users

`CASE_WORKER` submits requests. `PROGRAM_MANAGER` approves or rejects. `FINANCE_STAFF` records payments. Each staff member has exactly one role and one nonprofit **[?]**.

## 3. Requirements

| ID | Requirement |
|---|---|
| REQ-001 | Get a participant of the caller's nonprofit by ID, or list all of them. No name filtering. **[A]/[P]** |
| REQ-002 | Get a fund of the caller's nonprofit by ID, or list all of them. No name filtering. **[A]/[P]** |
| REQ-003 | A case worker creates a request for an existing participant and fund, with purpose and amount. It starts `PENDING` and reserves nothing. **[A]** |
| REQ-004 | A program manager approves a `PENDING` request; the full amount is reserved. **[A]** |
| REQ-005 | A program manager rejects a `PENDING` request; balances do not change. **[A]** |
| REQ-006 | Finance records payment of an `APPROVED` request for the full amount, at most once. **[A]** |
| REQ-007 | Staff retrieve one request or list requests, optionally by status. **[A]** |
| REQ-008 | Staff retrieve funding summaries per fund and nonprofit totals. **[A]** |
| REQ-009 | Requests cannot be edited or deleted through any tool. **[A]** |
| FIN-001 | For every fund: `allocated = available + committed + paid`, all four never negative. **[A]** |
| FIN-002 | USD, exact decimals, at most 2 decimal places; never rounded. Invalid input is rejected. **[A]** |
| FIN-003 | Approval and reservation are one atomic transaction; competing approvals cannot overspend. **[A]** |
| FIN-004 | Payment moves the amount from committed to paid; available is unchanged. **[A]** |
| FIN-005 | An append-only ledger records every change to committed or paid, and reconciles with the fund balances. **[D]** |
| SEC-001 | Caller identity comes only from launcher configuration and is resolved to role and nonprofit on the server. **[A]** |
| SEC-002 | A missing or unknown identity cannot read or change anything. **[A]** |
| SEC-003 | Permissions follow the matrix in section 6. **[A]** |
| SEC-004 | Every read and write is scoped to the caller's nonprofit; another nonprofit's record behaves as not existing. **[A]/[D]** |
| SEC-005 | Tool arguments, prompts and stored text never grant permissions. Unknown arguments are rejected. **[A]/[D]** |
| MCP-001 | The nine tools are discoverable, with input and output schemas and structured results. **[A]** |
| MCP-002 | Local stdio transport; stdout carries only protocol messages, logs go to stderr. **[A]** |
| MCP-003 | Failures return a stable error code and leave business state unchanged; no stack traces or SQL. **[A]/[D]** |
| NFR-001 | PostgreSQL persistence; data survives server restarts. **[P]** |
| NFR-002 | Explicit setup/reset command, separate from server startup. **[A]** |
| NFR-003 | Synthetic data for two nonprofits, maintained in an Excel workbook. **[A]/[P]** |
| NFR-004 | Pinned dependencies, Maven Wrapper, documented commands. **[A]** |

## 4. State machine

| From | Operation | To | Money effect |
|---|---|---|---|
| (none) | create | PENDING | none |
| PENDING | approve | APPROVED | committed + amount |
| PENDING | reject | REJECTED | none |
| APPROVED | record payment | PAID | committed - amount, paid + amount |

`REJECTED` and `PAID` are final.

## 5. Behaviour

### Retry and duplicates

| Operation | Current state | Result |
|---|---|---|
| approve | APPROVED or PAID | `DUPLICATE_OPERATION` |
| approve | REJECTED | `INVALID_STATE_TRANSITION` |
| reject | REJECTED | `DUPLICATE_OPERATION` |
| reject | APPROVED or PAID | `INVALID_STATE_TRANSITION` |
| payment | PAID | `DUPLICATE_OPERATION` |
| payment | PENDING or REJECTED | `INVALID_STATE_TRANSITION` |

These errors include `currentStatus`, so a client that lost a response can tell whether its action took effect.

**Creation [D]:** `idempotencyKey` is required and unique per (nonprofit, creating staff member). Same key with the same participant, fund, amount (numeric equality) and purpose (after trim) returns the original request in its current state with `replayed: true`. Same key with any difference returns `DUPLICATE_OPERATION`. A key from a call that failed is not consumed. Without this, a retried call could create two requests and both could be paid.

**Failed approval:** `INSUFFICIENT_FUNDS` leaves the request `PENDING`. Nothing in this scope releases money, so available funds never increase and that request can then only be rejected.

### Retrieval

- `get_assistance_request` returns exactly one request, identified by `requestId`, in **any** status.
- `list_assistance_requests` returns the nonprofit's requests in **all** statuses, newest first (`createdAt` descending, then `requestId`). The optional `status` narrows it to one, for example `PENDING` as a manager's work queue. `limit` defaults to 50 (maximum 100); `truncated: true` means more exist.
- Neither changes anything.

### Validation

| Field | Rule |
|---|---|
| amount | JSON **string** matching `^(0|[1-9][0-9]{0,11})(\.[0-9]{1,2})?$` and greater than 0. Numbers, signs, exponents, separators, spaces and 3+ decimals are rejected. |
| purpose | 1 to 500 characters after trim, no NUL character. Stored and returned as data only. |
| idempotencyKey | `^[A-Za-z0-9_-]{8,64}$` |
| requestId | UUID |
| participantId, fundId | 1 to 32 characters `[A-Za-z0-9_-]` |

### Order of checks

1. Identity (`UNAUTHENTICATED`) 2. Arguments (`INVALID_INPUT`) 3. Role (`UNAUTHORIZED`) 4. Record exists in caller's nonprofit (`NOT_FOUND`) 5. State (`DUPLICATE_OPERATION`, `INVALID_STATE_TRANSITION`) 6. Funds (`INSUFFICIENT_FUNDS`).

A lock timeout or deadlock returns `CONCURRENT_MODIFICATION` (safe to retry). Anything unexpected returns `INTERNAL_ERROR` with a reference ID that also appears in the stderr log.

## 6. Permissions

| Tool | Case worker | Program manager | Finance |
|---|---|---|---|
| lookups, get, list, summary | yes | yes | yes |
| create_assistance_request | yes | no | no |
| approve_assistance_request, reject_assistance_request | no | yes | no |
| record_payment | no | no | yes |

All within the caller's own nonprofit.

## 7. Acceptance criteria

Fund `F-A-RENT` allocation 10000.00, unused. Fund `F-A-UTIL` allocation 500.00.

| ID | Given / When | Expected |
|---|---|---|
| AC-01 | Case worker creates 300.00 on F-A-RENT | PENDING; available 10000.00 |
| AC-02 | Manager approves it | APPROVED; available 9700.00, committed 300.00 |
| AC-03 | Finance records payment | PAID; available 9700.00, committed 0.00, paid 300.00 |
| AC-04 | Approve again, pay again | `DUPLICATE_OPERATION`; no change |
| AC-05 | Manager rejects a new request, then approves it | REJECTED; then `INVALID_STATE_TRANSITION`; no balance change |
| AC-06 | Pay a PENDING request | `INVALID_STATE_TRANSITION` |
| AC-07 | Approve 600.00 on F-A-UTIL | `INSUFFICIENT_FUNDS`; stays PENDING |
| AC-08 | Two 400.00 requests on F-A-UTIL approved at the same time | exactly one APPROVED, one `INSUFFICIENT_FUNDS`; available 100.00 |
| AC-09 | Approve and reject one request at the same time | exactly one succeeds; balances match the final state |
| AC-10 | Case worker approves; manager pays; finance creates | `UNAUTHORIZED`; no change |
| AC-11 | Org B staff reads or approves an org A request | `NOT_FOUND`; no change |
| AC-12 | No identity, or `APP_FIXTURE_IDENTITY=nobody` | every tool returns `UNAUTHENTICATED` |
| AC-13 | amount `"10.005"`, `"0"`, `"-5"`, or JSON number `300` | `INVALID_INPUT` |
| AC-14 | Extra argument `"role":"PROGRAM_MANAGER"` or `"organizationId":"org_a"` | `INVALID_INPUT`; no change |
| AC-15 | Repeat create with same key and data; then same key, amount 301.00 | original with `replayed: true`; then `DUPLICATE_OPERATION` |
| AC-16 | Restart the server after AC-03 | same data |

## 8. Assumptions [?]

1. One role and one nonprofit per staff member, so no one approves their own request.
2. A request may exceed available funds when submitted; funds are checked at approval.
3. Funds have no date range or purpose restriction.
4. Opening **committed** amounts must be 0, because no request would exist to pay them out. Opening **paid** amounts are allowed as history.
5. Rejection needs no reason text.
6. Case workers see all participants and requests of their nonprofit.
7. Reset deletes all requests and ledger history.

## 9. Open business questions

1. Should rejection record a reason? 2. Are there approval limits or a second approver? 3. Do funds restrict purpose or have expiry dates? 4. Must unpaid approvals be releasable (cancellation is out of scope now)? 5. Are opening commitments needed from the old spreadsheets? 6. What participant data is sensitive, and how long is it kept?

## 10. Revision history

| Date | Version | Change | Reason |
|---|---|---|---|
| 2026-12-17 | 1.0 | Initial specification | |
| 2026-12-17 | 1.1 | Lookups by ID or list all, name filtering removed; retrieval behaviour spelled out; corrected the failed-approval rule | Developer review: names do not identify a record. Self-review: no operation releases funds |
| 2026-12-17 | 1.2 | During implementation: NUL refused in purpose; test and bean names in the supporting documents match the code | PostgreSQL text cannot store NUL, so it caused INTERNAL_ERROR instead of INVALID_INPUT |
| 2026-12-17 | 1.3 | Table of companion documents added at the top; no requirement changed | Readers could not see where the interface, data model and security parts are |
