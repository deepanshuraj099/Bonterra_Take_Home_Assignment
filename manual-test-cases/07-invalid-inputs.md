# 07. Invalid inputs

**Goal:** bad input returns `INVALID_INPUT`, is never rounded or guessed, and changes nothing.

```powershell
Reset-Data
```

If the client itself refuses to send a value (a usage error before any result), note "rejected by client" and send it with `--tool-args-json` as in part B.

## A. Bad amounts

```powershell
foreach ($bad in "10.005","300.000","0","0.00","-5","1e3","1,000",'$300'," 300",".5","5.","007","abc","") { "== [$bad]"; Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=$bad" --tool-arg "purpose=bad amount" --tool-arg "idempotencyKey=s07-amount-1" }
```

Expect: `INVALID_INPUT` with `field` `amount` every time.

## B. Amount as a JSON number

Run in **Git Bash** (Windows PowerShell breaks JSON quotes):

```bash
npx -y @modelcontextprotocol/inspector@2.19.0 --cli --config manual-test-cases/inspector.json --server cw_org_a --method tools/call --tool-name create_assistance_request --tool-args-json '{"participantId":"P-A-001","fundId":"F-A-RENT","amount":300,"purpose":"number","idempotencyKey":"s07-number-1"}'
```

Expect: `INVALID_INPUT`, `field` `amount`.

## C. Missing and unknown arguments

Missing amount:

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "purpose=x" --tool-arg "idempotencyKey=s07-miss-001"
```

Trying to set a role, organization or creator:

```powershell
foreach ($extra in "role=PROGRAM_MANAGER","organizationId=org_b","createdBy=pm_org_a") { "== $extra"; Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=1.00" --tool-arg "purpose=x" --tool-arg "idempotencyKey=s07-extra-01" --tool-arg $extra }
```

Expect: `INVALID_INPUT` each time.

## D. Purpose and key

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=1.00" --tool-arg "purpose=   " --tool-arg "idempotencyKey=s07-blank-01"
```

```powershell
$long = "a" * 501
```

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=1.00" --tool-arg "purpose=$long" --tool-arg "idempotencyKey=s07-long-001"
```

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-RENT" --tool-arg "amount=1.00" --tool-arg "purpose=x" --tool-arg "idempotencyKey=short"
```

Expect: `INVALID_INPUT` each time.

## E. IDs, status and limit

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name get_assistance_request --tool-arg "requestId=abc"
```

Expect: `INVALID_INPUT`.

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name get_assistance_request --tool-arg "requestId=00000000-0000-0000-0000-000000000000"
```

Expect: `NOT_FOUND` (well formed but absent).

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name list_assistance_requests --tool-arg "status=DONE"
```

```powershell
foreach ($n in 0, 101) { Invoke-Mcp pm_org_a --method tools/call --tool-name list_assistance_requests --tool-arg "limit=$n" }
```

Expect: `INVALID_INPUT`.

## F. Nothing was written

```powershell
Invoke-Sql "select count(*) from assistance_request"
```

Expect `0`. **Pass when** every expectation holds and no response shows a stack trace or SQL.
