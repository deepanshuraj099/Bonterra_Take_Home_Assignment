# MCP Tool Contracts

Part of the [specification](specification.md). Each schema below is stored verbatim as `src/main/resources/mcp/<tool>.input.json` and `<tool>.output.json`. Tools are registered programmatically, as one bean holding a list of `SyncToolSpecification` (not `@McpTool`), so these files are the exact contract clients see.

## Result and error envelope

- **Success:** `isError: false`, `structuredContent` matching the output schema, plus the same JSON as one text block.
- **Failure:** `isError: true`, one text block containing the JSON below, **no** `structuredContent` (the output schema describes success only, and some clients validate any structured content against it).

```json
{"error": {"code": "INSUFFICIENT_FUNDS", "message": "Fund does not have enough available balance.", "details": {"availableAmount": "100.00", "requestedAmount": "400.00"}}}
```

| Code | Meaning | details |
|---|---|---|
| INVALID_INPUT | argument missing, malformed or unknown | `field` |
| UNAUTHENTICATED | identity missing or unknown | |
| UNAUTHORIZED | role not allowed | |
| NOT_FOUND | not in caller's nonprofit | `entity` |
| INSUFFICIENT_FUNDS | available < amount | `availableAmount`, `requestedAmount` |
| INVALID_STATE_TRANSITION | operation not allowed from this state | `currentStatus` |
| DUPLICATE_OPERATION | already done, or idempotency key reused with other data | `currentStatus` |
| CONCURRENT_MODIFICATION | lock timeout or deadlock; retry is safe | |
| INTERNAL_ERROR | unexpected | `referenceId` |

Mapping lives in one place (`ToolExecutor`): `AppException` keeps its code; `AccessDeniedException` → `UNAUTHORIZED`; `PessimisticLockingFailureException` → `CONCURRENT_MODIFICATION`; anything else → `INTERNAL_ERROR`, full detail logged to stderr only.

## Shared definitions

Include the needed entries under `$defs` in each output schema file.

```json
{
  "Money": {"type": "string", "pattern": "^[0-9]+\\.[0-9]{2}$"},
  "Status": {"type": "string", "enum": ["PENDING", "APPROVED", "REJECTED", "PAID"]},
  "Request": {
    "type": "object", "additionalProperties": false,
    "required": ["requestId", "participantId", "fundId", "purpose", "amount", "currency", "status", "createdBy", "createdAt"],
    "properties": {
      "requestId": {"type": "string", "format": "uuid"},
      "participantId": {"type": "string"}, "fundId": {"type": "string"}, "purpose": {"type": "string"},
      "amount": {"$ref": "#/$defs/Money"}, "currency": {"const": "USD"}, "status": {"$ref": "#/$defs/Status"},
      "createdBy": {"type": "string"}, "createdAt": {"type": "string", "format": "date-time"},
      "decidedBy": {"type": "string"}, "decidedAt": {"type": "string", "format": "date-time"},
      "paidBy": {"type": "string"}, "paidAt": {"type": "string", "format": "date-time"}
    }
  },
  "Fund": {
    "type": "object", "additionalProperties": false,
    "required": ["fundId", "name", "currency", "allocatedAmount", "committedAmount", "paidAmount", "availableAmount"],
    "properties": {
      "fundId": {"type": "string"}, "name": {"type": "string"}, "currency": {"const": "USD"},
      "allocatedAmount": {"$ref": "#/$defs/Money"}, "committedAmount": {"$ref": "#/$defs/Money"},
      "paidAmount": {"$ref": "#/$defs/Money"}, "availableAmount": {"$ref": "#/$defs/Money"}
    }
  }
}
```

Fields that have no value yet (for example `paidAt`) are omitted, never `null`.

## Tools

All inputs are objects with `"additionalProperties": false`. No input accepts a role, organization or staff ID. Every query filters by the caller's nonprofit.

In the inputs below: `ID` = `{"type":"string","pattern":"^[A-Za-z0-9_-]{1,32}$"}`, `UUID` = `{"type":"string","format":"uuid"}`. Expand them in the files.

Error codes for **every** tool: INVALID_INPUT, UNAUTHENTICATED, INTERNAL_ERROR. The "Errors" lines list the additional ones.

### 1. lookup_participant (read-only; all roles)

- **Description:** "Get one participant of your nonprofit by ID, or list them all when no ID is given."
- **Input:** `{"type":"object","additionalProperties":false,"properties":{"participantId":ID}}`
- **Behaviour:** no name filtering; names are not unique identifiers. The list is ordered by ID, at most 100, with `truncated: true` if more exist.
- **Output:** `{"type":"object","additionalProperties":false,"required":["participants","truncated"],"properties":{"participants":{"type":"array","items":{"type":"object","additionalProperties":false,"required":["participantId","name"],"properties":{"participantId":{"type":"string"},"name":{"type":"string"}}}},"truncated":{"type":"boolean"}}}`
- **Database:** select participant. **Errors:** NOT_FOUND (only when `participantId` is given and absent).

### 2. lookup_fund (read-only; all roles)

- **Description:** "Get one fund of your nonprofit by ID, or list them all when no ID is given, with current balances."
- **Input:** `{"type":"object","additionalProperties":false,"properties":{"fundId":ID}}`
- **Output:** `{"type":"object","additionalProperties":false,"required":["funds"],"properties":{"funds":{"type":"array","items":{"$ref":"#/$defs/Fund"}}}}`
- **Database:** select fund. **Errors:** NOT_FOUND (only for an absent `fundId`).

### 3. create_assistance_request (CASE_WORKER)

- **Description:** "Submit a new assistance request for an existing participant. It starts as PENDING and reserves no money. Amount is a USD string such as \"300.00\". Use a new idempotencyKey for each new request and reuse it only when retrying the same request."
- **Input:** `{"type":"object","additionalProperties":false,"required":["participantId","fundId","amount","purpose","idempotencyKey"],"properties":{"participantId":ID,"fundId":ID,"amount":{"type":"string","pattern":"^(0|[1-9][0-9]{0,11})(\\.[0-9]{1,2})?$"},"purpose":{"type":"string","minLength":1,"maxLength":500},"idempotencyKey":{"type":"string","pattern":"^[A-Za-z0-9_-]{8,64}$"}}}`
- **Output:** `{"type":"object","additionalProperties":false,"required":["request","replayed"],"properties":{"request":{"$ref":"#/$defs/Request"},"replayed":{"type":"boolean"}}}`
- **Database:** check participant and fund; insert request (`ON CONFLICT DO NOTHING` on the idempotency key).
- **Side effect:** one PENDING request. No balance change. **Errors:** UNAUTHORIZED, NOT_FOUND, DUPLICATE_OPERATION.

### 4. approve_assistance_request (PROGRAM_MANAGER)

- **Description:** "Approve a PENDING request and reserve its full amount from its fund. Fails if the fund has too little available."
- **Input:** `{"type":"object","additionalProperties":false,"required":["requestId"],"properties":{"requestId":UUID}}`
- **Output:** `{"type":"object","additionalProperties":false,"required":["request","fund"],"properties":{"request":{"$ref":"#/$defs/Request"},"fund":{"$ref":"#/$defs/Fund"}}}`
- **Database:** lock request, guarded reserve update on the fund, update request, insert RESERVATION ledger row.
- **Errors:** UNAUTHORIZED, NOT_FOUND, INSUFFICIENT_FUNDS, INVALID_STATE_TRANSITION, DUPLICATE_OPERATION, CONCURRENT_MODIFICATION.

### 5. reject_assistance_request (PROGRAM_MANAGER)

- **Description:** "Reject a PENDING request. No money is affected. This is final."
- **Input:** as approve. **Output:** `{"type":"object","additionalProperties":false,"required":["request"],"properties":{"request":{"$ref":"#/$defs/Request"}}}`
- **Database:** lock request, update. **Errors:** UNAUTHORIZED, NOT_FOUND, INVALID_STATE_TRANSITION, DUPLICATE_OPERATION, CONCURRENT_MODIFICATION.

### 6. record_payment (FINANCE_STAFF)

- **Description:** "Record the simulated full payment of an APPROVED request. Succeeds only once. No real money moves."
- **Input:** as approve. **Output:** as approve.
- **Database:** lock request, guarded settle update on the fund, update request, insert PAYMENT ledger row.
- **Errors:** UNAUTHORIZED, NOT_FOUND, INVALID_STATE_TRANSITION, DUPLICATE_OPERATION, CONCURRENT_MODIFICATION.

### 7. get_assistance_request (read-only; all roles)

- **Description:** "Get one assistance request by its ID, whatever its status."
- **Input:** as approve. **Output:** as reject. **Errors:** NOT_FOUND.

### 8. list_assistance_requests (read-only; all roles)

- **Description:** "List your nonprofit's assistance requests in all statuses, newest first. Give status to see only one, for example PENDING."
- **Input:** `{"type":"object","additionalProperties":false,"properties":{"status":{"type":"string","enum":["PENDING","APPROVED","REJECTED","PAID"]},"limit":{"type":"integer","minimum":1,"maximum":100,"default":50}}}`
- **Output:** `{"type":"object","additionalProperties":false,"required":["requests","truncated"],"properties":{"requests":{"type":"array","items":{"$ref":"#/$defs/Request"}},"truncated":{"type":"boolean"}}}`

### 9. get_funding_summary (read-only; all roles)

- **Description:** "Show allocated, committed, paid and available amounts per fund and in total for your nonprofit."
- **Input:** `{"type":"object","additionalProperties":false,"properties":{"fundId":ID}}`
- **Output:** `{"type":"object","additionalProperties":false,"required":["currency","funds","totals"],"properties":{"currency":{"const":"USD"},"funds":{"type":"array","items":{"$ref":"#/$defs/Fund"}},"totals":{"type":"object","additionalProperties":false,"required":["allocatedAmount","committedAmount","paidAmount","availableAmount"],"properties":{"allocatedAmount":{"$ref":"#/$defs/Money"},"committedAmount":{"$ref":"#/$defs/Money"},"paidAmount":{"$ref":"#/$defs/Money"},"availableAmount":{"$ref":"#/$defs/Money"}}}}}`
- **Database:** select funds; totals are sums of the returned funds. **Errors:** NOT_FOUND (absent `fundId`).

Read-only tools set the MCP `readOnlyHint` annotation.
