# 09. MCP discovery and demonstration

**Goal:** the assignment's demonstration: discover tools, create, approve, pay and read the final summary with the right identities. Also lookups and listing.

**Step 1.**

```powershell
Reset-Data
```

**Step 2. Discover the tools.**

```powershell
Invoke-Mcp cw_org_a --method tools/list
```

Expect exactly these nine, each with a description, `inputSchema` and `outputSchema`: `lookup_participant`, `lookup_fund`, `create_assistance_request`, `approve_assistance_request`, `reject_assistance_request`, `record_payment`, `get_assistance_request`, `list_assistance_requests`, `get_funding_summary`.

**Step 3. Find the participant** (lists all of org A).

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name lookup_participant
```

Expect `P-A-001`, `P-A-002`.

**Step 4. Find the fund.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name lookup_fund
```

Expect `F-A-RENT`, `F-A-TRANSPORT`, `F-A-UTIL` with balances.

**Step 5. Create.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=300.00" --tool-arg "purpose=December rent" --tool-arg "idempotencyKey=demo-key-0001"
```

```powershell
$r = "paste-requestId-here"
```

**Step 6. Manager reviews the pending queue.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name list_assistance_requests --tool-arg "status=PENDING"
```

Expect one request, `$r`.

**Step 7. Approve.**

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=$r"
```

**Step 8. Pay.**

```powershell
Invoke-Mcp finance_org_a --method tools/call --tool-name record_payment --tool-arg "requestId=$r"
```

**Step 9. Final state.**

```powershell
Invoke-Mcp finance_org_a --method tools/call --tool-name get_assistance_request --tool-arg "requestId=$r"
```

```powershell
Invoke-Mcp finance_org_a --method tools/call --tool-name get_funding_summary
```

Expect: request `PAID`. `F-A-RENT` available `9700.00`, paid `300.00`, committed `0.00`. Org A totals: allocated `12500.00`, committed `0.00`, paid `550.00` (includes 250.00 opening on transport), available `11950.00`.

**Step 10. Listing shows all statuses.**

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name list_assistance_requests
```

Expect the paid request (no status filter). With `--tool-arg "status=PENDING"` expect an empty list.

**Pass when** every expectation holds.
