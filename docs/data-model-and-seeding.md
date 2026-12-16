# Data Model and Seeding

The workbook `data/seed/community-bridge-seed.xlsx` stands in for the old spreadsheets. It is read only by the setup command. At runtime PostgreSQL is the only source of truth. Schema and relationships: [architecture.md](architecture.md), section 4.

**In Excel:** organizations, staff, participants, funds and opening amounts.
**Created at runtime, never in Excel:** assistance requests, reservations, payments, ledger rows, available amounts, timestamps.

## Workbook layout

Four sheets with exactly these names and header rows (row 1). **Format every cell as Text** before typing, so money is never stored as a binary floating-point number.

All columns are mandatory.

| Sheet | Column | Type and rule | Target |
|---|---|---|---|
| Organizations | organization_id | ID `^[A-Za-z0-9_-]{1,32}$`, unique | organization.id |
| | organization_name | 1-120 chars, unique | organization.name |
| Staff | staff_id | ID, unique; the value of `APP_FIXTURE_IDENTITY` | staff.id |
| | organization_id | must exist in Organizations | |
| | staff_name | 1-120 chars | staff.name |
| | role | CASE_WORKER, PROGRAM_MANAGER or FINANCE_STAFF | |
| Participants | participant_id | ID, unique | participant.id |
| | organization_id | must exist | |
| | participant_name | 1-120 chars | participant.name |
| Funds | fund_id | ID, unique | fund.id |
| | organization_id | must exist | |
| | fund_name | 1-120 chars, unique within organization | fund.name |
| | allocated_amount | money, > 0 | fund.allocated_amount |
| | opening_committed_amount | money, must be 0.00 | (checked only) |
| | opening_paid_amount | money, >= 0, <= allocated | fund.paid_amount |

Money = the specification's amount pattern. `available = allocated - committed - paid` is calculated and has no column.

`opening_committed_amount` must be 0 because committed money with no approved request could never be paid. The column stays so that such a spreadsheet figure is rejected visibly instead of being dropped.

## Fixture data

**Organizations**

| organization_id | organization_name |
|---|---|
| org_a | Harbor Aid (fictional) |
| org_b | Cedar Valley Relief (fictional) |

**Staff**

| staff_id | organization_id | staff_name | role |
|---|---|---|---|
| cw_org_a | org_a | Casey Demo | CASE_WORKER |
| pm_org_a | org_a | Morgan Demo | PROGRAM_MANAGER |
| finance_org_a | org_a | Finley Demo | FINANCE_STAFF |
| cw_org_b | org_b | Riley Sample | CASE_WORKER |
| pm_org_b | org_b | Jordan Sample | PROGRAM_MANAGER |
| finance_org_b | org_b | Avery Sample | FINANCE_STAFF |

**Participants**

| participant_id | organization_id | participant_name |
|---|---|---|
| P-A-001 | org_a | Participant Alpha |
| P-A-002 | org_a | Participant Bravo |
| P-B-001 | org_b | Participant Charlie |
| P-B-002 | org_b | Participant Delta |

**Funds**

| fund_id | organization_id | fund_name | allocated_amount | opening_committed_amount | opening_paid_amount |
|---|---|---|---|---|---|
| F-A-RENT | org_a | Rent Assistance | 10000.00 | 0.00 | 0.00 |
| F-A-UTIL | org_a | Utility Assistance | 500.00 | 0.00 | 0.00 |
| F-A-TRANSPORT | org_a | Transportation | 2000.00 | 0.00 | 250.00 |
| F-B-RENT | org_b | Rent Assistance | 8000.00 | 0.00 | 0.00 |
| F-B-UTIL | org_b | Utility Assistance | 1500.00 | 0.00 | 100.00 |

## Validation

- A missing sheet or column, or an unknown column, fails the import.
- Every data cell must be a text cell; numeric, date and formula cells are errors.
- Values are trimmed; fully blank rows are skipped; blank mandatory cells are errors.
- Duplicate IDs, and duplicate fund names within an organization, are errors.
- Every `organization_id` must exist. IDs are globally unique, so a row cannot belong to two nonprofits. Cross-nonprofit request links are blocked at runtime and by composite foreign keys.
- Each organization needs all three roles, at least one participant and one fund.
- `opening_committed_amount + opening_paid_amount <= allocated_amount`.

All errors are collected and reported as `Sheet!row column: reason`. Any error: nothing is written and the exit code is non-zero.

## Import and reset

`setup` is the reset command:

```
java -jar target/community-bridge.jar --spring.profiles.active=setup
```

Optional: `--app.seed.path=<file>` (default `data/seed/community-bridge-seed.xlsx`).

1. Flyway migrates the schema.
2. The whole workbook is parsed and validated in memory.
3. In **one transaction**: `TRUNCATE fund_ledger, assistance_request, fund, participant, staff, organization RESTART IDENTITY`; insert all rows; insert one `OPENING_PAID` ledger row per fund with a non-zero opening paid amount.
4. Print counts to stderr and exit.

It **deletes all requests and ledger history**. Stop MCP clients first.

Normal startup never migrates, imports or deletes: Flyway is off, `ddl-auto=validate`, and no seed bean is active. Start the server only after `setup` has run once. Data persists in the Docker volume across restarts.
