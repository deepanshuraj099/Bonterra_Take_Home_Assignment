# PLANS.md

Seven sequential phases. Budget: 180 minutes of active work, of which about **35 are assumed spent** on analysis and design (replace with the real figure in `docs/ai-log.md`). Phases total 145.

Java paths are under `src/main/java/com/communitybridge/` (main) and `src/test/java/com/communitybridge/` (test). Windows: `.\mvnw.cmd` for `./mvnw`.

## Before Phase 1 (developer, not Codex)

- Install **JDK 21** and set `JAVA_HOME` and the IntelliJ SDK. The libraries in this stack predate JDK 27.
- Start Docker Desktop. Host port **5433** is used because 5432 is taken.
- Install **Node.js LTS** for the manual scenarios.
- The specification and plan are committed (`91c09be`), before any implementation.

## Review gate after every phase

In a continuous run Codex does this itself and the developer spot-checks. Read the diff against the phase's file list; rerun the commands; check rules 1-14 of AGENTS.md; log one line in `docs/ai-log.md` (prompt, result, correction, evidence, minutes); commit.

## Time gates and cut order

The Excel importer stays (developer decision, 2026-12-17). If any phase slips, cut in this order: the P2 scenarios in `docs/test-cases.md`, the Mockito resolver test (covered by SecurityIT), the 20x unforced race. Never cut: locking, tenant scoping, role checks, ConcurrencyIT, McpEndToEndIT, README.

## Phase 1: Scaffolding (15 min)

- **Objective:** a buildable stdio MCP server with no tools, connected to PostgreSQL.
- **Scope:** build, configuration, container. No business code.
- **Prerequisites:** JDK 21, Docker running. **Depends on:** nothing.
- **Files:** `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/*`, `compose.yaml`, `.gitignore`, `.gitattributes`, `src/main/resources/{application.yml,application-setup.yml,logback-spring.xml}`, `CommunityBridgeApplication.java`, `McpStartupIT.java`, `support/TestReportListener.java` and its `META-INF/services` entry; delete `org/example/Main.java`.
- **Tasks:** Boot parent 3.5.16, Spring AI BOM 1.1.8; dependencies: `spring-ai-starter-mcp-server`, `spring-boot-starter-data-jpa`, `flyway-core`, `flyway-database-postgresql`, `postgresql`, `spring-security-core`, `spring-security-config`, `poi-ooxml` 5.5.1, `spring-boot-starter-test`, Testcontainers `postgresql` and `junit-jupiter`, `junit-platform-launcher` (test); `finalName` `community-bridge`; Surefire and Failsafe; wrapper for Maven 3.9.11; exclude `UserDetailsServiceAutoConfiguration`.
- **Tests:** `McpStartupIT` starts the jar against Testcontainers, runs `initialize` through the SDK client; `TestReportListener` writes `target/test-report.md` (see testing-strategy.md).
- **Accept:** `verify` passes; `docker compose up` is healthy; app connects to the compose database; stdout has protocol messages only.
- **Commands:** `docker compose up -d --wait` · `./mvnw test` · `./mvnw verify`
- **Commit:** `build: scaffold stdio MCP server with PostgreSQL`

## Phase 2: Schema, domain, seed data (35 min)

- **Objective:** schema, entities and repeatable two-nonprofit data.
- **Scope:** persistence and setup only. **Depends on:** Phase 1.
- **Files:** `db/migration/V1__init.sql`, `domain/*`, `persistence/*`, `seed/{WorkbookReader,SeedValidator,SeedImporter,SeedRunner}.java`, `error/{ErrorCode,AppException}.java`, `data/seed/community-bridge-seed.xlsx` (already created; read it, do not regenerate it), tests `MoneyTest`, `AssistanceRequestStateTest`, `FundAccountingTest`, `SeedValidatorTest`, `SchemaIT`, `SeedImportIT`.
- **Tasks:** migration exactly as in architecture.md; entities with domain methods; scoped repositories; importer and `setup` profile; make `McpStartupIT` run `setup` before starting the server (validation needs the schema). **Importer timebox: 15 min.** Keep it to the four seed classes reading four fixed sheets; no generic mapping or import framework.
- **Accept:** setup run twice gives identical data; an invalid workbook changes nothing; Hibernate validation passes; constraint tests pass.
- **Commands:** `./mvnw verify` · `java -jar target/community-bridge.jar --spring.profiles.active=setup`
- **Commit:** `feat: schema, domain model and workbook seeding`

## Phase 3: Security boundary (15 min)

- **Objective:** trusted identity and role enforcement before any tool exists.
- **Scope:** no tools yet. **Depends on:** Phase 2.
- **Files:** `security/{Role,CallerPrincipal,CallerResolver,CurrentCaller}.java`, `config/SecurityConfig.java`, `mcp/{ToolExecutor,ToolArguments}.java`, `CallerResolverTest`, `ToolArgumentsTest`, `SecurityIT`.
- **Tasks:** resolve per call; set and clear the context; error mapping; argument validation; method security proven with a test-only bean.
- **Accept:** missing and unknown identity → UNAUTHENTICATED; wrong role → UNAUTHORIZED; context is empty after each call.
- **Commands:** `./mvnw test` · `./mvnw verify`
- **Commit:** `feat: fixture identity and role boundary`

## Phase 4: Read tools (15 min)

- **Objective:** five read tools. **Depends on:** Phase 3.
- **Files:** `application/{DirectoryService,FundingSummaryService,RequestService}.java` (reads), `dto/*`, `mcp/{ToolSpecs,DirectoryTools,FundingTools,RequestTools}.java`, `config/McpToolConfig.java`, `src/main/resources/mcp/*.json`, `SecurityIT` (tenant cases).
- **Tasks:** lookup_participant and lookup_fund (by ID or list all, no name filter), get and list requests, get_funding_summary, with schemas from mcp-tools.md.
- **Accept:** tools listed with both schemas; results validate; org B cannot see org A; structured errors as specified.
- **Commands:** `./mvnw verify`
- **Commit:** `feat: read tools scoped to nonprofit`

## Phase 5: Create, approve, reject (30 min)

- **Objective:** REQ-003 to REQ-005 with FIN-003. **Depends on:** Phase 4.
- **Files:** `RequestService.java`, repositories (request lock and guarded fund updates), `RequestTools.java`, three schema pairs, `WorkflowIT`, `ConcurrencyIT`.
- **Tasks:** idempotent create; approve and reject with request lock, then guarded reserve update; ledger RESERVATION; tools.
- **Accept:** AC-01, 02, 05, 07, 08, 09, 14, 15 pass; both sabotage checks in testing-strategy.md make ConcurrencyIT fail, then are reverted.
- **Commands:** `./mvnw verify` · `./mvnw verify -Dit.test=ConcurrencyIT`
- **Commit:** `feat: request creation and decisions with atomic reservation`

## Phase 6: Payment (10 min)

- **Objective:** REQ-006, FIN-004. **Depends on:** Phase 5.
- **Files:** `application/PaymentService.java`, `RequestTools.java`, record_payment schemas, `WorkflowIT`, `ConcurrencyIT`.
- **Tasks:** locked Approved → Paid, guarded settle update, PAYMENT ledger row, tool.
- **Accept:** AC-03, 04, 06 pass; concurrent double payment has one effect; reconciliation passes.
- **Commands:** `./mvnw verify`
- **Commit:** `feat: simulated payment recording`

## Phase 7: E2E, demo, submission (25 min)

- **Objective:** evidence and hand-in. **Depends on:** Phase 6.
- **Files:** `McpEndToEndIT.java`, `README.md`, `docs/traceability.md`, `docs/ai-log.md`, `SETUP.md`, `manual-test-cases/*`.
- **Also:** resolve every `[CODEX-n]` marker in `SETUP.md` and check the manual test commands as its last section describes.
- **Tasks:** E2E and demo; sample client configuration; setup, run and test commands; requirement → code → test table from real class names; actual results; competing-approval explanation; limitations; next priorities; actual time.
- **Accept:** `target/test-report.md` shows every P1 scenario in `docs/test-cases.md` as PASSED; clean clone follows the README successfully; every requirement ID maps to code and a test that ran, or is marked unmet.
- **Commands:** `./mvnw clean verify`
- **Commit:** `test: MCP end-to-end demo and submission notes`

## Page limit

The assignment asks for about three pages of documentation, excluding schemas, code and test output. These design documents are longer. Before submitting, keep `specification.md`, `PLANS.md` and README as the core, and tighten them or ask the reviewer's preference.
