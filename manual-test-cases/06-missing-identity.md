# 06. Missing or unknown identity

**Goal:** without a trusted identity nothing can be read or changed. Tool discovery still works, so the client can see the error.

**Step 1.**

```powershell
Reset-Data
```

**Step 2. Discovery without identity.**

```powershell
Invoke-Mcp no_identity --method tools/list
```

Expect: nine tools.

**Step 3. Call all nine tools with no identity.** Every one must return `UNAUTHENTICATED`.

```powershell
$id = "00000000-0000-0000-0000-000000000000"
```

```powershell
foreach ($t in "lookup_participant","lookup_fund","list_assistance_requests","get_funding_summary") { "== $t"; Invoke-Mcp no_identity --method tools/call --tool-name $t }
```

```powershell
foreach ($t in "get_assistance_request","approve_assistance_request","reject_assistance_request","record_payment") { "== $t"; Invoke-Mcp no_identity --method tools/call --tool-name $t --tool-arg "requestId=$id" }
```

```powershell
Invoke-Mcp no_identity --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=10.00" --tool-arg "purpose=x" --tool-arg "idempotencyKey=s06-none-001"
```

**Step 4. Blank and unknown identities.** Both must return `UNAUTHENTICATED`.

```powershell
Invoke-Mcp blank_identity --method tools/call --tool-name get_funding_summary
```

```powershell
Invoke-Mcp unknown_identity --method tools/call --tool-name get_funding_summary
```

**Step 5. Nothing was written.**

```powershell
Invoke-Sql "select count(*) from assistance_request"
```

Expect `0`.

**Pass when** all eleven calls are `UNAUTHENTICATED` and no data is returned by any of them.
