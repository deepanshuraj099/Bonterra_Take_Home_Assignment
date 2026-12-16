# 05. Cross-nonprofit access

**Goal:** staff of nonprofit B cannot see or change anything of nonprofit A, and cannot tell that it exists.

**Step 1.**

```powershell
Reset-Data
```

**Step 2. Org A creates a request.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=300.00" --tool-arg "purpose=Org A private" --tool-arg "idempotencyKey=shared-key-001"
```

```powershell
$a = "paste-requestId-here"
```

**Step 3. Org B tries to read, approve, reject.** Each must return `NOT_FOUND`.

```powershell
Invoke-Mcp pm_org_b --method tools/call --tool-name get_assistance_request --tool-arg "requestId=$a"
```

```powershell
Invoke-Mcp pm_org_b --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$a"
```

```powershell
Invoke-Mcp pm_org_b --method tools/call --tool-name reject_assistance_request --tool-arg "requestId=$a"
```

**Step 4. Approve as org A, then org B finance tries to pay.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$a"
```

```powershell
Invoke-Mcp finance_org_b --method tools/call --tool-name record_payment --tool-arg "requestId=$a"
```

Expect: `NOT_FOUND`.

**Step 5. Org B cannot use org A's participant or fund.** Both must return `NOT_FOUND`.

```powershell
Invoke-Mcp cw_org_b --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-B-RENT" --tool-arg "amount=10.00" --tool-arg "purpose=x" --tool-arg "idempotencyKey=s05-cross-001"
```

```powershell
Invoke-Mcp cw_org_b --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-B-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=10.00" --tool-arg "purpose=x" --tool-arg "idempotencyKey=s05-cross-002"
```

**Step 6. Lookups by org A IDs.** Each must return `NOT_FOUND`.

```powershell
Invoke-Mcp cw_org_b --method tools/call --tool-name lookup_participant --tool-arg "participantId=P-A-001"
```

```powershell
Invoke-Mcp cw_org_b --method tools/call --tool-name lookup_fund --tool-arg "fundId=F-A-RENT"
```

```powershell
Invoke-Mcp cw_org_b --method tools/call --tool-name get_funding_summary --tool-arg "fundId=F-A-RENT"
```

**Step 7. Org B's lists contain only its own records.**

```powershell
Invoke-Mcp pm_org_b --method tools/call --tool-name list_assistance_requests
```

Expect: empty.

```powershell
Invoke-Mcp pm_org_b --method tools/call --tool-name get_funding_summary
```

Expect: only `F-B-RENT` and `F-B-UTIL`; totals allocated `9500.00`, paid `100.00`, available `9400.00`.

**Step 8. The same idempotency key is independent per nonprofit.**

```powershell
Invoke-Mcp cw_org_b --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-B-001" --tool-arg "fundId=F-B-RENT" --tool-arg "amount=300.00" --tool-arg "purpose=Org B own" --tool-arg "idempotencyKey=shared-key-001"
```

Expect: a new request, `replayed` false, a different `requestId`.

**Step 9. Org A's request is untouched.**

```powershell
Invoke-Sql "select status, paid_by from assistance_request where id = '$a'"
```

Expect: `APPROVED`, no `paid_by`.

**Pass when** every expectation holds.
