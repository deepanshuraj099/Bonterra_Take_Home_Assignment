# 01. Request lifecycle and funding calculations

**Goal:** prove the allowed transitions (Pending → Approved → Paid, Pending → Rejected), that no other transition works, and that balances follow the assignment's example (10,000 fund, 300 request).

**Before you start:** helpers from [README](README.md) defined.

## Part A: approve and pay

**Step 1. Reset the data.**

```powershell
Reset-Data
```

**Step 2. Read the starting balance.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name get_funding_summary --tool-arg "fundId=F-A-RENT"
```

Expect: allocated `10000.00`, committed `0.00`, paid `0.00`, available `10000.00`.

**Step 3. Case worker submits 300.00.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=300.00" --tool-arg "purpose=December rent" --tool-arg "idempotencyKey=s01-rent-001"
```

Expect: status `PENDING`, `replayed` false, `createdBy` `cw_org_a`. Save the ID:

```powershell
$r1 = "paste-requestId-here"
```

**Step 4. Submitting must not reserve money.** Repeat step 2. Expect the same four numbers.

**Step 5. Program manager approves.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$r1"
```

Expect: status `APPROVED`, `decidedBy` `pm_org_a`; fund committed `300.00`, available `9700.00`.

**Step 6. Finance records payment.**

```powershell
Invoke-Mcp finance_org_a --method tools/call --tool-name record_payment --tool-arg "requestId=$r1"
```

Expect: status `PAID`, `paidBy` `finance_org_a`; committed `0.00`, paid `300.00`, **available still `9700.00`**.

**Step 7. Read the request back.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name get_assistance_request --tool-arg "requestId=$r1"
```

Expect: `PAID` with `createdAt`, `decidedAt` and `paidAt`.

**Step 8. Check the database.**

```powershell
Invoke-Sql "select entry_type, amount, actor_staff_id from fund_ledger where request_id = '$r1' order by id"
```

Expect two rows: `RESERVATION 300.00 pm_org_a`, then `PAYMENT 300.00 finance_org_a`.

## Part B: reject, and forbidden transitions

**Step 9.** Submit a second request.

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-002" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=200.00" --tool-arg "purpose=Utility arrears" --tool-arg "idempotencyKey=s01-rent-002"
```

```powershell
$r2 = "paste-requestId-here"
```

**Step 10. Paying a PENDING request must fail.**

```powershell
Invoke-Mcp finance_org_a --method tools/call --tool-name record_payment --tool-arg "requestId=$r2"
```

Expect: `INVALID_STATE_TRANSITION`, `currentStatus` `PENDING`.

**Step 11. Reject it.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name reject_assistance_request --tool-arg "requestId=$r2"
```

Expect: `REJECTED`.

**Step 12. Approving a rejected request must fail.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$r2"
```

Expect: `INVALID_STATE_TRANSITION`, `currentStatus` `REJECTED`.

**Step 13. Paying a rejected request must fail.** Repeat step 10. Expect `INVALID_STATE_TRANSITION`, `REJECTED`.

**Step 14. Rejecting a paid request must fail.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name reject_assistance_request --tool-arg "requestId=$r1"
```

Expect: `INVALID_STATE_TRANSITION`, `currentStatus` `PAID`.

**Step 15. Final balance.** Repeat step 2. Expect committed `0.00`, paid `300.00`, available `9700.00`.

**Pass when** every expectation holds.
