# 02. Insufficient funding

**Goal:** approval fails when the fund cannot cover the full amount, and nothing changes. `F-A-UTIL` has 500.00.

**Step 1.**

```powershell
Reset-Data
```

**Step 2. Submit 600.00. Submitting more than available is allowed.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-UTIL" --tool-arg "amount=600.00" --tool-arg "purpose=Large utility bill" --tool-arg "idempotencyKey=s02-big-001"
```

```powershell
$big = "paste-requestId-here"
```

**Step 3. Approve it.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$big"
```

Expect: `INSUFFICIENT_FUNDS`, `availableAmount` `500.00`, `requestedAmount` `600.00`.

**Step 4. Nothing changed.**

```powershell
Invoke-Sql "select status, decided_by from assistance_request where id = '$big'"
```

```powershell
Invoke-Sql "select committed_amount, paid_amount from fund where id = 'F-A-UTIL'"
```

```powershell
Invoke-Sql "select count(*) from fund_ledger where fund_id = 'F-A-UTIL'"
```

Expect: `PENDING` with no `decided_by`; `0` and `0`; count `0`.

**Step 5. Boundary: exactly the available amount succeeds.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-002" --tool-arg "fundId=F-A-UTIL" --tool-arg "amount=500.00" --tool-arg "purpose=Exact balance" --tool-arg "idempotencyKey=s02-exact-001"
```

```powershell
$exact = "paste-requestId-here"
```

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$exact"
```

Expect: `APPROVED`; committed `500.00`, available `0.00`.

**Step 6. Boundary: one cent more fails.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-UTIL" --tool-arg "amount=0.01" --tool-arg "purpose=One cent" --tool-arg "idempotencyKey=s02-cent-001"
```

```powershell
$cent = "paste-requestId-here"
```

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$cent"
```

Expect: `INSUFFICIENT_FUNDS`, `availableAmount` `0.00`.

**Step 7. The request that could not be funded can still be rejected.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name reject_assistance_request --tool-arg "requestId=$big"
```

Expect: `REJECTED`.

**Pass when** every expectation holds.
