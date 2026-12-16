# 03. Repeated approvals and payment retries

**Goal:** repeating any action never applies money twice.

**Step 1.**

```powershell
Reset-Data
```

**Step 2. Create a request.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=300.00" --tool-arg "purpose=Rent" --tool-arg "idempotencyKey=s03-key-0001"
```

```powershell
$r1 = "paste-requestId-here"
```

**Step 3. Retry the exact same create** (run step 2 again). Expect the **same** `requestId` and `replayed` true.

**Step 4. Same key, different amount.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=301.00" --tool-arg "purpose=Rent" --tool-arg "idempotencyKey=s03-key-0001"
```

Expect: `DUPLICATE_OPERATION`.

**Step 5. Only one request exists.**

```powershell
Invoke-Sql "select count(*) from assistance_request"
```

Expect `1`.

**Step 6. Approve, then approve again** (run the command twice).

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$r1"
```

Expect: first `APPROVED`; second `DUPLICATE_OPERATION`, `currentStatus` `APPROVED`.

**Step 7. Pay, then retry the payment** (run the command twice).

```powershell
Invoke-Mcp finance_org_a --method tools/call --tool-name record_payment --tool-arg "requestId=$r1"
```

Expect: first `PAID`; second `DUPLICATE_OPERATION`, `currentStatus` `PAID`.

**Step 8. Approve after payment** (run step 6 once). Expect `DUPLICATE_OPERATION`, `currentStatus` `PAID`.

**Step 9. Money applied exactly once.**

```powershell
Invoke-Sql "select entry_type, count(*), sum(amount) from fund_ledger where request_id = '$r1' group by entry_type"
```

Expect: `PAYMENT 1 300.00` and `RESERVATION 1 300.00`.

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name get_funding_summary --tool-arg "fundId=F-A-RENT"
```

Expect: committed `0.00`, paid `300.00`, available `9700.00`.

**Step 10. Repeated rejection.** Create a request with key `s03-key-0002`, then run reject twice.

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-002" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=50.00" --tool-arg "purpose=Bus pass" --tool-arg "idempotencyKey=s03-key-0002"
```

```powershell
$r2 = "paste-requestId-here"
```

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name reject_assistance_request --tool-arg "requestId=$r2"
```

Expect: first `REJECTED`; second `DUPLICATE_OPERATION`.

**Pass when** every expectation holds.
