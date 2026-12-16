# Architecture (HLD and LLD)

## 1. High-level design

A modular monolith: one Spring Boot jar, started as a local process by an MCP client, using PostgreSQL. One process serves exactly one fixture identity. No web server.

| Component | Responsibility |
|---|---|
| MCP layer | Register tools, parse arguments, map results and errors |
| Security | Resolve the identity, enforce roles |
| Application services | Transactions, tenant scoping, business rules |
| Domain | State transitions and money rules, plain Java |
| Persistence | JPA repositories |
| Seed | `setup` profile: validate the workbook, reset and load the database |
| PostgreSQL | Source of truth, constraints, row locks |

```mermaid
flowchart LR
  X[Excel workbook] --> I[Importer, setup profile] --> DB[(PostgreSQL)]
  C[MCP client] -- "stdio" --> B[Security boundary: identity per call] --> T[MCP tools] --> S[Services, role checks, transactions] --> R[Repositories] --> DB
```

**Initialisation:** `setup` profile → Flyway migrate → parse and validate workbook → one transaction: truncate, insert → exit.
**Runtime:** client launches the jar → `tools/list` / `tools/call` → resolve identity → validate → authorize → transaction → structured result.

## 2. Decisions

| ID | Decision | Reason and trade-off |
|---|---|---|
| ADR-01 | Spring Boot 3.5.16, Spring AI 1.1.8 (MCP Java SDK 0.18.3), Java 21 | Spring AI docs list Boot 3.4/3.5. Boot 3.5 open-source support ended 2026-06-30; Boot 4 with Spring AI 2.x is the upgrade path. |
| ADR-02 | stdio only | Required. Streamable HTTP adds endpoints and auth with nothing to score. |
| ADR-03 | Programmatic tool registration with schema files | With `@McpTool` in this version, returning `CallToolResult` gives no output schema, and typed returns reduce errors to a message string. |
| ADR-04 | Pessimistic lock on the request row; guarded relative `UPDATE` on the fund row; no `@Version` | The database re-checks the balance on the latest row, so approvals cannot overspend. Optimistic locking would add retry logic. |
| ADR-05 | Store `committed` and `paid`; derive `available` | A stored `available` could drift. |
| ADR-06 | Small append-only ledger, no separate payment table | The PAYMENT row is the payment record; unique `(request_id, entry_type)` blocks duplicate effects in the database. |
| ADR-07 | `spring-security-core` and `-config` only, method security | No web filter chain exists under stdio. |
| ADR-08 | Excel import with Apache POI 5.5.1, time-boxed | Developer requirement; kept to four fixed sheets. |

Pinned versions: PostgreSQL image `postgres:17.9-alpine`; Flyway, JDBC driver, Testcontainers 1.21.4, JUnit and Spring Security come from the Boot parent; Maven 3.9.11 through the wrapper.

## 3. Package structure (`com.communitybridge`)

| Package / class | Responsibility |
|---|---|
| `CommunityBridgeApplication` | Entry point |
| `config.SecurityConfig` | `@EnableMethodSecurity` |
| `config.McpToolConfig` | One `List<SyncToolSpecification>` bean with all nine tools. Spring AI ignores single `SyncToolSpecification` beans |
| `security.Role`, `CallerPrincipal` | Role enum; record(staffId, organizationId, role) |
| `security.CallerResolver` | Configured identity → staff row → principal, on every call |
| `security.CurrentCaller` | Services read the principal from `SecurityContextHolder` |
| `mcp.ToolExecutor` | Authenticate, run, map errors, clear the context |
| `mcp.ToolArguments` | Type, pattern and unknown-argument validation |
| `mcp.ToolSpecs` | Load schema files and build `SyncToolSpecification` |
| `mcp.DirectoryTools`, `RequestTools`, `FundingTools` | Tool handlers: arguments → service → DTO |
| `application.DirectoryService` | Participant and fund lookup |
| `application.RequestService` | Create, approve, reject, get, list |
| `application.PaymentService` | Record payment |
| `application.FundingSummaryService` | Summaries |
| `domain.Staff`, `Participant`, `Fund`, `AssistanceRequest`, `LedgerEntry` | JPA entities; `Fund.available()`, `AssistanceRequest.approve/reject/pay`. `Fund` is read-only: balances change only through the two guarded queries |
| `domain.Money`, `RequestStatus` | Parse and format money; states |
| `persistence.*Repository` | Queries, always taking `organizationId` |
| `dto.*` | Response records |
| `error.ErrorCode`, `AppException` | Stable errors |
| `seed.WorkbookReader`, `SeedValidator`, `SeedImporter`, `SeedRunner` | `setup` profile only; importer uses `JdbcTemplate` |

Entities hold IDs, not `@ManyToOne` links: no lazy loading, and no entity reaches a response. Repositories expose no un-scoped lookup to services (no bare `findById`).

**Adapter boundary:** the `mcp` package is the only one that knows the protocol. Tool handlers hold no business rules and never touch a repository. Role checks, tenant scoping, transactions and state rules live in `application` and `domain`, which import no MCP types.

## 4. Database (Flyway `V1__init.sql`)

```sql
CREATE TABLE organization (
  id varchar(32) PRIMARY KEY,
  name varchar(120) NOT NULL UNIQUE
);
CREATE TABLE staff (
  id varchar(32) PRIMARY KEY,
  organization_id varchar(32) NOT NULL REFERENCES organization,
  name varchar(120) NOT NULL,
  role varchar(20) NOT NULL CHECK (role IN ('CASE_WORKER','PROGRAM_MANAGER','FINANCE_STAFF')),
  UNIQUE (organization_id, id)
);
CREATE TABLE participant (
  id varchar(32) PRIMARY KEY,
  organization_id varchar(32) NOT NULL REFERENCES organization,
  name varchar(120) NOT NULL,
  UNIQUE (organization_id, id)
);
CREATE TABLE fund (
  id varchar(32) PRIMARY KEY,
  organization_id varchar(32) NOT NULL REFERENCES organization,
  name varchar(120) NOT NULL,
  allocated_amount numeric NOT NULL,
  committed_amount numeric NOT NULL DEFAULT 0,
  paid_amount numeric NOT NULL DEFAULT 0,
  UNIQUE (organization_id, id),
  UNIQUE (organization_id, name),
  CHECK (allocated_amount > 0 AND allocated_amount <= 999999999999.99),
  CHECK (committed_amount >= 0 AND paid_amount >= 0),
  CHECK (committed_amount + paid_amount <= allocated_amount),
  CHECK (allocated_amount = round(allocated_amount, 2)
     AND committed_amount = round(committed_amount, 2)
     AND paid_amount = round(paid_amount, 2))
);
CREATE TABLE assistance_request (
  id uuid PRIMARY KEY,
  organization_id varchar(32) NOT NULL,
  participant_id varchar(32) NOT NULL,
  fund_id varchar(32) NOT NULL,
  purpose varchar(500) NOT NULL CHECK (length(btrim(purpose)) > 0),
  amount numeric NOT NULL CHECK (amount > 0 AND amount <= 999999999999.99 AND amount = round(amount, 2)),
  status varchar(10) NOT NULL CHECK (status IN ('PENDING','APPROVED','REJECTED','PAID')),
  idempotency_key varchar(64) NOT NULL,
  created_by varchar(32) NOT NULL,
  created_at timestamptz NOT NULL,
  decided_by varchar(32),
  decided_at timestamptz,
  paid_by varchar(32),
  paid_at timestamptz,
  UNIQUE (organization_id, created_by, idempotency_key),
  UNIQUE (organization_id, id, fund_id),
  FOREIGN KEY (organization_id, participant_id) REFERENCES participant (organization_id, id),
  FOREIGN KEY (organization_id, fund_id) REFERENCES fund (organization_id, id),
  FOREIGN KEY (organization_id, created_by) REFERENCES staff (organization_id, id),
  FOREIGN KEY (organization_id, decided_by) REFERENCES staff (organization_id, id),
  FOREIGN KEY (organization_id, paid_by) REFERENCES staff (organization_id, id),
  CHECK ((status = 'PENDING') = (decided_by IS NULL)),
  CHECK ((decided_by IS NULL) = (decided_at IS NULL)),
  CHECK ((status = 'PAID') = (paid_by IS NOT NULL)),
  CHECK ((paid_by IS NULL) = (paid_at IS NULL))
);
CREATE INDEX assistance_request_list ON assistance_request (organization_id, status, created_at DESC);
CREATE TABLE fund_ledger (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  organization_id varchar(32) NOT NULL,
  fund_id varchar(32) NOT NULL,
  request_id uuid,
  entry_type varchar(12) NOT NULL CHECK (entry_type IN ('OPENING_PAID','RESERVATION','PAYMENT')),
  amount numeric NOT NULL CHECK (amount > 0 AND amount = round(amount, 2)),
  actor_staff_id varchar(32),
  created_at timestamptz NOT NULL,
  UNIQUE (request_id, entry_type),
  CHECK ((entry_type = 'OPENING_PAID') = (request_id IS NULL)),
  CHECK ((entry_type = 'OPENING_PAID') = (actor_staff_id IS NULL)),
  FOREIGN KEY (organization_id, fund_id) REFERENCES fund (organization_id, id),
  FOREIGN KEY (organization_id, request_id, fund_id) REFERENCES assistance_request (organization_id, id, fund_id),
  FOREIGN KEY (organization_id, actor_staff_id) REFERENCES staff (organization_id, id)
);
CREATE UNIQUE INDEX one_opening_entry ON fund_ledger (fund_id) WHERE entry_type = 'OPENING_PAID';
```

The composite foreign keys make a cross-nonprofit link impossible even if application code is wrong. `numeric` is unconstrained on purpose: `numeric(14,2)` would silently round `10.005`, while the `round` check rejects it.

```mermaid
erDiagram
  ORGANIZATION ||--o{ STAFF : employs
  ORGANIZATION ||--o{ PARTICIPANT : serves
  ORGANIZATION ||--o{ FUND : holds
  PARTICIPANT ||--o{ ASSISTANCE_REQUEST : "is subject of"
  FUND ||--o{ ASSISTANCE_REQUEST : "is source of"
  STAFF ||--o{ ASSISTANCE_REQUEST : "creates, decides, pays"
  FUND ||--o{ FUND_LEDGER : records
  ASSISTANCE_REQUEST ||--o{ FUND_LEDGER : causes
```

## 5. Financial transactions

`available = allocated - committed - paid`, computed with `BigDecimal`.

| Step (one `@Transactional` method each) | request | fund | ledger |
|---|---|---|---|
| create | insert PENDING | none | none |
| approve | APPROVED, decided_by/at | committed += a | RESERVATION a |
| reject | REJECTED, decided_by/at | none | none |
| payment | PAID, paid_by/at | committed -= a, paid += a | PAYMENT a |

**Why the invariant holds.** `available` is derived, so the equation itself is always true. The real guarantees are: (1) no negative value, enforced by the guarded updates below and the `CHECK` constraints; (2) balances match history, verified by tests:

- committed = Σ RESERVATION − Σ PAYMENT
- paid = Σ OPENING_PAID + Σ PAYMENT

**Balance changes are relative and guarded**, native queries that must affect exactly one row:

```sql
-- reserve (approval)
UPDATE fund SET committed_amount = committed_amount + :amount
 WHERE id = :fundId AND organization_id = :orgId
   AND allocated_amount - committed_amount - paid_amount >= :amount;

-- settle (payment)
UPDATE fund SET committed_amount = committed_amount - :amount, paid_amount = paid_amount + :amount
 WHERE id = :fundId AND organization_id = :orgId AND committed_amount >= :amount;
```

Never save balances computed in Java from an earlier read: without a lock, that loses updates, and no `CHECK` would notice.

**Approval sequence** (READ COMMITTED):

1. `SELECT ... FROM assistance_request WHERE id=? AND organization_id=? FOR UPDATE` → else NOT_FOUND
2. Check status is PENDING
3. Run the reserve update. If another transaction holds the fund row, PostgreSQL waits and then re-evaluates the `WHERE` clause on the newly committed row
4. 0 rows → INSUFFICIENT_FUNDS, everything rolls back (the request was verified, so the fund exists)
5. Mark the request APPROVED, insert the ledger row, read the fund for the response (not loaded earlier in this transaction), commit

Payment uses the same order with the settle update. **Always request first, then fund**, so no lock cycle can form. In JPA lock the request with `@Lock(PESSIMISTIC_WRITE)`; that query must be the first load of the row in the transaction, or a cached stale entity may be used. Hikari sets `lock_timeout = '5s'`.

- **Two approvals of different requests:** they meet at step 3; the second finds too little available and gets INSUFFICIENT_FUNDS.
- **Approve against reject of one request:** they meet at step 1; the second sees the new status and gets INVALID_STATE_TRANSITION.
- **Backstops:** the fund CHECK and the ledger unique key fail a transaction that would overspend or apply an effect twice.

### 5.1 Idempotency

| Operation | How a repeat is made harmless |
|---|---|
| create | Unique `(organization_id, created_by, idempotency_key)` plus `INSERT ... ON CONFLICT DO NOTHING` |
| approve, reject, payment | The request row is locked, then its status is checked; a repeat finds the new status |
| reserve and pay, as a backstop | Unique `(request_id, entry_type)` in the ledger |
| reads | Change nothing |

```mermaid
flowchart TD
  A[create with key K] --> B[insert, do nothing on conflict]
  B -->|1 row| C[new request, replayed = false]
  B -->|0 rows| D[load request for this org, staff and K]
  D --> E{same participant, fund, amount, purpose?}
  E -->|yes| F[original request, replayed = true]
  E -->|no| G[DUPLICATE_OPERATION]
```

Two simultaneous calls with the same key: the second insert waits on the unique index until the first commits, inserts nothing, then reads the committed row. If the first rolls back, the second inserts.

**Limit:** the caller chooses the key. A client that invents a new key when retrying creates a second PENDING request. It reserves no money and a manager can reject it, but the server does not detect it.

## 6. Security

**Authentication:** `APP_FIXTURE_IDENTITY` (set by the launcher) → `CallerResolver` loads the staff row → `UsernamePasswordAuthenticationToken.authenticated(principal, null, ROLE_x)`. Missing or unknown → UNAUTHENTICATED; the server still starts so the failure is visible to the client.

**Authorization:** `@PreAuthorize("hasRole('PROGRAM_MANAGER')")` and similar on every method that changes data. Reads are open to all three roles and need only an authenticated caller. **Isolation:** services take the organization only from `CurrentCaller`; every query filters on it.

**Threading:** tool handlers may run on a different thread from startup, and `SecurityContextHolder` is thread-local. So `ToolExecutor` sets the context on the handling thread for each call and clears it in `finally`.

**Stdout:** `spring.main.web-application-type=none`, banner off, Logback console appender on `System.err`. No `System.out` anywhere.

**Trust limit:** whoever edits the launch configuration picks the identity. That is acceptable for local fixtures and is not production authentication.

### Production: Streamable HTTP with an existing OAuth provider (not implemented)

The server becomes an OAuth 2.1 **resource server** (`spring-boot-starter-oauth2-resource-server`), behind TLS.

1. Unauthenticated calls get 401 with `WWW-Authenticate` pointing to protected-resource metadata, which names the authorization server.
2. Validate each bearer token: signature against the issuer's JWKS, `iss`, `aud` equal to this server (no tokens minted for other APIs), `exp`, `nbf`.
3. Principal = (`iss`, `sub`). Look up membership and role in our database; do not accept nonprofit or role from tool arguments. Trust such claims only if the provider is the agreed source of them.
4. No membership or disabled → 403. Scopes may limit clients further; roles and tenant filters still apply.
5. Build the security context per request; the service layer stays unchanged. Never forward the client's token downstream. Validate the `Origin` header.

## 7. Sequence diagrams

### 7.1 Create request

```mermaid
sequenceDiagram
  participant C as Client (case worker)
  participant T as ToolExecutor
  participant S as RequestService
  participant DB as PostgreSQL
  C->>T: create_assistance_request
  T->>DB: resolve identity
  T->>S: validated arguments
  S->>S: require CASE_WORKER
  S->>DB: participant and fund in own nonprofit
  S->>DB: insert PENDING, ON CONFLICT DO NOTHING
  S-->>C: request, replayed=false
```

### 7.2 Approval and reservation

```mermaid
sequenceDiagram
  participant C as Client (manager)
  participant S as RequestService
  participant DB as PostgreSQL
  C->>S: approve(requestId)
  S->>DB: BEGIN, lock request
  S->>S: status PENDING
  S->>DB: guarded reserve update (1 row)
  S->>DB: APPROVED, RESERVATION
  S->>DB: COMMIT
  S-->>C: request and fund
```

### 7.3 Payment

```mermaid
sequenceDiagram
  participant C as Client (finance)
  participant S as PaymentService
  participant DB as PostgreSQL
  C->>S: record_payment(requestId)
  S->>DB: BEGIN, lock request
  S->>S: status APPROVED
  S->>DB: guarded settle update, PAID, PAYMENT
  S->>DB: COMMIT
  S-->>C: request and fund
```

### 7.4 Unauthorized

```mermaid
sequenceDiagram
  participant C as Client (case worker)
  participant T as ToolExecutor
  participant S as RequestService
  C->>T: approve_assistance_request
  T->>S: approve(requestId)
  S--xT: AccessDeniedException, before any transaction
  T-->>C: isError, UNAUTHORIZED
```

### 7.5 Insufficient funds

```mermaid
sequenceDiagram
  participant C as Client (manager)
  participant S as RequestService
  participant DB as PostgreSQL
  C->>S: approve(requestId)
  S->>DB: BEGIN, lock request
  S->>DB: guarded reserve update
  DB-->>S: 0 rows
  S->>DB: ROLLBACK
  S-->>C: INSUFFICIENT_FUNDS, request stays PENDING
```

### 7.6 Competing approvals

```mermaid
sequenceDiagram
  participant A as Manager process 1
  participant DB as PostgreSQL
  participant B as Manager process 2
  A->>DB: lock request 1, reserve 400 of 500
  B->>DB: lock request 2, reserve 400
  Note over B,DB: B waits for the fund row
  A->>DB: COMMIT
  DB-->>B: re-check: available 100, 0 rows
  B->>DB: ROLLBACK, INSUFFICIENT_FUNDS
```
