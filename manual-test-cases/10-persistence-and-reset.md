# 10. Persistence, seed data and reset

**Goal:** data is kept, normal startup never resets it, only the setup command does, and a bad workbook changes nothing.

**Step 1. Load and check the seed data.**

```powershell
Reset-Data
```

```powershell
Invoke-Sql "select (select count(*) from organization) orgs, (select count(*) from staff) staff, (select count(*) from participant) participants, (select count(*) from fund) funds"
```

Expect `2, 6, 4, 5`.

**Step 2. Create a request** (as in scenario 09, step 5, key `s10-keep-001`).

**Step 3. Restart the database.**

```powershell
docker compose restart db
```

**Step 4. Start a new server and read** (every call is a new server process).

```powershell
Invoke-Mcp cw_org_a --method tools/call --tool-name list_assistance_requests
```

Expect the request from step 2.

**Step 5. Reset removes it.**

```powershell
Reset-Data
```

Repeat step 4: expect an empty list and the counts of step 1.

**Step 6. A broken workbook is rejected.** Copy it:

```powershell
Copy-Item data/seed/community-bridge-seed.xlsx data/seed/broken.xlsx
```

Open `broken.xlsx` in LibreOffice Calc or Excel. In sheet `Funds`, change `opening_committed_amount` of `F-A-RENT` to `50.00` (keep the cell as text), save, close.

**Step 7.** Create a request as in step 2, then run setup with the broken file:

```powershell
java -jar target/community-bridge.jar --spring.profiles.active=setup --app.seed.path=data/seed/broken.xlsx
```

Expect: an error naming sheet `Funds`, the row and the column; a non-zero exit code:

```powershell
$LASTEXITCODE
```

**Step 8. Old data is intact.** Repeat step 4: the request from step 7 is still there.

**Step 9. Clean up.**

```powershell
Remove-Item data/seed/broken.xlsx
```

**Pass when** every expectation holds.
