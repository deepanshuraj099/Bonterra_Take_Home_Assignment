# 08. Competing approvals and payments

**Goal:** simultaneous actions cannot overspend or apply money twice.

Typing two commands quickly does not guarantee they overlap. So you **hold the database row yourself**, start both actions, wait until both are waiting, then release.

You need **three PowerShell windows** in the project folder, each with the helpers from [README](README.md). The `_slow` identities wait up to 120 seconds for a lock (normal ones give up after 5).

## A. Two 400.00 approvals on a 500.00 fund

**Step 1 (window 1).**

```powershell
Reset-Data
```

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-001" --tool-arg "fundId=F-A-UTIL" --tool-arg "amount=400.00" --tool-arg "purpose=First" --tool-arg "idempotencyKey=s08-first-01"
```

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name create_assistance_request --tool-arg "participantId=P-A-002" --tool-arg "fundId=F-A-UTIL" --tool-arg "amount=400.00" --tool-arg "purpose=Second" --tool-arg "idempotencyKey=s08-second-1"
```

Note both request IDs.

**Step 2 (window 1). Hold the fund row.** Open a database session and keep it open:

```powershell
docker compose exec db psql -U cb_app -d community_bridge
```

At the `community_bridge=#` prompt type:

```sql
BEGIN;
SELECT * FROM fund WHERE id = 'F-A-UTIL' FOR UPDATE;
```

**Step 3 (window 2).** Start the first approval. It will appear to hang.

```powershell
Invoke-Mcp pm_org_a_slow --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=paste-first-id"
```

**Step 4 (window 3).** Start the second.

```powershell
Invoke-Mcp pm_org_a_slow --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=paste-second-id"
```

**Step 5 (window 1, in psql).** Wait until both are blocked. Repeat until the count is 2.

```sql
SELECT count(*) FROM pg_stat_activity WHERE datname = 'community_bridge' AND wait_event_type = 'Lock';
```

**Step 6.** Release:

```sql
COMMIT;
\q
```

**Expect:** one window shows `APPROVED`, the other `INSUFFICIENT_FUNDS` with `availableAmount` `100.00`.

**Step 7.**

```powershell
Invoke-Sql "select committed_amount from fund where id = 'F-A-UTIL'"
```

```powershell
Invoke-Sql "select count(*) from fund_ledger where fund_id = 'F-A-UTIL'"
```

Expect `400.00` and `1`.

## B. Approve against reject of the same request

Reset, create one request, then in psql hold the **request** row:

```sql
BEGIN;
SELECT * FROM assistance_request WHERE id = 'paste-id' FOR UPDATE;
```

Window 2 runs `approve_assistance_request`, window 3 runs `reject_assistance_request`, both with `pm_org_a_slow`. Wait for 2 waiters, then `COMMIT;`.

**Expect:** exactly one succeeds; the other returns `INVALID_STATE_TRANSITION`. Committed is the amount if approve won, `0.00` if reject won.

## C. Double approval and double payment

Repeat B with the **same** command in windows 2 and 3: first `approve_assistance_request` with `pm_org_a_slow`, then (on the approved request) `record_payment` with `finance_org_a_slow`.

**Expect:** one success and one `DUPLICATE_OPERATION` each time; one `RESERVATION` and one `PAYMENT` ledger row.

## D. A lock held too long

Reset, create a request, hold its row as in B, then run a **normal** identity:

```powershell
Invoke-Mcp pm_org_a --method tools/call --tool-name approve_assistance_request --tool-arg "requestId=paste-id"
```

**Expect:** after about 5 seconds `CONCURRENT_MODIFICATION`. After `COMMIT;`, the same command succeeds.

**Pass when** parts A to D behave as described.
